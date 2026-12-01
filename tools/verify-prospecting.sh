#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
mkdir -p build/prospecting-verification
root=$(mktemp -d -p "$(realpath build/prospecting-verification)" run-XXXXXXXX)
for world in first duplicate; do
    dir="$root/$world"
    mkdir -p "$dir/world"
    printf 'eula=true\n' > "$dir/world/eula.txt"
    cat > "$dir/world/server.properties" <<'EOF'
level-seed=821724262
online-mode=false
server-ip=127.0.0.1
server-port=25592
max-tick-time=0
simulation-distance=2
view-distance=2
spawn-protection=0
pause-when-empty-seconds=0
EOF
    phases=(write)
    if [[ $world == first ]]; then phases+=(read); fi
    for phase in "${phases[@]}"; do
        rm -f "$dir/result.txt"
        log="$dir/$phase.log"
        if ! timeout --signal=TERM --kill-after=15s 360s bash ./gradlew --no-daemon --max-workers=2 \
            "-PprospectingRunDir=$dir" --init-script tests/prospecting.init.gradle runServer --console=plain > "$log" 2>&1 \
            || ! grep -q '^PASS:' "$dir/result.txt"; then
            cat "$dir/result.txt" 2>/dev/null || true
            tail -80 "$log"
            exit 1
        fi
        cat "$dir/result.txt"
    done
done
cmp "$root/first/distribution.txt" "$root/duplicate/distribution.txt"
printf 'PASS: identical generated reserves in two worlds with the same seed\nEvidence: %s\n' "$root"
