#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/engineering-verification
root=$(mktemp -d -p "$(realpath build/engineering-verification)" run-XXXXXXXX)
dir="$root"
mkdir -p "$dir/world"
printf 'eula=true\n' > "$dir/world/eula.txt"
cat > "$dir/world/server.properties" <<'EOF'
online-mode=false
server-ip=127.0.0.1
server-port=25596
spawn-protection=0
max-tick-time=0
view-distance=2
simulation-distance=2
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:dirt","height":2},{"block":"minecraft:grass_block","height":1}],"biome":"minecraft:plains"}
pause-when-empty-seconds=0
EOF
for phase in write read; do
    rm -f "$dir/result.txt"
    log="$dir/$phase.log"
    if ! timeout --signal=TERM --kill-after=15s 300s bash ./gradlew --no-daemon --max-workers=2 \
        "-PengineeringRunDir=$dir" --init-script tests/engineering.init.gradle runServer --console=plain > "$log" 2>&1 \
        || ! grep -q '^PASS:' "$dir/result.txt"; then
        cat "$dir/result.txt" 2>/dev/null || true
        tail -65 "$log"
        exit 1
    fi
    cat "$dir/result.txt"
done
