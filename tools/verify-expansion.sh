#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
scene="${1:-matter}"
if [[ $# -gt 0 ]]; then shift; fi
case "$scene" in
    lift|workshop|matter|orders|origin|relay|facility|cryoroom|construction|quantum|terminal|central|yard|reactor|crystal|geothermal|sorption|ring|trap|fission|panels|orbit|phase|mind|overdrive|precision|swarm|isotope|fusion|orbit_resonance|stellar|autarchy|ecosystem) ;;
    *) printf 'Unknown expansion scene %s\n' "$scene" >&2; exit 2 ;;
esac
mkdir -p build/expansion
root=$(mktemp -d "build/expansion/$scene.XXXXXXXX")
printf '%s\n' "$root"
mkdir -p "$root/server"
printf 'eula=true\n' > "$root/server/eula.txt"
cat > "$root/server/server.properties" <<'PROPERTIES'
online-mode=false
server-ip=127.0.0.1
server-port=0
level-type=minecraft:flat
generator-settings={"layers":[{"block":"minecraft:bedrock","height":1},{"block":"minecraft:stone","height":3}],"biome":"minecraft:plains","features":false,"lakes":false}
spawn-protection=0
max-tick-time=0
view-distance=2
simulation-distance=2
pause-when-empty-seconds=0
PROPERTIES
for resume in false true; do
    log="$root/resume-$resume.log"
    if ! timeout --signal=TERM --kill-after=25s 300s bash ./gradlew --no-configuration-cache --max-workers=2 \
          "-PexpansionDir=$root" "-PexpansionScene=$scene" "-PexpansionResume=$resume" \
          --init-script tests/expansion.init.gradle "$@" runServer --console=plain > "$log" 2>&1; then
        grep -E 'error:|AssertionError|Caused by:' "$log" | tail -15 || true
        tail -20 "$log"
        exit 1
    fi
    result="$root/result-$resume.txt"
    if [[ ! -f "$result" ]] || ! grep -q '^PASS ' "$result"; then
        tail -50 "$log"
        exit 1
    fi
    cat "$result"
done
