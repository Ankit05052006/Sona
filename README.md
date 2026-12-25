# Sona

A voice agent for Android. You speak, Sona acts: camera, calls, flashlight, volume, alarms, apps, web search. Anything else goes to an AI model and comes back as a spoken answer.

Phases 1 to 5 are built, plus the permission and UX work. Two builds exist: **play** (intents and public APIs only, no accessibility service) and **direct** (adds an optional screen control agent).

### Play build status

To check this after any rebuild, run one full command line from the project folder:

```bash
cd D:/Photo/sona
export JAVA_HOME="D:/Photo/sona/.jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
GRADLE=$(ls -d ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle)
"$GRADLE" --no-daemon clean testPlayDebugUnitTest testDirectDebugUnitTest lintPlayDebug lintDirectDebug assemblePlayDebug assembleDirectDebug assemblePlayRelease assembleDirectRelease
bash check_play_no_screen_agent.sh
```

Example output after a release build:

```
playRelease merged manifest ScreenAgentService: 0
directRelease merged manifest ScreenAgentService: 1
playRelease apk ScreenAgentService refs: 0
directRelease apk ScreenAgentService refs: 1
PASS
```

The full check above builds the app and runs the tests, lint, and both release builds, then one helper checks the two merged manifests and the two release APKs for the screen agent. It prints the play and direct counts for both checks and prints `PASS` only when the play build has none and the direct build has it in both places. The last run was BUILD SUCCESSFUL, 282 tests per variant, 0 failures, 0 errors, lint 0 errors both variants, both release APKs present, and the screen agent proof helper printed PASS with play 0/0 and direct 1/1. The play claim and the release case are checked together, after the release assembles.