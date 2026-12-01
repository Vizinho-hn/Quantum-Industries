#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
export JAVA_HOME="${JAVA_HOME:-/usr/lib/jvm/java-25-openjdk-amd64}"
export GRADLE_USER_HOME="${GRADLE_USER_HOME:-/mnt/dados/cache/quantum-gradle}"
java_21_home="${JAVA_21_HOME:-/usr/lib/jvm/java-21-openjdk-amd64}"
java_installations="$JAVA_HOME,$java_21_home"
run_dir="build/material-science-verification"
mkdir -p "$run_dir/world"
printf 'eula=true\n' > "$run_dir/world/eula.txt"
printf 'level-type=minecraft:flat\ngenerate-structures=false\nonline-mode=false\nserver-port=25579\nmax-tick-time=0\nview-distance=2\nsimulation-distance=2\n' > "$run_dir/world/server.properties"
rm -f "$run_dir/result.txt"
./gradlew --no-configuration-cache \
    --system-prop "org.gradle.java.installations.paths=$java_installations" \
    --init-script tests/material-science.init.gradle runServer --console=plain
python3 - <<'PY'
from pathlib import Path

result = Path('build/material-science-verification/result.txt').read_text()
print(result, end='')
if not result.startswith('PASS:'):
    raise SystemExit(1)
PY
