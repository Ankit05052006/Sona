#!/bin/bash
# Full Sona check: clean, both unit test variants, both lints,
# both debug and both release assembles, then the play proof helper.
# Run from the sona/ project folder.

set -euo pipefail

cd /d/Photo/sona

export JAVA_HOME="/d/Photo/sona/.jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"

GRADLE=$(ls -d ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle)
GRADLE_BIN="$GRADLE"

"$GRADLE_BIN" --no-daemon clean testPlayDebugUnitTest testDirectDebugUnitTest lintPlayDebug lintDirectDebug assemblePlayDebug assembleDirectDebug assemblePlayRelease assembleDirectRelease

echo "=== unit test counts ==="
for v in Play Direct; do
    echo "== $v =="
    grep -h -o 'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*" errors="[0-9]*"' \
        app/build/test-results/test${v}DebugUnitTest/TEST-*.xml | \
        awk -F'"' '{t+=$2; s+=$4; f+=$6; e+=$8} END {print "tests="t" skipped="s" failures="f" errors="e}'
done

echo "=== lint errors ==="
for v in playDebug directDebug; do
    echo "$v lint errors=$(grep -c 'severity="Error"' app/build/reports/lint-results-${v}.xml)"
done

echo "=== release APKs ==="
ls -l app/build/outputs/apk/play/release/app-play-release-unsigned.apk \
    app/build/outputs/apk/direct/release/app-direct-release-unsigned.apk

echo "=== screen agent proof ==="
bash check_play_no_screen_agent.sh
