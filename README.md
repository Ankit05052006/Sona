# Sona

Sona is a voice assistant for Android. You speak to it, or type a command, and it does something on the phone. If the request is a phone action, Sona handles it directly. If it is a general question, Sona sends it to an AI model and speaks the answer back to you.

The app is built in phases. Phases 1 to 5 are done, along with the permission and UX work. There are two builds:

- **play** — uses only intents and public APIs. It does not include the screen control agent.
- **direct** — adds an optional screen control agent on top of the play build.

## Play build status

To check this after a rebuild, run one full command from the project folder:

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

That full check builds the app, runs the tests, runs lint, makes both release builds, and then runs one helper that looks at the two merged manifests and the two release APKs for the screen agent. It prints the play and direct counts for both checks. It prints `PASS` only when the play build has none and the direct build has it in both places.

The last full run was BUILD SUCCESSFUL, with 282 tests per variant, 0 failures, 0 errors, lint 0 errors on both variants, both release APKs present, and the screen agent proof helper printing `PASS` with play 0/0 and direct 1/1. The play claim and the release case are checked together after the release assembles.

This project is by Ankit Mondal.
