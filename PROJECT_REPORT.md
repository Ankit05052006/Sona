# Sona — Project Report

Date: 16 December 2026
Project folder: `D:\Photo\sona`
App package: `com.sona.assistant`

## 1. What Sona is

Sona is an Android voice assistant app. The user speaks or types a command. Sona runs the
command on the phone, or sends general questions to an AI model and speaks the answer.
It works offline for many phone commands, maths, weather codes, and jokes.

Current state: working debug APK for testing on a real phone. It is not a Play Store
release yet. The licence server is written and tested on a computer, not hosted online.

## 2. Current build

| Item | Value |
|---|---|
| App name | Sona (short name, no phrase), 0.1.0 / 1 |
| Package | `com.sona.assistant` |
| Version name / code | `0.1.0` / `1` |
| Min Android | Android 8.0 (API 26) |
| Target / compile SDK | API 36 |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Build tool | Gradle 8.11.1, JDK 17 |
| APK | `D:\Photo\sona\Sona-debug.apk` (debug build, ~55.5 MiB with the wake word library) |
| Last build | 25 Dec 2026 |
| Last check | `testPlayDebugUnitTest testDirectDebugUnitTest lintPlayDebug lintDirectDebug assemblePlayDebug assembleDirectDebug assemblePlayRelease assembleDirectRelease` — BUILD SUCCESSFUL, 282 unit tests per flavor, 0 failures, 0 errors; lint 0 errors; play proof helper `bash check_play_no_screen_agent.sh` prints `PASS` (play APK has 0 `ScreenAgentService` refs, direct has 1); server checks passed |

The APK is a debug build. It is not signed with a release key.

## 3. Features in the current APK

### 3.1 Voice and input
- Tap **Talk to Sona** to start listening; tap **Stop** to stop.
- Type a command in the text box and tap **Send** (or press Enter on a keyboard).
- Spoken replies with **Speak answers** switch. Voice output uses Android Text-to-Speech.
- **"Hey Sona" wake word** (optional switch in Settings). Sona listens in a foreground
  service for "Hey Sona" or "Sona" with an on-device sherpa-onnx keyword spotter
  (`WakeKws.kt`, model files in `assets/sona_kws/`, about 5 MB; see `WAKE_WORD.md` for
  the Porcupine / openWakeWord / sherpa-onnx comparison). No speech recognizer loop,
  no key, no network. It pauses while Sona listens, thinks, or speaks, and resumes
  only when idle. A notification shows while it listens. Turn the switch off to stop
  the microphone. The debug APK grows to about 56 MB because the library has native
  code for arm64-v8a and armeabi-v7a.
- **Wake word with the screen off or locked:** while listening, Sona holds a partial
  wake lock so the CPU stays awake. When it hears the wake word, it turns the screen
  on, shows over the lock screen, and starts listening for the command.
- **Default assistant (Phase 2):** `SonaVoiceInteractionService` (with
  `SonaVoiceInteractionSessionService` and `res/xml/voice_interaction_service.xml`)
  lets Android pick Sona as the default assistant. Settings and Self-test show a
  **Default assistant** row that opens the Android role dialog on Android 10+, or the
  voice input screen on older phones. Long-press home or the assistant gesture opens
  Sona and listens. Not phone-tested yet.
- **Audio focus and Bluetooth headsets:** `SpeechOut` requests short exclusive audio
  focus with the assistant usage, stops when focus is lost (for example a call starts),
  and abandons focus when done. `AudioRoute` sends voice input and TTS to a connected
  Bluetooth headset with `setCommunicationDevice` on Android 12+ and Bluetooth SCO on
  older phones. Not phone-tested yet.
- **Barge-in:** tapping **Stop and talk** while speaking, the assistant button, or
  saying "Hey Sona" while speaking (when the wake word is on) stops the voice and
  listens. The speech output has a session token so old delayed retries cannot speak.
  Not phone-tested yet.
- **Lock screen privacy:** `LockPrivacy` checks keyguard lock plus secure lock. While
  locked with a PIN, pattern, password or biometric, MainActivity shows only a lock
  card, hides chat, input, suggestions and settings, and blocks listening, typed
  commands, private replies and barge-in. `ACTION_SCREEN_OFF` stops speech and
  microphones. Reminder notifications use private visibility with a generic public
  version. Not phone-tested yet.
- **Wake word after restart:** `WakeBootReceiver` restarts WakeService on Android 10
  and older; on Android 11+ it posts a tap-to-open notification because microphone
  foreground services cannot start at boot. Not phone-tested yet.
- **Background open on Android 10+:** Android blocks background apps from opening
  Sona or the dialer unless the user allows **Display over other apps**
  (`SYSTEM_ALERT_WINDOW`). Settings → Hey Sona wake word and the self-test screen show
  the state of "Display over other apps" and battery optimisation, with buttons to
  open the Android screens. When Sona hears "Hey Sona" but the screen does not open
  within 4 seconds, Sona adds a chat line and posts a high-priority notification
  that says Android blocked it and how to fix it. Actions that open another app
  (dialer, camera, settings and so on) return the same clear message and post the
  notification when the app is in the background without this access. The
  microphone service started from the background is skipped safely when Android 14+
  blocks it; the wake-word service keeps the microphone open. A fully powered-off
  phone cannot hear anything. Not yet verified on a phone.
- First run shows short onboarding pages (Welcome, Permissions, Get started) before
  the Android microphone permission dialog.
- Speech listening language comes from **Settings → Language**. On Android 13+, Sona
  also allows English first (`en-US`, then Settings language) for speech recognition.
- Answer language is detected from the question's script; Sona answers in that language
  when the phone has the voice for it, otherwise English. Settings remains the default
  for listening and the normal voice.

### 3.2 Calls and contacts
- "call <name>" or "call <number>".
- Contact search supports exact names, first names, and partial names.
- **Confirmation rule:** a clean exact name or exact first-name match dials directly
  with no extra step. Prefix fits, substring fits, fuzzy sound matches, and two numbers
  saved under one name always ask first.
- When Sona asks, it reads the name or numbered choices (duplicate names show the last
  4 digits). Answer "yes"/"haan" for a single suggestion, "first"/"second"/"1"/"2",
  the full contact name, or "cancel" (also "pehla", "doosra", "nahi", etc.).
- Fuzzy sound matching finds misheard names, for example "Sonnodip" → "Warnadip",
  "Sonnodip" → "Shournodip". Sona asks before calling for these matches.
- "call him" / "call her" / "call them" uses the contact name from the earlier turn
  ("call Ritam", then "call him").
- "answer the call", "reject the call", "hang up", "end the call" through Android
  Telecom APIs.
- "block <number/prefix>", "unblock ...", "blocked numbers", "unblock all",
  "block unknown callers".
- **Reject unknown callers** with the Android call screening role.
- Incoming-call notification with a **Reject** action.

### 3.3 WhatsApp
- "open WhatsApp".
- "whatsapp <name>" / "message <name>" / "message <name> on whatsapp" opens that
  contact's WhatsApp chat through a `wa.me` link. It uses the same numbered contact
  choice flow. Sona does not send messages; the user types and taps send.
- "message <name> <text>" (or "message <name> saying <text>", "text <name>: <text>")
  asks for confirmation first, then opens the chat with the text typed in
  (`wa.me/<number>?text=`). Sona never taps send.
- "call <name> on WhatsApp" / "whatsapp call <name>" opens the chat and says Sona
  cannot start a WhatsApp call; the user taps the call button.
- "hang up my WhatsApp call" tries Android's end-call API and gives a clear message
  if Android/WhatsApp refuses.

### 3.4 YouTube, music, and apps
- **YouTube search in the app:** "open/play the latest episode of Shinchan in YouTube",
  "search YouTube for lofi songs", "youtube search for ...", "find ... on YouTube".
  Opens YouTube search results (app if installed, browser fallback).
- **Play on a named app:** "play <song> on <app>". Tries the app's play/search request,
  then opens the app. Supported fixed list: YouTube, YouTube Music, Spotify, JioSaavn,
  Gaana, SoundCloud, Amazon Music, Wynk, Deezer, VLC.
- "play <song>" with no app uses Android's default "play from search" request.
- **Open apps** from a fixed list: WhatsApp, YouTube, YouTube Music, JioSaavn, Gaana,
  SoundCloud, Amazon Music, Wynk, Deezer, VLC, Gmail, Chrome, Maps, Play Store,
  Instagram, Facebook, Spotify, Telegram, Netflix, Photos, Clock, Calculator, Calendar,
  Phone, Messages, Files.
- Camera: "open camera" / "take a photo" opens the phone camera app. Sona does not
  need its own camera permission to open the system camera.
- **Location:** "where am i", "my location", "current location", "gps location", or
  "location" reads the phone's last known location. If location permission is not
  granted, it opens location settings. Needs ACCESS_FINE_LOCATION or
  ACCESS_COARSE_LOCATION.
- Flashlight on/off, volume up/down, silent, ringer on.
- Wifi, internet, Bluetooth, airplane mode, sound settings: opens the Android settings
  panel (Android does not allow normal apps to toggle these directly).

### 3.5 Everyday tools
- "set an alarm for 7:30", "alarm for 12:15 am".
- "timer 5 minutes", hour/minute/second timers.
- "what time is it", "what date" or "date", "battery".
- **Routines:** "good night", "good morning", "driving mode", "movie mode". Each runs
  several actions in one sentence.
- **Calculator:** "2 plus 2", "what is 12 times 7", "15% of 200", "square root of 144",
  "(10+5)/3", "2^10". Supports `+ - * / ^ %`, brackets, decimals, and English maths
  words. Safe divide-by-zero reply. Works offline.
- **Weather:** "weather in Delhi", "what is the weather in Paris, France", then
  "what is the weather" repeats the last city. Uses Open-Meteo (current temperature,
  condition, today's high and low). No API key needed. Works worldwide by place name,
  with a fallback for names with a comma. Needs internet.
- **Jokes:** "tell me a joke", "crack a joke", "make me laugh". 15 English jokes plus
  4 jokes for each of the other 22 languages. Works offline.
- Web search ("search <words>"), navigation ("navigate to <place>"), generic media
  play ("play <song>").
- **Converter (offline):** "10 kg in lb", "100 celsius in fahrenheit",
  "100 dollars in rupees". Currency replies name the rate date ("rate from Dec 2026")
  because the rates are a cached snapshot.
- **Reminders, notes, expenses (local):** "remind me at 6 to take medicine" opens the
  clock alarm; "note: buy milk" saves a note; "spent 250 on lunch" logs an expense.
  All stored on the phone only.
- **Personal facts:** "remember that my mother is Rina" saves the name encrypted
  (Android Keystore), then "call my mother" calls her.

### 3.6 AI answers
- Questions that are not local commands go to an AI chat model: general knowledge,
  history, geography, politics, celebrities, explanations, advice, etc.
- **AI service:** BytePlus ModelArk only. Google Gemini and Groq were removed.
  Settings no longer has an AI service picker; it shows "AI service: BytePlus
  ModelArk". The model comes from `BuildConfig.ARK_MODEL`.
- Old saved provider ids ("gemini", "groq", or an unknown id) resolve to BytePlus.
  Keys typed by the user are stored encrypted (Android Keystore + AES-GCM); if
  encryption fails, the plaintext is kept as a fallback so the key is never lost.
  Plaintext copies are removed after successful encryption. **No API key is built
  into the APK now:** the old `SONA_ARK_KEY` build option was removed. Use the
  licence server for a shared key, or type your own key in Settings.
- Optional **Licence server** field: when set, model calls go through that server and
  the app sends a random licence id instead of a personal key.
- **Failover:** on 429/5xx/timeout/network errors, Sona marks that provider down for
  3 minutes and tries the next configured provider that has a key. Only BytePlus
  exists now, so a 429 normally returns the "limit is full" reply. A 401/403 (bad key)
  stops with the clear "check the key" reply and does not fail over.
- With no key, questions reply "Add a model key in Settings to answer questions."
  All local commands (camera, location, time, date, battery, flashlight, volume,
  calls, maths, converter, weather, jokes, reminders, notes, expenses, facts) still
  work because they run before any AI call.
- **Conversation memory:** the last 8 turns are kept on the phone and sent with AI
  requests, so follow-ups like "call him" and "what about tomorrow?" work after a
  fix that expands them from earlier turns. **Forget this chat** clears memory and
  the on-screen lines.
- **Local-only mode** (Settings switch): blocks all model and licence-server network
  calls, including the second-try command mapping. Device commands, maths, converter,
  jokes, reminders, notes, expenses, and facts still work.
- The model is asked for one or two short spoken sentences, no markdown, and in the
  detected answer language.
- Clear error replies for wrong key (401/403), wrong model name (404), free limit
  reached (429), missing key, and reachability problems.
- If no command matches the words, the model gets a second try to map the sentence to
  a command (skipped in local-only mode).
- Wake-word and command help: "what can you do".

### 3.7 Languages
- 23 choices in **Settings → Language**: English plus the 22 scheduled languages of
  India (Assamese, Bengali, Bodo, Dogri, Gujarati, Hindi, Kannada, Kashmiri, Konkani,
  Maithili, Malayalam, Manipuri, Marathi, Nepali, Odia, Punjabi, Sanskrit, Santali,
  Sindhi, Tamil, Telugu, Urdu).
- Built-in maths, weather, and joke replies are translated for all 23 languages.
  If the phone has no voice for the chosen language, built-in replies fall back to
  English.
- Automatic answer-language detection from the question's script:
  - Unique scripts map to their language (Tamil, Telugu, Kannada, Malayalam, Gujarati,
    Gurmukhi, Odia, Ol Chiki, Meetei Mayek, etc.).
  - Shared scripts use the Settings language when it fits (Devanagari, Bengali script,
    Arabic script); otherwise Hindi, Bengali, or Urdu.
  - Latin letters are treated as English.
  - Mixed/tied scripts, numbers only, or unsupported scripts give English.
- Note: speech input still listens mostly in the Settings language (Android 13+ also
  allows English first). Typed text in any script auto-detects the answer language.

### 3.8 Settings, self-test, and reports
- **Settings:** user name, language, AI service, model key, model name, licence
  server, speak answers on/off, blocked numbers (clear), reject unknown callers,
  "Hey Sona wake word" switch, Local-only mode, Reduce motion, Self-test button,
  permissions list with Allow buttons, call screening role button, Save and close.
- **Self-test screen:** permission list, speech input status, voice test sound,
  model key status ("Ask the model" probe), call screening role, language, Android
  version, model name.
- **Share report:** copies/shares app state (licence id, language, provider, last
  error, blocked numbers, etc.) to help diagnose problems.

### 3.9 Licence server (computer side, not hosted yet)
- Python 3 only, standard library only. Files in `sona/server/`.
- `GET /health`, `POST /v1/chat`.
- Holds the real BytePlus key (`ARK_API_KEY`); the app never needs it if using the server.
- Per-device licence ids stored in `licenses.txt`; supports `*` for testing.
- Random licence id made on first app start. The app sends only this id. It no
  longer sends the Android device id. The server still accepts the old id from
  older app versions.
- Per-device daily answer cap (`DAILY_CAP`, default 300; 0 = no limit). Thread-safe
  slot reservation; failed model calls release the slot; usage saved to `usage.log`.
- Minimum app version gate (`MIN_VERSION`) → HTTP 426 "Please update Sona."
- Refused phone → HTTP 403; app shows a dark-red licence notice with the id and a
  Copy id button.
- Per-device rate limit (`RATE_LIMIT`, default 30 requests per minute; 0 = no limit);
  a device over the limit gets HTTP 429.
- Phase 3 tool calls pass through: the app sends its `tools` list, the server forwards
  it and returns `tool_calls` to the app. Every tool call is checked on the phone.
- Admin CLI `admin.py`: `add`, `remove`, `move`, `today`.
- Server tests: `test_cap.py`, `test_licence.py`, `test_version.py`, `test_admin.py`,
  `test_proxy.py`.

### 3.10 Agent brain (Phase 3)
- **Typed tools:** every action is a typed tool with a name, parameters, needed
  permission and risk level (`AgentTools.kt`). There are 33 tools. There is no
  payment or bank tool. High risk tools: calls, messages, block, delete reminders.
  Medium risk (confirm): unblock, reject unknown callers, ringer mode, log expense.
- **Order:** local rules run first. If no local rule matches, the model gets the tool
  list in the same request (`Llm.turn`). The model can call tools by name; plain
  questions still come back as a normal answer.
- **Several steps:** "message Mum I'm late and set an alarm for 6" splits into two
  steps (`MultiStep.kt`) when every step is a local tool (`LocalPlan.kt`). Other
  multi-step requests go to model tool calling.
- **Validation:** every model tool call is checked before it runs. Unknown tools,
  missing values, extra values, bad numbers, bad booleans, bad choices, newlines and
  very long text are rejected with a plain message.
- **Confirmation:** calls, messages, deletion, blocking, settings changes (ringer,
  reject unknown callers) and expense logging ask for a spoken or tapped yes first.
  Calls and messages ask only once, after the contact is chosen: when two contacts
  fit, Sona asks which contact first, then asks yes once for the chosen contact.
  The screen shows Yes and Cancel buttons while a question waits (`PendingConfirm`).
  The question is cleared on lock, on Forget this chat, or on an unrelated reply.
- **WhatsApp message hand-off:** the prefilled text goes into the chat; the user taps
  send. Sona never sends a message by itself.
- **Untrusted data:** `Untrusted.kt` wraps text from messages, notifications or web
  pages in `<data>` tags, removes tags and common instruction phrases, and the system
  prompt says to never follow orders inside it. No notification or screen reading
  exists yet (Phase 4).
- **Provider choice:** `Llm` keeps the provider list swappable and the server path
  separate. No key is inside the APK; the licence server checks the licence and the
  per-minute rate limit.

## 4. Technology used

### 4.1 App
- **Language:** Kotlin (JVM target 17).
- **UI:** Jetpack Compose, Material 3, Compose BOM 2024.09.00, AndroidX Activity Compose
  1.8.2, AndroidX Core KTX 1.13.1.
- **Architecture:** small object-based layers without a DI framework:
  - `PhraseMatcher` — pure Kotlin phrase-to-command rules.
  - `CommandRouter` — runs commands, formats replies, holds pending contact choice.
  - `Actions` — Android intents and device actions.
  - `Sona` — singleton state machine (`SonaState`: IDLE, LISTENING, THINKING, SPEAKING)
    using Kotlin coroutines and `StateFlow`.
  - `SpeechIn` / `SpeechOut` — Android `SpeechRecognizer` and `TextToSpeech`.
  - `WakeService` / `SonaService` — foreground services with microphone type.
  - Pure helpers with unit tests: `MathEval`, `WeatherCode`, `ContactMatch`,
    `CallChoice`, `WakeWord`, `LanguageDetect`, `Languages`, `LocalText`, `LocalJokes`,
    `AiProviders`, `PhraseMatcher`, `MemoryWindow`, `IntentClassifier`,
    `Converter`, `ReminderParser`, `SuggestionRanker`, `ProviderFailover`,
    `PersonalFacts`, plus Phase 3 `ToolRegistry` (`AgentTools.kt`), `LocalPlan`,
    `MultiStep`, `MessageParser`, `PendingConfirm`, `Untrusted`, `TimeWords`.
  - `Agent` — runs multi-step local tools, model tool calls, validation and the
    confirmation gate.
  - `Prefs` — SharedPreferences storage; keys and personal facts also use
    `SecurePrefs` (Android Keystore, AES-GCM). Conversation turns use `MemoryStore`.
- **Android APIs:** SpeechRecognizer/RecognizerIntent, TextToSpeech, TelecomManager
  (endCall, acceptRingingCall, isInCall), CallScreeningService, ContactsContract,
  AlarmClock intents, CameraManager torch, AudioManager, MediaStore play/search and
  camera capture, Settings panels, NotificationCompat/NotificationChannel, PendingIntent,
  BroadcastReceiver, Activity Result API, foreground services, Keystore, `HttpURLConnection`,
  `org.json`.
- **AI provider:** OpenAI-compatible chat completions over HTTPS:
  - BytePlus Ark: `https://ark.ap-southeast.bytepluses.com/api/v3` (the only provider)
- **Weather:** Open-Meteo geocoding and forecast APIs (HTTPS, no key), plus a local list
  of all 28 official WMO weather codes mapped to words.
- **Deep links:** `wa.me` for WhatsApp chat, `youtube.com/results`/`vnd.youtube` for
  YouTube search, `geo:` for maps, `tel:` for dialing, `https://music.youtube.com`
  for YouTube Music search.

### 4.2 Server
- Python 3 standard library: `http.server.ThreadingHTTPServer`, `urllib.request`,
  `json`, `threading`, `time`, `datetime`.
- Forwards the app's `tools` list and returns `tool_calls`; per-minute rate limit
  per licence (`RATE_LIMIT`).
- Plain files: `licenses.txt`, `usage.log`.
- Upstream model call to BytePlus Ark with `ARK_API_KEY`.

### 4.3 Build and tests
- Gradle 8.11.1 (wrapper distribution cached), Android Gradle Plugin, Kotlin Android
  plugin, Kotlin Compose plugin, `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`.
- BuildConfig fields: `ARK_MODEL` (`dola-seed-2-1-turbo-260628`). No `ARK_KEY`:
  no API key is compiled into the APK.
- Unit tests: JUnit 4.13.2, local JVM tests (no Android device needed).
- Lint: `lintDebug`.
- Release build: R8 and resource shrinking are on; signing reads from
  `local.properties` (`SONA_STORE_FILE`, `SONA_STORE_PASSWORD`, `SONA_KEY_ALIAS`,
  `SONA_KEY_PASSWORD`) when present. Release size and behaviour are not measured
  yet, and the current keep-rules keep all `com.sona.assistant.**` classes, so the
  shrink benefit is unverified.

## 5. Project structure (main parts)

```
sona/
  Sona-debug.apk                  ready-to-install debug APK (play)
  Sona-direct-debug.apk          ready-to-install debug APK (direct)
  README.md, PRIVACY.md, TESTING.md, PLAY_CHECKLIST.md, PROJECT_REPORT.md
  PARITY.md, DESIGN_NOTES.md
  eval/                           300-question set + report script (not a live benchmark)
  check_play_no_screen_agent.sh   one-step play/direct screen-agent proof helper
  app/
    build.gradle.kts
    src/main/AndroidManifest.xml
    src/main/java/com/sona/assistant/*.kt
    src/main/res/...                       icons, theme, strings
    src/test/java/com/sona/assistant/*.kt  (37 test files, 282 tests)
  server/
    sona_server.py, admin.py, licenses.txt
    test_cap.py, test_licence.py, test_version.py, test_admin.py, test_proxy.py
    README.md
```

## 6. Testing and verification

- **Unit tests:** 282 tests per flavor variant, in 40 test classes and 37 test files, all passing on the last build. The new
  `AgentTest` (21 tests) covers typed tools, validation, multi-step planning,
  confirmation questions after contact choice and untrusted data. Earlier suites include `WakeKwsTest`
  with barge keywords and `LockPrivacyTest`. Both flavors share the same tests.
- **Lint:** `lintPlayDebug` and `lintDirectDebug` pass with 0 errors (warnings remain).
- **Eval set:** `eval/questions.jsonl` now has 300 questions (121 English, 8–10 in
  each of the other 22 languages, all using the app's language codes).
  `eval/run_report.py` prints coverage counts only; it does not call a model or
  measure latency. There is no live/mock benchmark runner and no latency or
  answer-rate measurement yet.
- **Server tests:** `test_cap.py`, `test_licence.py`, `test_version.py`,
  `test_admin.py` and the new `test_proxy.py` passed on 25 Dec 2026. They test the
  daily cap, licence rules, version gate, admin tool, tool pass-through and the
  per-minute rate limit.
- **Live weather check:** Open-Meteo was called from the computer for Delhi, Mumbai,
  London, New York, Bengaluru, Tokyo, and an unknown place. Geocoding and forecast
  fields were correct; the unknown place returned no results.
- **Emulator:** earlier builds were checked on an emulator for commands, calls, routines,
  camera, share report, daily cap, licence refusal, version gate, admin CLI.
- **Real phone:** the user has installed and tried builds; several bugs were found and
  fixed from feedback (speech loop, wake word double listening, contact names,
  language/demo mode, weather/maths/jokes, YouTube/WhatsApp/music). Full retest of the
  latest build on a real phone is still pending, including the camera and location
  fixes, call confirmation flow, wake word screen-off support, and no-key commands.
  No automated instrumented tests or end-to-end phone tests exist.

## 7. Permissions and privacy

Declared permissions: INTERNET, RECORD_AUDIO, CAMERA, ACCESS_FINE_LOCATION,
ACCESS_COARSE_LOCATION, CALL_PHONE, ANSWER_PHONE_CALLS, READ_PHONE_STATE,
READ_CONTACTS, SET_ALARM, VIBRATE, POST_NOTIFICATIONS, WAKE_LOCK, FOREGROUND_SERVICE,
FOREGROUND_SERVICE_MICROPHONE, RECEIVE_BOOT_COMPLETED, SYSTEM_ALERT_WINDOW,
MODIFY_AUDIO_SETTINGS, BLUETOOTH (maxSdkVersion 30).

Removed for Play safety: no call log permission (`READ_CALL_LOG`) and no
`QUERY_ALL_PACKAGES`. App visibility uses a fixed list in `<queries>` plus manifest
intents for camera, dial, https, geo, speech recognition, and TTS.

Data:
- Settings are stored in app-private SharedPreferences. Keys you type and personal
  facts are stored encrypted (Android Keystore + AES-GCM) in `sona_secure`, with
  plaintext kept only as a fallback if encryption fails. No API key is stored in
  the APK.
- Conversation memory (last 8 turns) is stored in app-private preferences and cleared
  by **Forget this chat**. Backup/export rules exclude the secure store, settings,
  memory, and databases from backup and device transfer.
- Licence id is a random UUID stored on the phone; the old Android ID is kept as a
  fallback for old licences.
- No analytics, ads, or user accounts.
- Model calls send the question text (plus the last 8 turns) to the chosen provider
  (or licence server). Local-only mode sends nothing.
- Weather sends only the city name to Open-Meteo.
- Cleartext traffic is denied by `network_security_config.xml` except for local
  development hosts (`localhost`, `127.0.0.1`, `10.0.2.2`); production uses HTTPS.
- `PRIVACY.md` is a draft policy with blanks for owner name and contact.

## 8. Known limits and gaps

- **Not hosted:** licence server is local Python only; no HTTPS hosting or domain yet.
- **No release signing:** debug APK only; Play Store listing, closed testing, and
  release keystore are not done. Release APK size is not measured.
- **On-device LLM:** not possible here; AI answers need a model key or server.
- **AI service limits:** only BytePlus ModelArk is supported (Gemini and Groq were
  removed). Its credits, limits, and model names can change; a 429 returns a clear
  limit message.
- **Listening language:** voice input uses mostly the Settings language (Android 13+
  also allows English first); answer-language auto-detection works for typed text.
- **WhatsApp:** cannot start calls or send messages automatically. "message <name> <text>"
  opens the chat with the text typed in; the user taps send.
- **YouTube:** opens search results, cannot auto-play the latest episode.
- **Music apps:** fixed list only; cannot scan every installed app (Play restriction).
- **Wake when phone is fully off:** impossible for normal apps. With the screen off
  or locked, Sona now holds the CPU awake, turns the screen on, and shows over the
  lock screen, but it needs the microphone permission and battery optimization off for
  Sona. Some phone makers block background microphone use or background screen starts.
  Not yet verified on a real phone.
- **Wi-Fi/Bluetooth/airplane:** can only open settings panels.
- **Rare-language translations:** Bodo, Dogri, Kashmiri, Konkani, Maithili, Manipuri,
  Santali, Sindhi are best effort and need native review.
- **Conversation memory is on the phone only**, last 8 turns, cleared by Forget.
- **Agent brain limits:** local multi-step works offline for fixed phrases. Model
  tool calling needs a model key or the licence server and is not phone-tested yet.
  The real BytePlus model may answer a tool request with plain text instead of a tool
  call. Notifications and web pages are not read yet (Phase 4), so no outside text
  reaches the model today. There are no payment tools.
- **Not built yet:** result cards, streaming replies, caller announce, message
  drafting, custom skills, backup/restore, privacy dashboard, searchable Settings,
  billing/integrity, remote model names — see `PARITY.md` (many rows are still 🟡)
  and `DESIGN_NOTES.md`.
- **Known minor race fixed earlier:** late speech callback no longer resets state while
  listening.

## 9. How to build and install

```bash
cd /d/Photo/sona
export JAVA_HOME="/d/Photo/sona/.jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
GRADLE=$(ls -d ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle)
"$GRADLE" --no-daemon testDebugUnitTest assembleDebug lintDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`
A copy for the phone is kept at `D:\Photo\sona\Sona-debug.apk`.

Install: copy to phone, allow install from unknown apps, open Sona. On first start,
finish the short onboarding pages and allow the microphone and other permissions in
Settings. For full AI answers, add a BytePlus ModelArk key under Settings → Model
key (the AI service is fixed to BytePlus ModelArk) and run Self-test → Ask the model,
or use a licence server.

## 10. Summary

Sona is a broad, working prototype of an Android voice assistant. It covers voice and
typed commands, calls and contacts with safe choice prompts, WhatsApp chat opening,
YouTube search, music-app playback, device controls, routines, offline maths, live
worldwide weather, jokes, offline conversion, reminders/notes/expenses, encrypted
personal facts, AI answers through BytePlus ModelArk (Gemini and Groq removed) with
failover logic, 23 languages with automatic answer-language detection, a self-test
screen, and a licence server with daily caps and admin tools. Camera, location,
no-key local commands, the call confirmation flow, and screen-off wake word support
were added or fixed in earlier builds. Phase 2 (default assistant, audio focus,
Bluetooth, barge-in, lock privacy) and Phase 3 (typed tools, multi-step requests,
confirmation, no key in the APK, server rate limit) are in the latest build. It
builds cleanly with 282 passing unit tests per flavor, 0 lint errors, and the play build contains no screen agent service (play proof helper prints PASS). The main remaining work is real-phone verification, release packaging/hosting,
and the later features listed in `PARITY.md` / `DESIGN_NOTES.md`.

---

## Phase 4 (more abilities) and Phase 5 (screen control) — 25 Dec 2026

New pure Kotlin helpers (all JVM tested): `CalendarPlan`, `NotifyRules`, `MediaRules`, `SmsPlan`, `BrightnessWords`, `CameraWords`, `CustomRoutines`, `WebAnswer`, `TranslatePlan`, `ChatHistory`, `ScreenGuard`, `ActionLog`, `ScreenText`.

Android side: `MoreActions` (calendar insert/read, media keys, SMS compose, brightness, DuckDuckGo answers with source, translation through the model), `SonaNotificationListener` + `NotifyStore` (read and reply with the notification's own reply button, no history kept), `SettingsDialog` additions (large text, screen control consent), `PermissionDashboard` activity, and the optional `ScreenAgentService` in the `direct` flavor only. The `play` flavor has no accessibility service in its merged manifest.

Master prompt points covered: calendar read and write; notification reading and reply via NotificationListenerService; media controls; SMS prefilled compose; brightness; camera photo/selfie/video; user-defined routines (save, list, run, delete with confirmation); web answers with sources; translation. Play/direct flavors; consent, visible Stop notice, yes/cancel before each action, local action log, and blanket refusal of banking, payment, password and OTP screens. Permission dashboard, saved chat history, large-text toggle; onboarding, orb and dark theme already existed.

New tool count: 13 tools added to `ToolRegistry` (now 46). New tools keep a stated permission and risk level. There is still no payment tool.

Checks on 26 Dec 2026, after the Phase 4 and 5 review:
- `testPlayDebugUnitTest` + `testDirectDebugUnitTest`: 282 tests each, 0 skipped, 0 failures, 0 errors.
- `lintPlayDebug` + `lintDirectDebug`: 0 errors.
- `assemblePlayDebug`, `assembleDirectDebug`, `assemblePlayRelease`, `assembleDirectRelease`: all built. Release APKs are unsigned (no key provided).
- `Sona-debug.apk` (play) and `Sona-direct-debug.apk` (direct) copied to the project root.
- Play proof: run `assemblePlayRelease`, then `bash check_play_no_screen_agent.sh` from the project folder. The play release APK has 0 `ScreenAgentService` references; the direct release APK has 1. The script prints `PASS` or `FAIL`.

Review pass (26 Dec 2026): bug fixes and simplifications — removed dead code (`NotifyStore.clear`, `appLabel`, `lower`, `temperature`, `SonaNotificationListener` empty overrides, `stopped` field), calendar read skips null DTSTART rows, `Setting.System.putInt` brightness result is checked, screen agent `screen control` row now shows the real Accessibility state, screen agent adds a password-field check, routine confirm risk raised to MEDIUM so a custom routine asks once before it runs, and the routine run path is shared. Compiler fix for `RunClosureOnly` in `CommandRouter.localCommands`. Not verified on a real phone or emulator: every new Android flow above (calendar hand-off, notification access and reply, media keys, SMS compose, brightness special access, screen agent service, permission dashboard, large text). Server proxy was not changed in these phases.
