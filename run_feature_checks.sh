#!/bin/bash
# Runs every Sona feature check on the computer for both editions, then builds both APKs.
# Run from the sona/ project folder: bash run_feature_checks.sh

set -euo pipefail

cd "$(dirname "$0")"

export JAVA_HOME="$PWD/.jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$JAVA_HOME/jre/bin:$PATH"

GRADLE=$(ls -d ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle | head -1)

"$GRADLE" --no-daemon :app:testPlayDebugUnitTest :app:testDirectDebugUnitTest :app:assemblePlayDebug :app:assembleDirectDebug

for v in Play Direct; do
    echo "== $v unit tests =="
    grep -h -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
        app/build/test-results/test${v}DebugUnitTest/TEST-*.xml | \
        awk -F'"' '{t+=$2; s+=$4; f+=$6; e+=$8} END {print "tests="t" skipped="s" failures="f" errors="e; exit (t==0 || f+e>0)}'
done

ls -l app/build/outputs/apk/play/debug/app-play-debug.apk \
    app/build/outputs/apk/direct/debug/app-direct-debug.apk
