#!/usr/bin/env bash
# Execute para validar o projeto ou carregue com "source" para ativar o terminal.
quantum_headless_setup() {
    local state="$1/.gradle/quantum-headless" jdk="" candidate compiler
    local venv="$state/venv" cache="$state/gradle-home" scheme url options
    compiler="$(command -v javac || true)"
    if [[ -n "$compiler" ]]; then
        compiler="$(readlink -f "$compiler")" || return 1
        compiler="${compiler%/bin/javac}"
    fi
    for candidate in "${JAVA_HOME:-}" "$state/jdk" "$compiler" /usr/lib/jvm/*; do
        [[ -n "$candidate" && -x "$candidate/bin/java" && -x "$candidate/bin/javac" && -r "$candidate/release" ]] || continue
        if grep -Eq '^JAVA_VERSION="25([.+"-])' "$candidate/release"; then
            jdk="$(cd "$candidate" && pwd -P)" || return 1
            break
        fi
    done
    if [[ -z "$jdk" ]]; then
        echo "JDK 25 ausente. Defina JAVA_HOME para o JDK 25 e tente novamente." >&2
        return 1
    fi

    if [[ ! -x "$venv/bin/python3" ]]; then
        python3 -m venv "$venv" || return 1
    fi
    if ! "$venv/bin/python3" -c 'import pytest, PIL.Image' 2>/dev/null; then
        "$venv/bin/python3" -m pip install --disable-pip-version-check --no-cache-dir pytest Pillow || return 1
    fi

    # A JVM do NeoForm não lê HTTP(S)_PROXY. Não copie credenciais para os logs da JVM.
    options="${JAVA_TOOL_OPTIONS:-}"
    for scheme in https http; do
        if [[ "$scheme" == https ]]; then
            url="${https_proxy:-${HTTPS_PROXY:-}}"
        else
            url="${http_proxy:-${HTTP_PROXY:-}}"
        fi
        if [[ "$options" != *"-D$scheme.proxyHost="* && "$url" =~ ^http://([a-zA-Z0-9._-]+):([0-9]+)/?$ ]]; then
            options+=" -D$scheme.proxyHost=${BASH_REMATCH[1]} -D$scheme.proxyPort=${BASH_REMATCH[2]}"
        fi
    done
    if [[ "$options" == *".proxyHost="* && "$options" != *"-Djavax.net.ssl.trustStore="* && -r /etc/ssl/certs/java/cacerts ]]; then
        options+=" -Djavax.net.ssl.trustStore=/etc/ssl/certs/java/cacerts"
    fi
    [[ "$options" == *"-Djava.awt.headless=true"* ]] || options+=" -Djava.awt.headless=true"
    [[ "$options" == *"-XX:ActiveProcessorCount="* ]] || options+=" -XX:ActiveProcessorCount=2"
    export JAVA_TOOL_OPTIONS="${options# }"
    if [[ "${GRADLE_OPTS:-}" != *"-Dorg.gradle.workers.max="* ]]; then
        export GRADLE_OPTS="${GRADLE_OPTS:+$GRADLE_OPTS }-Dorg.gradle.workers.max=2"
    fi
    if [[ -z "${GRADLE_USER_HOME:-}" ]]; then
        mkdir -p "$cache" || return 1
        GRADLE_USER_HOME="$(cd "$cache" && pwd -P)" || return 1
        export GRADLE_USER_HOME
    fi
    export JAVA_HOME="$jdk" VIRTUAL_ENV="$venv"
    if [[ "$PATH" != "$jdk/bin:$venv/bin:"* ]]; then
        export PATH="$jdk/bin:$venv/bin:$PATH"
    fi
    java -version
}

if [[ "${BASH_SOURCE[0]}" == "$0" ]]; then
    set -euo pipefail
    cd "$(dirname -- "${BASH_SOURCE[0]}")/.."
    quantum_headless_setup "$PWD"
    ./gradlew :compileJava :verifyMechanicalFoundation
    python3 -m pytest tests/test_*.py
else
    quantum_headless_setup "$(cd "$(dirname -- "${BASH_SOURCE[0]}")/.." && pwd -P)" || return 1
    unset -f quantum_headless_setup
fi
