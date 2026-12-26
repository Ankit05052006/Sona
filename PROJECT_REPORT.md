# Sona — Project Report

Date: 16 December 2026  
Project folder: `D:\Photo\sona`  
App package: `com.sona.assistant`

## 1. What Sona is

Sona is an Android voice assistant app. The user speaks or types a command. Sona runs the command on the phone, or sends general questions to an AI model and speaks the answer. It works offline for many phone commands, maths, weather codes, and jokes.

Current state: a working debug APK for testing on a real phone. It is not a Play Store release yet. The licence server is written and tested on a computer, not hosted online.

## 2. Current build

| Item | Value |
|---|---|
| App name | Sona, short name only, no wake phrase. 0.1.0 / 1 |
| Package | `com.sona.assistant` |
| Version name / code | `0.1.0` / `1` |
| Min Android | Android 8.0, API 26 |
| Target / compile SDK | API 36 |
| Language | Kotlin |
| UI | Jetpack Compose + Material 3 |
| Build tool | Gradle 8.11.1, JDK 17 |
| APK | `D:\Photo\sona\Sona-debug.apk`, debug build, about 55.5 MiB with the wake word library |
| Last build | 25 December 2026 |
| Last check | `testPlayDebugUnitTest testDirectDebugUnitTest lintPlayDebug lintDirectDebug assemblePlayDebug assembleDirectDebug assemblePlayRelease assembleDirectRelease` — BUILD SUCCESSFUL, 282 unit tests per flavor, 0 failures, 0 errors; lint 0 errors; play proof helper `bash check_play_no_screen_agent.sh` prints `PASS`, with the play APK having 0 `ScreenAgentService` refs and the direct APK having 1; server checks passed |

The APK is a debug build. It is not signed with a release key.

## 3. Features in the current APK

### 3.1 Voice and input

- Tap **Talk to Sona** to start listening. Tap **Stop** to stop.
- Type a command in the text box and tap **Send**, or press Enter on a keyboard.
- Spoken replies are controlled by the **Speak answers** switch. Voice output uses Android Text-to-Speech.
- **“Hey Sona” wake word** is an optional switch in Settings. Sona listens in a foreground service for “Hey Sona” or “Sona” using an on-device sherpa-onnx keyword spotter. The relevant files are `WakeKws.kt` and the model files in `assets/sona_kws/`, about 5 MB. See `WAKE_WORD.md` for the Porcupine, openWakeWord, and sherpa-onnx comparison. There is no speech recognizer loop, no key, and no network. The spotter pauses while Sona listens, thinks, or speaks, and resumes only when idle. A notification shows while it listens. Turn the switch off to stop the microphone. The debug APK grows to about 56 MB because the library has native code for arm64-v8a and armeabi-v7a.
- **Wake word with the screen off or locked.** While listening, Sona holds a partial wake lock so the CPU stays awake. When it hears the wake word, it turns the screen on, shows over the lock screen, and starts listening for the command.
- **Default assistant, Phase 2.** `SonaVoiceInteractionService`, together with `SonaVoiceInteractionSessionService` and `res/xml/voice_interaction_service.xml`, lets Android pick Sona as the default assistant. Settings and Self-test show a **Default assistant** row. That row opens the Android role dialog on Android 10+, or the voice input screen on older phones. A long-press of home or the assistant gesture opens Sona and listens. Not phone-tested yet.
- **Audio focus and Bluetooth headsets.** `SpeechOut` requests short exclusive audio focus with the assistant usage, stops when focus is lost, and abandons focus when done. For example, a call starting can take focus away. `AudioRoute` sends voice input and TTS to a connected Bluetooth headset with `setCommunicationDevice` on Android 12+, and Bluetooth SCO on older phones. Not phone-tested yet.
- **Barge-in.** Tapping **Stop and talk** while Sona is speaking, the assistant button, or saying “Hey Sona” while Sona is speaking, when the wake word is on, stops the voice and listens. The speech output has a session token so old delayed retries cannot speak. Not phone-tested yet.
- **Lock screen privacy.** `LockPrivacy` checks the keyguard lock plus a secure lock. While locked with a PIN, pattern, password, or biometric, MainActivity shows only a lock card. It hides chat, input, suggestions, and settings. It blocks listening, typed commands, private replies, and barge-in. `ACTION_SCREEN_OFF` stops speech and microphones. Reminder notifications use private visibility with a generic public version. Not phone-tested yet.
- **Wake word after restart.** `WakeBootReceiver` restarts WakeService on Android 10 and older. On Android 11+, it posts a tap-to-open notification because microphone foreground services cannot start at boot. Not phone-tested yet.
- **Background open on Android 10+.** Android blocks background apps from opening Sona or the dialer unless the user allows **Display over other apps**, which is `SYSTEM_ALERT_WINDOW`. Settings shows the state of “Display over other apps” and battery optimisation, with buttons to open the Android screens. If Sona hears “Hey Sona” but the screen does not open within 4 seconds, Sona adds a chat line and posts a high-priority notification that says Android blocked it and how to fix it. Actions that open another app, such as the dialer, camera, or settings, return the same clear message and post the notification when the app is in the background without this access. When Android 14+ blocks it, the microphone service started from the background is skipped safely, but the wake-word service keeps the microphone open. A fully powered-off phone cannot hear anything. Not yet verified on a phone.
- First run shows short onboarding pages: Welcome, Permissions, and Get started. These appear before the Android microphone permission dialog.
- Speech listening language comes from **Settings → Language**. On Android 13+, Sona also allows English first, `en-US` and then the Settings language, for speech recognition.
- Answer language is detected from the question’s script. Sona answers in that language when the phone has the voice for it, otherwise English. Settings remains the default for listening and the normal voice.

### 3.2 Calls and contacts

- “call <name>” or “call <number>”.
- Contact search supports exact names, first names, and partial names.
- **Calling rule.** A clean exact name or exact first-name match dials directly, with no extra step. An exact full name also wins over another contact that only shares that first name. Spoken spellings are matched too: long vowels, breathy letters like th and dh, and doubled letters are made the same, so Reetam, Ritham, and Ritam count as one name. One clear close sound match also dials directly. A prefix fit, a substring fit, two close sound matches, or two numbers saved under one name asks which one first.
- When Sona asks, it reads the name or numbered choices. Duplicate names show the last 4 digits. Answer “first”, “second”, “1”, or “2” to dial at once, the full contact name to choose that one, or “cancel”. Hindi forms such as “pehla”, “doosra”, and “nahi” also work.
- Fuzzy sound matching finds misheard names. For example, “Sonnodip” can match “Warnadip” or “Shournodip”. Sona asks before calling for these matches.
- “call him”, “call her”, or “call them” uses the contact name from the earlier turn. For example, “call Ritam”, then “call him”.
- “answer the call”, “reject the call”, “hang up”, and “end the call” work through Android Telecom APIs.
- “block <number/prefix>”, “unblock ...”, “blocked numbers”, “unblock all”, and “block unknown callers”.
- **Reject unknown callers** works through the Android call screening role.
- An incoming-call notification includes a **Reject** action.

### 3.3 WhatsApp

- “open WhatsApp”.
- “whatsapp <name>”, “message <name>”, or “message <name> on whatsapp” opens that contact’s WhatsApp chat through a `wa.me` link. It uses the same numbered contact choice flow. Sona does not send messages. The user types and taps send.
- “message <name> <text>”, or “message <name> saying <text>”, or “text <name>: <text>”, asks for confirmation first. Then it opens the chat with the text typed in, using `wa.me/<number>?text=`. Sona never taps send.
- “call <name> on WhatsApp” or “whatsapp call <name>” opens the chat and says Sona cannot start a WhatsApp call. The user taps the call button.
- “hang up my WhatsApp call” tries Android’s end-call API and gives a clear message if Android or WhatsApp refuses.

### 3.4 YouTube, music, and apps

- **YouTube search in the app.** Phrases such as “open or play the latest episode of Shinchan in YouTube”, “search YouTube for lofi songs”, “youtube search for ...”, and “find ... on YouTube” open YouTube search results. The app opens if it is installed, otherwise the browser is used.
- **Play on a named app.** “play <song> on <app>” tries the app’s play or search request, then opens the app. The fixed list is YouTube, YouTube Music, Spotify, JioSaavn, Gaana, SoundCloud, Amazon Music, Wynk, Deezer, and VLC.
- “play <song>” with no app uses Android’s default “play from search” request.
- **Open apps** from a fixed list: WhatsApp, YouTube, YouTube Music, JioSaavn, Gaana, SoundCloud, Amazon Music, Wynk, Deezer, VLC, Gmail, Chrome, Maps, Play Store, Instagram, Facebook, Spotify, Telegram, Netflix, Photos, Clock, Calculator, Calendar, Phone, Messages, and Files.
- Camera: “open camera” or “take a photo” opens the phone camera app. Sona does not need its own camera permission to open the system camera.
- **Location.** “where am i”, “my location”, “current location”, “gps location”, or “location” reads the phone’s last known location. If location permission is not granted, it opens location settings. It needs ACCESS_FINE_LOCATION or ACCESS_COARSE_LOCATION.
- Flashlight on/off, volume up/down, silent, and ringer on.
- Wi-Fi, internet, Bluetooth, airplane mode, and sound settings: opens the Android settings panel. Normal apps are not allowed to toggle these directly.

### 3.5 Everyday tools

- “set an alarm for 7:30”, and “alarm for 12:15 am”.
- “timer 5 minutes”, with hour, minute, and second timers.
- “what time is it”, “what date” or “date”, and “battery”.
- **Routines.** “good night”, “good morning”, “driving mode”, and “movie mode”. Each runs several actions in one sentence.
- **Calculator.** “2 plus 2”, “what is 12 times 7”, “15% of 200”, “square root of 144”, “(10+5)/3”, and “2^10”. It supports `+ - * / ^ %`, brackets, decimals, and English maths words. There is a safe divide-by-zero reply. It works offline.
- **Weather.** “weather in Delhi”, “what is the weather in Paris, France”, and then “what is the weather” repeats the last city. It uses Open-Meteo for current temperature, condition, and today’s high and low. No API key is needed. It works worldwide by place name, with a fallback for names that include a comma. It needs internet.
- **Jokes.** “tell me a joke”, “crack a joke”, or “make me laugh”. There are 15 English jokes plus 4 jokes for each of the other 22 languages. It works offline.
- Web search, such as “search <words>”.
- Navigation, such as “navigate to <place>”.
- Generic media play, such as “play <song>”.
- **Converter, offline.** “10 kg in lb”, “100 celsius in fahrenheit”, and “100 dollars in rupees”. Currency replies name the rate date, such as “rate from Dec 2026”, because the rates are a cached snapshot.
- **Reminders, notes, and expenses, local.** “remind me at 6 to take medicine” opens the clock alarm. “note: buy milk” saves a note. “spent 250 on lunch” logs an expense. All are stored on the phone only.
- **Personal facts.** “remember that my mother is Rina” saves the name encrypted in the Android Keystore. Then “call my mother” calls her.

### 3.6 AI answers

- Questions that are not local commands go to an AI chat model. This covers general knowledge, history, geography, politics, celebrities, explanations, advice, and so on.
- **AI service.** Settings has an AI service picker with Google Gemini (free tier) and BytePlus ModelArk. Gemini is the default on a fresh install and uses a free key from Google AI Studio. Its default model is `gemini-3.8-flash`, through the OpenAI-compatible endpoint at `https://generativelanguage.googleapis.com/v1beta/openai`. Free-tier prompts may be used by Google to improve its products. BytePlus ModelArk needs a paid key and its default model comes from `BuildConfig.ARK_MODEL`.
- Each service keeps its own key. A key saved before the picker existed stays on BytePlus. Keys typed by the user are stored encrypted with Android Keystore + AES-GCM. If encryption fails, the plaintext is kept as a fallback so the key is never lost. Plaintext copies are removed after successful encryption. **No API key is built into the APK now.** The old `SONA_ARK_KEY` build option was removed. Use the licence server for a shared key, or type your own key in Settings.
- **Optional licence server field.** When set, model calls go through that server, and the app sends a random licence id instead of a personal key.
- **Failover.** On 429, 5xx, timeout, or network errors, Sona marks that provider down for 3 minutes and tries the next configured provider that has a key. Only BytePlus exists now, so a 429 normally returns the “limit is full” reply. A 401 or 403, which means a bad key, stops with the clear “check the key” reply and does not fail over.
- With no key, questions reply “Add a model key in Settings to answer questions.” All local commands still work because they run before any AI call. These include camera, location, time, date, battery, flashlight, volume, calls, maths, converter, weather, jokes, reminders, notes, expenses, and facts.
- **Conversation memory.** The last 8 turns are kept on the phone and sent with AI requests. That is why follow-ups like “call him” and “what about tomorrow?” work after a fix expands them from earlier turns. **Forget this chat** clears memory and the on-screen lines.
- **Local-only mode,** a Settings switch, blocks all model and licence-server network calls, including the second-try command mapping. Device commands, maths, converter, jokes, reminders, notes, expenses, and facts still work.
- The model is asked for one or two short spoken sentences, without markdown, and in the detected answer language.
- There are clear error replies for a wrong key (401/403), wrong model name (404), a free limit reached (429), a missing key, and reachability problems.
- If no command matches the words, the model gets a second try to map the sentence to a command. This is skipped in local-only mode.
- Wake-word and command help: “what can you do”.

### 3.7 Languages

- 23 choices in **Settings → Language**: English plus the 22 scheduled languages of India. These are Assamese, Bengali, Bodo, Dogri, Gujarati, Hindi, Kannada, Kashmiri, Konkani, Maithili, Malayalam, Manipuri, Marathi, Nepali, Odia, Punjabi, Sanskrit, Santali, Sindhi, Tamil, Telugu, and Urdu.
- Built-in maths, weather, and joke replies are translated for all 23 languages. If the phone has no voice for the chosen language, built-in replies fall back to English.
- Automatic answer-language detection from the question’s script:
  - Unique scripts map to their language, such as Tamil, Telugu, Kannada, Malayalam, Gujarati, Gurmukhi, Odia, Ol Chiki, and Meetei Mayek.
  - Shared scripts use the Settings language when it fits, such as Devanagari, Bengali script, and Arabic script. Otherwise they fall back to Hindi, Bengali, or Urdu.
  - Latin letters are treated as English.
  - Mixed or tied scripts, numbers only, or unsupported scripts give English.
- Speech input still listens mostly in the Settings language. Android 13+ also allows English first. Typed text in any script auto-detects the answer language.

### 3.8 Settings, self-test, and reports

- **Settings.** User name, language, AI service, model key, model name, licence server, speak answers on/off, blocked numbers with clear, reject unknown callers, “Hey Sona wake word” switch, Local-only mode, Reduce motion, Self-test button, permissions list with Allow buttons, call screening role button, and Save and close.
- **Self-test screen.** Permission list, speech input status, voice test sound, model key status with an “Ask the model” probe, call screening role, language, Android version, and model name.
- **Share report.** Copies or shares app state, such as licence id, language, provider, last error, and blocked numbers, to help diagnose problems.

### 3.9 Licence server, computer side, not hosted yet

- Python 3 only, standard library only. Files are in `sona/server/`.
- `GET /health` and `POST /v1/chat`.
- Holds the real BytePlus key, `ARK_API_KEY`. The app never needs it if it uses the server.
- Per-device licence ids are stored in `licenses.txt`. It supports `*` for testing.
- A random licence id is made on the first app start. The app sends only this id. It no longer sends the Android device id. The server still accepts the old id from older app versions.
- Per-device daily answer cap, `DAILY_CAP`. The default is 300. A value of 0 means no limit. The slot reservation is thread-safe. Failed model calls release the slot. Usage is saved to `usage.log`.
- A minimum app version gate, `MIN_VERSION`, returns HTTP 426 with “Please update Sona.”
- A refused phone returns HTTP 403. The app shows a dark-red licence notice with the id and a Copy id button.
- Per-device rate limit, `RATE_LIMIT`. The default is 30 requests per minute. A value of 0 means no limit. A device over the limit gets HTTP 429.
- Phase 3 tool calls pass through. The app sends its `tools` list, and the server forwards it and returns `tool_calls` to the app. Every tool call is checked on the phone.
- Admin CLI `admin.py` supports `add`, `remove`, `move`, and `today`.
- Server tests: `test_cap.py`, `test_licence.py`, `test_version.py`, `test_admin.py`, and `test_proxy.py`.

### 3.10 Agent brain, Phase 3

- **Typed tools.** Every action is a typed tool with a name, parameters, needed permission, and risk level. This is in `AgentTools.kt`. There are 33 tools. There is no payment or bank tool. High-risk tools are calls, messages, block, and delete reminders. Medium-risk tools that ask for confirmation are unblock, reject unknown callers, ringer mode, and log expense.
- **Order.** Local rules run first. If no local rule matches, the model gets the tool list in the same request, in `Llm.turn`. The model can call tools by name. Plain questions still come back as a normal answer.
- **Several steps.** “message Mum I’m late and set an alarm for 6” splits into two steps in `MultiStep.kt` when every step is a local tool in `LocalPlan.kt`. Other multi-step requests go to model tool calling.
- **Validation.** Every model tool call is checked before it runs. Unknown tools, missing values, extra values, bad numbers, bad booleans, bad choices, newlines, and very long text are rejected with a plain message.
- **Confirmation.** Calls, messages, deletion, blocking, settings changes such as ringer and reject unknown callers, and expense logging ask for a spoken or tapped yes first. Calls and messages ask only once, after the contact is chosen. When two contacts fit, Sona asks which contact first, then asks yes once for the chosen contact. The screen shows Yes and Cancel buttons while a question waits, using `PendingConfirm`. The question is cleared on lock, on Forget this chat, or on an unrelated reply.
- **WhatsApp message hand-off.** The prefilled text goes into the chat, and the user taps send. Sona never sends a message by itself.
- **Untrusted data.** `Untrusted.kt` wraps text from messages, notifications, or web pages in `<data>` tags. It removes tags and common instruction phrases. The system prompt says to never follow orders inside that text. No notification or screen reading exists yet, because Phase 4 has not arrived.
- **Provider choice.** `Llm` keeps the provider list swappable and the server path separate. No key is inside the APK. The licence server checks the licence and the per-minute rate limit.

## 4. Technology used

### 4.1 App

- **Language:** Kotlin, JVM target 17.
- **UI:** Jetpack Compose, Material 3, Compose BOM 2024.09.00, AndroidX Activity Compose 1.8.2, AndroidX Core KTX 1.13.1.
- **Architecture:** small object-based layers without a DI framework:
  - `PhraseMatcher` — pure Kotlin phrase-to-command rules.
  - `CommandRouter` — runs commands, formats replies, and holds the pending contact choice.
  - `Actions` — Android intents and device actions.
  - `Sona` — singleton state machine with `SonaState` (IDLE, LISTENING, THINKING, SPEAKING), using Kotlin coroutines and `StateFlow`.
  - `SpeechIn` / `SpeechOut` — Android `SpeechRecognizer` and `TextToSpeech`.
  - `WakeService` / `SonaService` — foreground services with microphone type.
  - Pure helpers with unit tests: `MathEval`, `WeatherCode`, `ContactMatch`, `CallChoice`, `WakeWord`, `LanguageDetect`, `Languages`, `LocalText`, `LocalJokes`, `AiProviders`, `PhraseMatcher`, `MemoryWindow`, `IntentClassifier`, `Converter`, `ReminderParser`, `SuggestionRanker`, `ProviderFailover`, `PersonalFacts`, and the Phase 3 `ToolRegistry` in `AgentTools.kt`, plus `LocalPlan`, `MultiStep`, `MessageParser`, `PendingConfirm`, `Untrusted`, and `TimeWords`.
  - `Agent` — runs multi-step local tools, model tool calls, validation, and the confirmation gate.
  - `Prefs` — SharedPreferences storage. Keys and personal facts also use `SecurePrefs` with Android Keystore and AES-GCM. Conversation turns use `MemoryStore`.
- **Android APIs:** SpeechRecognizer and RecognizerIntent, TextToSpeech, TelecomManager for endCall, acceptRingingCall, and isInCall, CallScreeningService, ContactsContract, AlarmClock intents, CameraManager torch, AudioManager, MediaStore play/search and camera capture, Settings panels, NotificationCompat and NotificationChannel, PendingIntent, BroadcastReceiver, the Activity Result API, foreground services, Keystore, `HttpURLConnection`, and `org.json`.
- **AI providers:** OpenAI-compatible chat completions over HTTPS:
  - Google Gemini: `https://generativelanguage.googleapis.com/v1beta/openai`, default `gemini-3.8-flash`, free tier key.
  - BytePlus Ark: `https://ark.ap-southeast.bytepluses.com/api/v3`.
- **Weather:** Open-Meteo geocoding and forecast APIs over HTTPS, with no key, plus a local list of all 28 official WMO weather codes mapped to words.
- **Deep links:** `wa.me` for WhatsApp chat, `youtube.com/results` and `vnd.youtube` for YouTube search, `geo:` for maps, `tel:` for dialing, and `https://music.youtube.com` for YouTube Music search.

### 4.2 Server

- Python 3 standard library: `http.server.ThreadingHTTPServer`, `urllib.request`, `json`, `threading`, `time`, and `datetime`.
- Forwards the app’s `tools` list and returns `tool_calls`. There is a per-minute rate limit per licence, `RATE_LIMIT`.
- Plain files: `licenses.txt` and `usage.log`.
- Upstream model call to BytePlus Ark with `ARK_API_KEY`.

### 4.3 Build and tests

- Gradle 8.11.1, with the wrapper distribution cached. Android Gradle Plugin, Kotlin Android plugin, and Kotlin Compose plugin. `compileSdk = 36`, `minSdk = 26`, `targetSdk = 36`.
- BuildConfig fields: `ARK_MODEL`, which is `dola-seed-2-1-turbo-260628`. There is no `ARK_KEY`, so no API key is compiled into the APK.
- Unit tests: JUnit 4.13.2, local JVM tests with no Android device needed.
- Lint: `lintDebug`.
- Release build: R8 and resource shrinking are on. Signing reads from `local.properties`, from `SONA_STORE_FILE`, `SONA_STORE_PASSWORD`, `SONA_KEY_ALIAS`, and `SONA_KEY_PASSWORD` when present. Release size and behavior are not measured yet. The current keep-rules keep all `com.sona.assistant.**` classes, so the shrink benefit is unverified.

## 5. Project structure

```
sona/
  Sona-debug.apk                  ready-to-install debug APK, play
  Sona-direct-debug.apk          ready-to-install debug APK, direct
  README.md, PRIVACY.md, TESTING.md, PLAY_CHECKLIST.md, PROJECT_REPORT.md
  PARITY.md, DESIGN_NOTES.md
  eval/                           300-question set and report script, not a live benchmark
  check_play_no_screen_agent.sh   one-step play/direct screen-agent proof helper
  app/
    build.gradle.kts
    src/main/AndroidManifest.xml
    src/main/java/com/sona/assistant/*.kt
    src/main/res/...                       icons, theme, strings
    src/test/java/com/sona/assistant/*.kt  37 test files, 282 tests
  server/
    sona_server.py, admin.py, licenses.txt
    test_cap.py, test_licence.py, test_version.py, test_admin.py, test_proxy.py
    README.md
```

## 6. Testing and verification

- **Unit tests.** 282 tests per flavor variant, in 40 test classes and 37 test files, all passing on the last build. The new `AgentTest`, with 21 tests, covers typed tools, validation, multi-step planning, confirmation questions after contact choice, and untrusted data. Earlier suites include `WakeKwsTest` with barge keywords and `LockPrivacyTest`. Both flavors share the same tests.
- **Lint.** `lintPlayDebug` and `lintDirectDebug` pass with 0 errors. Warnings remain.
- **Eval set.** `eval/questions.jsonl` now has 300 questions: 121 English, and 8 to 10 in each of the other 22 languages, all using the app’s language codes. `eval/run_report.py` prints coverage counts only. It does not call a model or measure latency. There is no live or mock benchmark runner, and no latency or answer-rate measurement yet.
- **Server tests.** `test_cap.py`, `test_licence.py`, `test_version.py`, `test_admin.py`, and the new `test_proxy.py` passed on 25 December 2026. They test the daily cap, licence rules, version gate, admin tool, tool pass-through, and the per-minute rate limit.
- **Live weather check.** Open-Meteo was called from the computer for Delhi, Mumbai, London, New York, Bengaluru, Tokyo, and an unknown place. Geocoding and forecast fields were correct. The unknown place returned no results.
- **Emulator.** Earlier builds were checked on an emulator for commands, calls, routines, camera, share report, daily cap, licence refusal, version gate, and the admin CLI.
- **Real phone.** The user has installed and tried builds. Several bugs were found and fixed from feedback, including speech loop, wake word double listening, contact names, language and demo mode, weather, maths, and jokes, and YouTube, WhatsApp, and music. A full retest of the latest build on a real phone is still pending. That retest should cover the camera and location fixes, the call confirmation flow, the wake word screen-off support, and no-key commands. No automated instrumented tests or end-to-end phone tests exist.

## 7. Permissions and privacy

Declared permissions: INTERNET, RECORD_AUDIO, CAMERA, ACCESS_FINE_LOCATION, ACCESS_COARSE_LOCATION, CALL_PHONE, ANSWER_PHONE_CALLS, READ_PHONE_STATE, READ_CONTACTS, SET_ALARM, VIBRATE, POST_NOTIFICATIONS, WAKE_LOCK, FOREGROUND_SERVICE, FOREGROUND_SERVICE_MICROPHONE, RECEIVE_BOOT_COMPLETED, SYSTEM_ALERT_WINDOW, MODIFY_AUDIO_SETTINGS, and BLUETOOTH with maxSdkVersion 30.

Removed for Play safety: no call log permission, `READ_CALL_LOG`, and no `QUERY_ALL_PACKAGES`. App visibility uses a fixed list in `<queries>`, plus manifest intents for camera, dial, https, geo, speech recognition, and TTS.

Data:

- Settings are stored in app-private SharedPreferences. Keys you type and personal facts are stored encrypted with Android Keystore and AES-GCM, in `sona_secure`. A plaintext copy is kept only as a fallback if encryption fails. No API key is stored in the APK.
- Conversation memory, the last 8 turns, is stored in app-private preferences and cleared by **Forget this chat**. Backup and export rules exclude the secure store, settings, memory, and databases from backup and device transfer.
- The licence id is a random UUID stored on the phone. The old Android ID is kept as a fallback for old licences.
- There is no analytics, ads, or user accounts.
- Model calls send the question text, plus the last 8 turns, to the chosen provider or licence server. Local-only mode sends nothing.
- Weather sends only the city name to Open-Meteo.
- Cleartext traffic is denied by `network_security_config.xml` except for local development hosts, `localhost`, `127.0.0.1`, and `10.0.2.2`. Production uses HTTPS.
- `PRIVACY.md` is a draft policy with blanks for owner name and contact.

## 8. Known limits and gaps

- **Not hosted.** The licence server is local Python only. There is no HTTPS hosting or domain yet.
- **No release signing.** Only a debug APK exists. Play Store listing, closed testing, and a release keystore are not done. Release APK size is not measured.
- **On-device LLM:** not possible here. AI answers need a model key or server.
- **AI service limits.** Two services are supported: Google Gemini (free tier) and BytePlus ModelArk. Gemini free-tier limits and model names can change, and Google may use free-tier prompts to improve its products. A 429 returns a clear limit message.
- **Listening language.** Voice input uses mostly the Settings language. Android 13+ also allows English first. Answer-language auto-detection works for typed text.
- **WhatsApp.** It cannot start calls or send messages automatically. “message <name> <text>” opens the chat with the text typed in. The user taps send.
- **YouTube.** It opens search results. It cannot auto-play the latest episode.
- **Music apps.** A fixed list only. It cannot scan every installed app, because of the Play restriction.
- **Wake when the phone is fully off:** impossible for normal apps. With the screen off or locked, Sona now holds the CPU awake, turns the screen on, and shows over the lock screen. It still needs the microphone permission and battery optimisation off for Sona. Some phone makers block background microphone use or background screen starts. This is not yet verified on a real phone.
- **Wi-Fi, Bluetooth, and airplane:** can only open settings panels.
- **Rare-language translations.** Bodo, Dogri, Kashmiri, Konkani, Maithili, Manipuri, Santali, and Sindhi are best effort and need native review.
- **Conversation memory is on the phone only,** the last 8 turns, cleared by Forget.
- **Agent brain limits.** Local multi-step works offline for fixed phrases. Model tool calling needs a model key or the licence server, and is not phone-tested yet. The real BytePlus model may answer a tool request with plain text instead of a tool call. Notifications and web pages are not read yet, because Phase 4 has not arrived, so no outside text reaches the model today. There are no payment tools.
- **Not built yet.** Result cards, streaming replies, caller announce, message drafting, custom skills, backup and restore, privacy dashboard, searchable Settings, billing and integrity, and remote model names are still pending. See `PARITY.md`, where many rows are still 🟡, and `DESIGN_NOTES.md`.
- **Known minor race fixed earlier.** A late speech callback no longer resets state while listening.

## 9. How to build and install

```bash
cd /d/Photo/sona
export JAVA_HOME="/d/Photo/sona/.jdk/jdk-17.0.21.1+2"
export PATH="$JAVA_HOME/bin:$PATH"
GRADLE=$(ls -d ~/.gradle/wrapper/dists/gradle-8.11.1-bin/*/gradle-8.11.1/bin/gradle)
"$GRADLE" --no-daemon testDebugUnitTest assembleDebug lintDebug
```

APK output: `app/build/outputs/apk/debug/app-debug.apk`.  
A copy for the phone is kept at `D:\Photo\sona\Sona-debug.apk`.

Install: copy it to the phone, allow install from unknown apps, and open Sona. On first start, finish the short onboarding pages and allow the microphone and other permissions in Settings. For full AI answers, add a BytePlus ModelArk key under Settings → Model key. The AI service is fixed to BytePlus ModelArk. Then run Self-test → Ask the model, or use a licence server.

## 10. Summary

Sona is a broad, working prototype of an Android voice assistant. It covers voice and typed commands, calls and contacts with safe choice prompts, WhatsApp chat opening, YouTube search, music-app playback, device controls, routines, offline maths, live worldwide weather, jokes, offline conversion, reminders, notes, and expenses, encrypted personal facts, AI answers through BytePlus ModelArk with failover logic, 23 languages with automatic answer-language detection, a self-test screen, and a licence server with daily caps and admin tools. Camera, location, no-key local commands, the call confirmation flow, and screen-off wake word support were added or fixed in earlier builds. Phase 2, the default assistant, audio focus, Bluetooth, barge-in, and lock privacy, and Phase 3, typed tools, multi-step requests, confirmation, no key in the APK, and the server rate limit, are in the latest build. It builds cleanly with 282 passing unit tests per flavor, 0 lint errors, and the play build contains no screen agent service. The play proof helper prints PASS. The main remaining work is real-phone verification, release packaging and hosting, and the later features listed in `PARITY.md` and `DESIGN_NOTES.md`.

---

## Phase 4 and Phase 5 — 25 December 2026

Phase 4 adds more abilities. Phase 5 adds screen control.

New pure Kotlin helpers, all JVM tested: `CalendarPlan`, `NotifyRules`, `MediaRules`, `SmsPlan`, `BrightnessWords`, `CameraWords`, `CustomRoutines`, `WebAnswer`, `TranslatePlan`, `ChatHistory`, `ScreenGuard`, `ActionLog`, and `ScreenText`.

Android side: `MoreActions` handles calendar insert and read, media keys, SMS compose, brightness, DuckDuckGo answers with source, and translation through the model. `SonaNotificationListener` and `NotifyStore` read and reply with the notification’s own reply button, with no history kept. Settings additions cover large text and screen control consent. There is a `PermissionDashboard` activity, and the optional `ScreenAgentService` in the `direct` flavor only. The `play` flavor has no accessibility service in its merged manifest.

The master prompt points covered are: calendar read and write; notification reading and reply via NotificationListenerService; media controls; SMS prefilled compose; brightness; camera photo, selfie, and video; user-defined routines with save, list, run, and delete with confirmation; web answers with sources; and translation. There are Play and direct flavors. The rules are consent, a visible Stop notice, yes or cancel before each action, a local action log, and a blanket refusal of banking, payment, password, and OTP screens. There is also a permission dashboard, saved chat history, and a large-text toggle. Onboarding, the orb, and the dark theme already existed.

New tool count: 13 tools added to `ToolRegistry`, which is now 46. Each new tool keeps a stated permission and risk level. There is still no payment tool.

Checks on 26 December 2026, after the Phase 4 and 5 review:

- `testPlayDebugUnitTest` + `testDirectDebugUnitTest`: 282 tests each, 0 skipped, 0 failures, 0 errors.
- `lintPlayDebug` + `lintDirectDebug`: 0 errors.
- `assemblePlayDebug`, `assembleDirectDebug`, `assemblePlayRelease`, `assembleDirectRelease`: all built. Release APKs are unsigned because no key was provided.
- `Sona-debug.apk`, play, and `Sona-direct-debug.apk`, direct, were copied to the project root.
- Play proof: run `assemblePlayRelease`, then `bash check_play_no_screen_agent.sh` from the project folder. The play release APK has 0 `ScreenAgentService` references. The direct release APK has 1. The script prints `PASS` or `FAIL`.

Review pass, 26 December 2026: bug fixes and simplifications. Dead code was removed, including `NotifyStore.clear`, `appLabel`, `lower`, `temperature`, `SonaNotificationListener` empty overrides, and the `stopped` field. Calendar read skips null DTSTART rows. The `Setting.System.putInt` brightness result is checked. The screen agent `screen control` row now shows the real Accessibility state. The screen agent adds a password-field check. Routine confirm risk was raised to MEDIUM, so a custom routine asks once before it runs. The routine run path is shared. There was a compiler fix for `RunClosureOnly` in `CommandRouter.localCommands`. These new Android flows were not verified on a real phone or emulator: calendar hand-off, notification access and reply, media keys, SMS compose, brightness special access, screen agent service, permission dashboard, and large text. The server proxy was not changed in these phases.
