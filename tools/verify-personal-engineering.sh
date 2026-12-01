#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
root="build/personal-engineering/$(date +%Y%m%d-%H%M%S)"
for fixture in Mining Production; do
    suite="$(printf '%s' "$fixture" | tr '[:upper:]' '[:lower:]')"
    dir="$root/$suite"
    mkdir -p "$dir/world"
    printf 'eula=true\n' > "$dir/world/eula.txt"
    cat > "$dir/world/server.properties" <<'EOF'
online-mode=false
server-ip=127.0.0.1
server-port=25591
spawn-protection=0
max-tick-time=0
view-distance=2
simulation-distance=2
pause-when-empty-seconds=0
EOF
    if [[ $fixture == Mining ]]; then
        # The mining fixture places its own blocks. Random terrain can interfere with loot.
        cat >> "$dir/world/server.properties" <<'EOF'
level-seed=821724262
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}
EOF
    fi
    timeout --signal=TERM --kill-after=15s 300s bash ./gradlew --no-daemon --max-workers=2 \
        "-Ppersonal${fixture}RunDir=$dir" --init-script "tests/personal-$suite.init.gradle" \
        runServer --console=plain > "$dir/server.log" 2>&1 || { tail -80 "$dir/server.log"; exit 1; }
    if ! grep -q '^PASS:' "$dir/result.txt"; then
        test ! -f "$dir/result.txt" || cat "$dir/result.txt"
        tail -80 "$dir/server.log"
        exit 1
    fi
    cat "$dir/result.txt"
done
