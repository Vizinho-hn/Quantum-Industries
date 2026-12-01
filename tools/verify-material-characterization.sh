#!/usr/bin/env bash
# Run the quartz workflow, then load the same test world in a fresh dedicated server.
set -eu
cd "$(dirname "$0")/.."
run=build/material-characterization
mkdir -p "$run/world"
printf '%s\n' 'eula=true' > "$run/world/eula.txt"
printf '%s\n' 'server-ip=127.0.0.1' 'server-port=25580' 'online-mode=false' 'level-type=minecraft:flat' 'generate-structures=false' > "$run/world/server.properties"
for phase in write read; do
    result="$run/result-$phase.txt"
    : > "$result"
    bash ./gradlew --init-script tests/material-characterization.init.gradle "-PsciencePhase=$phase" runServer
    cat "$result"
    grep -Fxq "PASS $phase" "$result"
done
