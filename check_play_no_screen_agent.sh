#!/bin/bash
# One check after a release build:
# - the play merged manifest has no ScreenAgentService
# - the direct merged manifest has it
# - the play release APK has no Lcom/sona/assistant/ScreenAgentService; class
# - the direct release APK has it
# Prints PASS only when all four are as expected.

set -euo pipefail

PLAY_MANIFEST="/d/Photo/sona/app/build/intermediates/merged_manifests/playRelease/processPlayReleaseManifest/AndroidManifest.xml"
DIRECT_MANIFEST="/d/Photo/sona/app/build/intermediates/merged_manifests/directRelease/processDirectReleaseManifest/AndroidManifest.xml"
PLAY_APK="/d/Photo/sona/app/build/outputs/apk/play/release/app-play-release-unsigned.apk"
DIRECT_APK="/d/Photo/sona/app/build/outputs/apk/direct/release/app-direct-release-unsigned.apk"

PLAY_MAN=$(grep -c 'ScreenAgentService' "$PLAY_MANIFEST" 2>/dev/null || true)
DIRECT_MAN=$(grep -c 'ScreenAgentService' "$DIRECT_MANIFEST" 2>/dev/null || true)
PLAY_APK_CNT=$(unzip -p "$PLAY_APK" 2>/dev/null | grep -a -c 'Lcom/sona/assistant/ScreenAgentService;' || true)
DIRECT_APK_CNT=$(unzip -p "$DIRECT_APK" 2>/dev/null | grep -a -c 'Lcom/sona/assistant/ScreenAgentService;' || true)

PLAY_MAN_INT=${PLAY_MAN:-0}
DIRECT_MAN_INT=${DIRECT_MAN:-0}
PLAY_APK_INT=${PLAY_APK_CNT:-0}
DIRECT_APK_INT=${DIRECT_APK_CNT:-0}

echo "playRelease merged manifest ScreenAgentService: $PLAY_MAN_INT"
echo "directRelease merged manifest ScreenAgentService: $DIRECT_MAN_INT"
echo "playRelease apk ScreenAgentService refs: $PLAY_APK_INT"
echo "directRelease apk ScreenAgentService refs: $DIRECT_APK_INT"

if [ "$PLAY_MAN_INT" -eq 0 ] && [ "$DIRECT_MAN_INT" -ge 1 ] && [ "$PLAY_APK_INT" -eq 0 ] && [ "$DIRECT_APK_INT" -ge 1 ]; then
    echo PASS
else
    echo FAIL
    exit 1
fi
