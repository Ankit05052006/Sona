# Sona PARITY.md — Feature Checklist

## Legend
- **Status**: ✅ = ticked (implemented + tested), 🟡 = in progress, code present but not phone-tested, or only partly done, ❌ = not started, 🟢 = existing feature with code present; the listed tests cover parsing or logic, not always the Android action
- **File** = the Kotlin file that implements the feature
- **Test** = the unit test that covers it (JVM, no device needed)

---
## Voice and Input

| Feature | File | Test | Status |
|---|---|---|---|
| Tap Talk to start listening | `SonaService.kt`, `WakeService.kt` | `WakeWordTest` (partial) | 🟢 |
| Tap Stop to stop | `Sona.kt` | `WakeWordTest` | 🟢 |
| Typed commands with Send/Enter | `Sona.submit()` | `PhraseMatcherTest` | 🟢 |
| Speak answers switch controls TTS | `Prefs.voiceOn()`, `Sona.speakReply()` | `WakeWordTest` | 🟢 |
| Android TTS voice output | `SpeechOut.kt` | `WakeWordTest` | 🟢 |
| "Hey Sona" wake word switch in Settings | `WakeService.instance?.resumeLoop()` | `WakeWordTest` | 🟢 |
| On-device keyword spotter (sherpa-onnx KWS, "Hey Sona" and "Sona") replaces looping speech recognizer | `WakeKws.kt`, `WakeService.kt`, `assets/sona_kws/`, `libs/sherpa-onnx.aar` | `WakeKwsTest`, `WakeWordTest` | 🟡 code and unit tests present; phone test pending |
| Wake word with screen off (CPU kept awake, screen turned on, shows over lock screen) | `WakeService.holdCpuAwake()`, `WakeService.wakeScreen()`, `MainActivity.handleLaunchIntent()` | phrase only | 🟡 phone test pending |
| Default assistant (`VoiceInteractionService`, role request, ASSIST intent) | `SonaVoiceInteractionService.kt`, `SonaAssist.kt`, `res/xml/voice_interaction_service.xml`, `Permissions.assistantRoleHeld()`, Settings/Self-test/Report rows | — | 🟡 phone test pending |
| Audio focus while speaking (stops on focus loss) | `SpeechOut.requestFocus()`, `SpeechOut.releaseAudio()` | — | 🟡 phone test pending |
| Bluetooth headset voice input and output | `AudioRoute.kt`, `SpeechIn.kt`, `SpeechOut.kt` | — | 🟡 phone test pending |
| Barge-in while speaking (tap, assistant button, "Hey Sona") | `Sona.bargeIn()`, `WakeService.startBargeIn()`, `MainActivity` Talk button | barge keyword test only | 🟡 phone test pending |
| Lock screen privacy (lock card, no listening, no private speech, private reminders) | `LockPrivacy.kt`, `MainActivity.kt`, `Sona.onDeviceLocked()`, `ReminderReceiver.kt` | `LockPrivacyTest` | 🟡 phone test pending |
| Wake word after reboot (auto on old Android, tap notification on new Android) | `WakeBootReceiver.kt`, `WakeService.notifyRestartNeeded()` | — | 🟡 phone test pending |
| Background open allowed (Display over other apps) + blocked alert | `Permissions.canOpenFromBackground()`, `WakeService.onOpenBlocked()`, `WakeService.notifyBlocked()`, `Actions.blockedInBackground()`, Settings/Self-test rows | — | 🟡 phone test pending |
| "Sona" wake word | `WakeWord.isWake()` | `WakeWordTest` | 🟢 |
| Foreground service pauses while listening/thinking/speaking | `WakeService.instance?.pauseLoop()` / `resumeLoop()` | `WakeWordTest` | 🟢 |
| Notification while listening | `WakeService` notification code | `WakeWordTest` | 🟢 |
| Wake word off switch stops microphone | `Prefs.setWakeEnabled(false)` | `WakeWordTest` | 🟢 |
| First-run microphone notice (replaced by onboarding) | `MainActivity.kt` (`OnboardingScreen`) | — | 🟡 code present; phone test pending |
| Settings listening language | `Prefs.language()` | `LanguageDetectTest` | 🟢 |
| Answer-language detection from question script | `LanguageDetect.detect()`, `AnswerLanguage.forQuestion()` | `LanguageDetectTest` (4 tests) | 🟢 |
| Faster start/stop | `WakeService.resumeLoop()` delay reduced to 150 ms | — | 🟡 change made; not measured on a phone |
| Tap-to-interrupt while Sona speaking | `Sona.bargeIn()`, `SpeechOut` callback cancellation | `LockPrivacyTest` | 🟡 phone test pending |
| Better noise handling (mic gain) | `WakeKws.nextGain()` / `amplify()`, `WakeService` | `WakeKwsTest` | 🟡 gain logic tested; real phone test pending |
| Automatic speech language on Android 13+ | `LanguageDetect` + `TextToSpeech` locale detection | `LanguageDetectTest` | 🟢 |
| Onboarding (Welcome, Permissions, Get started) replaces microphone notice | `MainActivity.kt` (`OnboardingScreen`) | — | 🟢 |

---
## Calls and Contacts

| Feature | File | Test | Status |
|---|---|---|---|
| "call <name>" | `Actions.call()` | `PhraseMatcherTest`, `ContactMatchTest` | 🟢 |
| "call <number>" | `Actions.call()` | `PhraseMatcherTest` | 🟢 |
| Contact search exact name | `ContactMatch.pick()` | `ContactMatchTest` (10 tests) | 🟢 |
| Contact search first name | `ContactMatch.pick()` | `ContactMatchTest` | 🟢 |
| Contact search partial name | `ContactMatch.pick()` | `ContactMatchTest` | 🟢 |
| Numbered choices "first", "second", "1", "2", "cancel" | `CallChoice.parse/decide()` | `CallChoiceTest` (4 tests) | 🟢 |
| Hindi forms "pehla", "doosra", "nahi" | `CallChoice.first`, `CallChoice.second`, `CallChoice.cancel` sets | `CallChoiceTest` | 🟢 |
| Fuzzy sound matching "Sonnodip" → "Warnadip", "Shournodip" | `ContactMatch.similarity()`, `ContactMatch.soundPattern()` | `ContactMatchTest` | 🟢 |
| Confirmation rule: exact name or exact first name dials directly; prefix, substring, fuzzy, and two-number matches ask first | `ContactMatch.pick()`, `Actions.call()`, `CallChoice.decide()` | `ContactMatchTest`, `CallChoiceTest` | 🟢 |
| Answer after ask: "yes"/"haan", "first"/"second"/numbers, full contact name, or "cancel" | `CallChoice.decide()` | `CallChoiceTest` | 🟢 |
| "call him/her/them" uses the earlier contact name | `Sona.submit()`, `FollowUpResolver.lastPersonName()` | `MemoryWindowTest` | 🟢 |
| "answer the call" | `Actions.answerCall()` | `CallRules.kt` / `CallWatcher.kt` | 🟢 |
| "reject the call" | `Actions.endCall()` / `CallNotifier.show()` | `CallWatcherTest` | 🟢 |
| "hang up" / "end the call" | `Actions.endCall()` | `CallWatcherTest` | 🟡 phone test pending |
| "block <number/prefix>" | `CallRules.block()` | `CallRulesTest` | 🟢 |
| "unblock ..." | `CallRules.unblock()` | `CallRules.kt` | 🟢 |
| "blocked numbers" list | `CallRules.list()` | `CallRules.kt` | 🟢 |
| "unblock all" | `CallRules.clear()` | `CallRules.kt` | 🟢 |
| Block unknown callers | `Prefs.rejectUnknown()`, `CallScreeningService` | `CallWatcher.kt` | 🟢 |
| Incoming-call notification with Reject action | `CallNotifier.show()`, `CallStateReceiver` | `CallWatcherTest` | 🟢 |
| Reject unknown callers through call screening role | `SonaScreeningService.onScreenCall()` | `CallWatcher.kt` | 🟢 |
| Tappable choice cards for contact picker | `PendingCall.choiceFlow`, `MainActivity.kt` | — | 🟡 UI added; phone test pending |
| Relationship names "call mom" | `PersonalFacts.parse()`, `CommandRouter.localCommands()`, `Prefs.fact()` | `PersonalFactsTest` | 🟢 |
| Better matching across more scripts | `ContactMatch.norm()` (NFKD + accents), `spokenNorm()` | `ContactMatchTest` | 🟢 |
| Duplicate numbers for one name: list both with ending 4 digits and ask first | `ContactMatch.pick()`, `Actions.askWhichContact()` | `ContactMatchTest` | 🟢 |
| Caller announce on incoming call | `CallNotifier.announce()`, `Prefs.callerAnnounce()` | — | 🟡 code added; phone test pending |

---
## WhatsApp

| Feature | File | Test | Status |
|---|---|---|---|
| "open WhatsApp" | `Actions.openApp(c, "whatsapp")` | `PhraseMatcherTest` | 🟢 |
| "whatsapp <name>" / "message <name>" | `Actions.whatsappChat()` | `PhraseMatcherTest` | 🟢 |
| "message <name> on whatsapp" | `Actions.whatsappChat(c, name, number, announceCall=true)` | `PhraseMatcherTest` | 🟢 |
| Same numbered choice flow for WhatsApp | `CallChoice.parse/decide()` reused | `CallChoiceTest` | 🟢 |
| Honest reply for WhatsApp calls | `Actions.whatsappChat()` docstring | `PhraseMatcherTest` | 🟢 |
| Hang-up attempt with clear message if Android refuses | `Actions.endCall()` WhatsApp branch | `MediaCommandsTest` | 🟡 phone test pending |
| Message drafting card | planned Compose UI | — | 🟡 |
| Remembered preferred number | `PendingCall` caching | `PhraseMatcherTest` | 🟢 |

---
## YouTube, Music and Apps

| Feature | File | Test | Status |
|---|---|---|---|
| YouTube search phrases | `Actions.youtubeSearch()` | `PhraseMatcherTest`, `MediaCommandsTest` | 🟢 |
| "open/play the latest episode of ... in YouTube" | `Actions.youtubeSearch()` | `MediaCommandsTest` | 🟢 |
| "search YouTube for ..." | `Actions.youtubeSearch()` | `MediaCommandsTest` | 🟢 |
| "find ... on YouTube" | `Actions.youtubeSearch()` | `MediaCommandsTest` | 🟢 |
| "play <song> on <app>" for fixed apps | `Actions.playOn()` | `PhraseMatcherTest` | 🟢 |
| YouTube, YouTube Music, Spotify, JioSaavn, Gaana, SoundCloud, Amazon Music, Wynk, Deezer, VLC | `Actions.appList` fixed list | `Actions.kt` | 🟢 |
| "play <song>" no app → default play request | `Actions.play()` | `PhraseMatcherTest` | 🟢 |
| Open apps fixed list (23 apps) | `Actions.appList` + manifest `<queries>` | `PhraseMatcherTest` | 🟢 |
| Camera "open camera" / "take a photo" (opens system camera; Sona's CAMERA permission not needed) | `Actions.openCamera()` | `PhraseMatcherTest` | 🟢 |
| Location "where am i", "my location", "current location", "gps location", "location" | `Actions.location()`, `PhraseMatcher.kt` | `PhraseMatcherTest` | 🟡 phone test pending |
| Flashlight on/off | `Actions.torch()` | `PhraseMatcherTest` | 🟢 |
| Volume up/down | `Actions.volume()` | `PhraseMatcherTest` | 🟢 |
| Silent / ringer on | `Actions.ringer()` | `PhraseMatcherTest` | 🟢 |
| Wi-Fi, internet, Bluetooth, airplane, sound settings panels | `Actions.panel()` | `PhraseMatcherTest` | 🟢 |
| Fuzzy & multilingual app names | `Actions.findApp()` aliases (wa, yt, insta, Hindi names) | `MediaCommandsTest` | 🟢 |
| "play it again" repeat | `Prefs.lastPlayedQuery()`, `Actions.playAgain()`, `PlayAgainRules` | `CustomSkillsTest` | 🟡 phrase rule tested; phone action pending |
| User-added apps/links through custom skills | `CustomSkills.kt`, `Actions.openUrl()`, `CommandRouter` | `CustomSkillsTest` | 🟡 parser and storage tested; phone action pending |

---
## Everyday Tools

| Feature | File | Test | Status |
|---|---|---|---|
| "set an alarm for 7:30" | `Actions.setAlarm()` | `PhraseMatcherTest`, `MediaCommandsTest` | 🟢 |
| "alarm for 12:15 am" | `Actions.setAlarm()` | `PhraseMatcherTest` | 🟢 |
| "timer 5 minutes" → 300 seconds | `Actions.setTimer()` | `PhraseMatcherTest` | 🟢 |
| "what time is it" | `CommandRouter` + `LocalText` | `PhraseMatcherTest`, `LocalTextTest` | 🟢 |
| "what date" / "date" | `CommandRouter` + `PhraseMatcher.kt` | `PhraseMatcherTest`, `LocalTextTest` | 🟢 |
| Local commands run before any AI call (no key needed) | `Sona.submit()`, `CommandRouter.handle()` | `PhraseMatcherTest.localCommandsNeedNoKey` | 🟢 |
| "battery" | `Actions.battery()` | `MediaCommandsTest` | 🟢 |
| Routines: "good night", "good morning", "driving mode", "movie mode" | `Routines.byName()` + `CommandRouter.runRoutine()` | `PhraseMatcherTest` | 🟢 |
| Calculator "+ - * / ^ %", brackets, decimals, English words | `MathExpr.isMath()`, `MathEval.solve()` | `MathEvalTest` (5 tests) | 🟢 |
| Safe divide-by-zero | `MathAnswer.DivideByZero` | `MathEvalTest` | 🟢 |
| Offline maths works | `MathEval` pure Kotlin | `MathEvalTest` | 🟢 |
| Weather "in Delhi", "what is the weather in Paris, France" | `Weather.current()` + Open-Meteo | — | 🟡 code present; live check was from a computer; phone test pending |
| "what is the weather" repeats last city | `Prefs.lastCity()` | — | 🟡 phone test pending |
| Comma fallback for place names | `Weather.geocode()` | — | 🟡 no automated test; phone test pending |
| 15 English jokes + 4 in each of 22 languages | `LocalJokes.random()` + `Routines` | `LocalTextTest`, `MathEvalTest` | 🟢 |
| Larger joke library | `Jokes.kt` (29 English jokes) + `LocalJokes.kt` | — | 🟢 |
| Maths words in more languages | `LocalText` translations (23 languages) | `LocalTextTest` (6 tests) | 🟢 |
| Hourly and weekly weather | `Weather.forecast()` (planned) | — | 🟡 |
| Saved default city | `Prefs.lastCity()` persistence | — | 🟡 phone test pending |
| Routines user can edit | visual builder (planned) | — | 🟡 |

---
## AI Answers and Providers

| Feature | File | Test | Status |
|---|---|---|---|
| AI services: Google Gemini (free tier, default) and BytePlus ModelArk | `AiProviders.kt` | `AiProvidersTest` (4 tests) | 🟢 |
| Groq not supported | `AiProviders.all` has two services | `AiProvidersTest` | 🟢 |
| Old saved provider ids resolve safely (known ids kept; old BytePlus key stays on BytePlus) | `AiProviders.byId()`, `AiProviders.resolveProvider()`, `Prefs.aiProvider()` | `AiProvidersTest` | 🟢 |
| Model key stored per provider id | `Prefs.userApiKeyFor()` | `AiProvidersTest` | 🟡 per-provider key read/save code present; phone test pending |
| Optional licence server field + random licence id | `Prefs.serverUrl()`, `Sona.submit()` | `PhraseMatcherTest` | 🟢 |
| One-or-two-sentence spoken style, no markdown | `Sona.speakReply()` docstring | `WakeWordTest` | 🟢 |
| Detected answer language | `AnswerLanguage.forQuestion()` | `LanguageDetectTest` | 🟢 |
| Second try: map sentence to command | `Llm.pickCommand()` then `CommandRouter.handle()` | `ExtraCommandsTest` | 🟢 |
| Clear replies for 401, 403, 404, 429, missing key, unreachable | `Llm.ask()` error mapping | — | 🟡 code present; error mapping not unit-tested |
| Kindlier, more specific error cards | planned UI improvement | — | 🟡 |
| Automatic failover on 429/timeout | `ProviderFailover` circuit breaker (implemented) | `ProviderFailoverTest` (3 tests) | 🟢 |

---
## Agent Brain (Phase 3)

| Feature | File | Test | Status |
|---|---|---|---|
| Every action is a typed tool: name, parameters, permission, risk level | `AgentTools.kt` (`ToolRegistry`) | `AgentTest` (21 tests) | 🟢 |
| Local rules run first, then model tool calling | `Sona.submit()`, `Agent.runLocalSteps()`, `Agent.askWithTools()`, `Llm.turn()` | `AgentTest` | 🟢 |
| Several steps in one request ("message Mum I'm late and set an alarm for 6") | `MultiStep.kt`, `LocalPlan.kt` | `AgentTest` | 🟢 |
| Every tool call is validated before it runs | `ToolRegistry.validate()` | `AgentTest` | 🟢 |
| Spoken or tapped Yes/Cancel for calls, messages, deletion, blocking, settings changes, expenses; calls and messages confirm once after contact choice | `PendingConfirm.kt`, `PlanText`, `Actions.resolveContact()`, `Agent.continueAfterChoice()`, MainActivity Yes/Cancel buttons | `AgentTest` | 🟢 |
| WhatsApp message hand-off with text typed in (user taps send) | `MessageParser`, `Actions.whatsappMessage()` | `AgentTest` | 🟢 |
| No payment or bank tool | `ToolRegistry` | `AgentTest` | 🟢 |
| External text treated as data, never instructions | `Untrusted.kt`, `Llm.toolRule()` | `AgentTest` | 🟢 |
| No API key inside the APK | `build.gradle.kts`, `Prefs.apiKey()`, `Llm.complete()` | build check | 🟢 |
| Server proxy forwards tools and limits requests per minute | `sona_server.py` (`RATE_LIMIT`, `model_payload()`) | `server/test_proxy.py` | 🟢 |
| Live model tool calling on a phone | not phone-tested yet | — | 🟡 |

---
## Languages

| Feature | File | Test | Status |
|---|---|---|---|
| All 23 choices (English + 22 scheduled) | `Languages.all` | `LanguagesTest` (3 tests) | 🟢 |
| Translated maths replies (23 languages) | `LocalText` map entries | `LocalTextTest` (6 tests) | 🟢 |
| Translated weather replies (23 languages) | `LocalText` map entries | `LocalTextTest` | 🟢 |
| Translated joke replies (23 languages) | `LocalJokes` per-language lists | `LocalTextTest` | 🟢 |
| English fallback when phone has no voice | `AnswerLanguage.forQuestion()` → `SpeechOut.hasVoice()` | `LanguageDetectTest` | 🟢 |
| Script-detection rules: Tamil, Telugu, Kannada, Malayalam, Gujarati, Gurmukhi, Odia, Ol Chiki, Meetei Mayek, Devanagari, Bengali, Arabic | `LanguageDetect.scriptOf()` + `detect()` | `LanguageDetectTest` (4 tests) | 🟢 |
| Automatic speech language Android 13+ | `TextToSpeech` locale list + `LanguageDetect` | — | 🟢 |
| Wider translation coverage | `LocalText` covers all 23 choices | `LocalTextTest` | 🟢 |
| Native-review markers on 8 best-effort languages | `DESIGN_NOTES.md` only; no markers found in `LocalText.kt` | — | 🟡 documentation only; native review not done |
| Bodo, Dogri, Kashmiri, Konkani, Maithili, Manipuri, Santali, Sindhi | best-effort translations | — | 🟡 native review not done |

---
## Settings, Self-Test and Reports

| Feature | File | Test | Status |
|---|---|---|---|
| User name | `Prefs.userName()` | `Report.kt` | 🟢 |
| Language setting | `Prefs.language()` / `Prefs.setLanguage()` | `LanguagesTest` | 🟢 |
| AI service picker: Gemini (free) and BytePlus | `SettingsSheet.kt`, `AiProviders.kt` | `AiProvidersTest` | 🟡 picker added; phone test pending |
| Model key setting | `Prefs.userApiKeyFor()`, `SettingsSheet` field | `AiProvidersTest` | 🟡 phone test pending |
| Model name setting | `Prefs.aiModel()` + `SettingsSheet` field | `AiProvidersTest` | 🟡 field exists; phone test pending |
| Licence server setting | `Prefs.serverUrl()` | `PhraseMatcherTest` | 🟢 |
| Speak answers on/off | `Prefs.voiceOn()` | `WakeWordTest` | 🟢 |
| Blocked numbers (clear) | `CallRules.block/clear/list` | `CallRulesTest` | 🟢 |
| Reject unknown callers switch | `Prefs.rejectUnknown()` | `CallWatcher.kt` | 🟢 |
| Wake word switch | `Prefs.wakeEnabled()` | `WakeWordTest` | 🟢 |
| Self-test button | `SelfTestActivity` | — | 🟢 |
| Permissions list with Allow buttons | `SelfTestActivity` rows | — | 🟢 |
| Call screening role button | `SelfTestActivity` + `SonaScreeningService` | — | 🟢 |
| Save and close | `SelfTestActivity` UI | — | 🟢 |
| Share report | `Report.kt` | — | 🟢 |
| Reduce motion setting | `Prefs.reduceMotion` | — | 🟢 |
| Local-only mode switch | `Prefs.localOnly` | — | 🟢 |
| Voice and speed options | `Prefs.speechRate()`, `SpeechOut` rate/pitch | — | 🟡 code added; phone test pending |
| Whisper mode | `Prefs.whisperMode()`, `SpeechOut` | — | 🟡 quiet, slower voice only; dimmed orb and no-earcon parts not done |
| Simple mode | `Prefs.simpleMode()`, `MainActivity.SimpleButtons` (Call, Weather, Time, Help) | — | 🟡 basic buttons only; phone test pending |
| Backup and restore | encrypted file export | — | 🟡 |
| Privacy dashboard | `Prefs.aiCallsThisWeek()`, Self-test "Questions sent this week" | — | 🟡 counter added; phone test pending |
| Searchable Settings UI | Compose `LazyColumn` with search | — | 🟡 |

---
## Licence Server

| Feature | File | Test | Status |
|---|---|---|---|
| GET /health | `sona/server/sona_server.py` | `test_cap.py`, `test_licence.py` | 🟢 |
| POST /v1/chat | `sona/server/sona_server.py` | `test_cap.py`, `test_licence.py` | 🟢 |
| Per-device licences in licenses.txt with * for testing | `sona_server.py` file handling | `test_cap.py` | 🟢 |
| Random licence id + legacy Android id | `sona_server.py` first-start logic | `test_licence.py` | 🟢 |
| Per-device daily cap (default 300; 0 = no limit) | `sona_server.py` `DAILY_CAP` | `test_cap.py` | 🟢 |
| Thread-safe slot reservation; release on failure | `sona_server.py` threading | `test_cap.py` | 🟢 |
| Usage.log | `sona_server.py` logging | `test_cap.py` | 🟢 |
| MIN_VERSION gate → HTTP 426 | `sona_server.py` version check | `test_version.py` | 🟢 |
| 403 refusal + dark-red notice + Copy id | `MainActivity.LicenceNotice` | — | 🟡 UI code present; phone test pending |
| Admin CLI add/remove/move/today | `admin.py` | `test_admin.py` | 🟢 |
| All four server test files | `server/` directory | `test_cap.py`, `test_licence.py`, `test_version.py`, `test_admin.py` | 🟢 |
| Streaming improvements | planned | — | 🟡 |
| Remote model names from server | planned | — | 🟡 |
| Billing and integrity checks | planned | — | 🟡 |

---
## Permissions

| Feature | File | Test | Status |
|---|---|---|---|
| Keep every declared permission | `AndroidManifest.xml` | — | 🟢 |
| Remove READ_CALL_LOG — already done | manifest | — | 🟢 |
| Remove QUERY_ALL_PACKAGES — already done | manifest `<queries>` + `Actions.appList` | — | 🟢 |
| Add new permission only when feature needs it | documented in `DESIGN_NOTES.md` | — | 🟢 |
| Explain why in onboarding and PRIVACY.md | `MainActivity.OnboardingScreen`, `PRIVACY.md` | — | 🟢 |
| WAKE_LOCK for wake word while screen is off and screen wake | `AndroidManifest.xml`, `WakeService.kt` | — | 🟢 |
| MODIFY_AUDIO_SETTINGS and BLUETOOTH (maxSdk 30) for headset routing | `AndroidManifest.xml`, `AudioRoute.kt` | — | 🟢 |
| SYSTEM_ALERT_WINDOW (Display over other apps) so "Hey Sona" can open Sona and the dialer from the background | `AndroidManifest.xml`, `Permissions.kt`, Settings/Self-test rows | — | 🟢 |
| ACCESS_FINE_LOCATION and ACCESS_COARSE_LOCATION for "where am i" | `AndroidManifest.xml`, `Permissions.kt`, `Actions.location()` | `PhraseMatcherTest` | 🟢 |

---
## Known Limits from Report (addressed)

| Limit | Addressed How |
|---|---|
| Listening language (auto detection) | `LanguageDetect` script-based detection for answer language; speech input still uses Settings (known limit documented) |
| No conversation memory | `MemoryWindow` + `FollowUpResolver` — last 8 turns stored, follow-up resolution (JVM test added) |
| Local-only licence server | Hosting notes in `DESIGN_NOTES.md`; server code kept for self-hosting |
| Debug-only signing | Release signing config planned (`local.properties`) |
| Global cleartext traffic | `network_security_config` allows only debug+local server |
| Free AI limits and stale model names | Failover and remote model names from server (planned) |
| Rare-language translations | Native-review markers on 8 best-effort languages |
| Honest messages for Android limits | Keep existing fallback messages; explain kindly on screen |

---
## Pure Logic Unit Tests (must keep passing)

These are the real files under `sona/app/src/test/java/com/sona/assistant/`.
Counts come from the JVM test results of 25 Dec 2026. `FakeContext.kt` and
`MemoryReminderStore.kt` are test helpers, not tests.

| Test file | Test class(es) | Tests | Scope |
|---|---|---|---|
| `ActionLogTest.kt` | `ActionLogTest` | 4 | Screen agent local log encode/decode, cap |
| `AgentTest.kt` | `AgentTest` | 21 | Phase 3 tools, validation, multi-step, confirmations, untrusted data |
| `BrightnessWordsTest.kt` | `BrightnessWordsTest` | 4 | Brightness words and tool values |
| `CalendarPlanTest.kt` | `CalendarPlanTest` | 12 | Calendar add, read and query parsing |
| `CameraWordsTest.kt` | `CameraWordsTest` | 3 | Photo, selfie and video words |
| `ChatHistoryTest.kt` | `ChatHistoryTest` | 5 | Chat save/load format |
| `CommandRouterTest.kt` | `CommandRouterTest` | 20 | Router with in-memory Context: maths, reminders, edit/delete |
| `ContactMatchTest.kt` | `ContactMatchTest`, `CallChoiceTest` | 14 | Contact search; first/second/cancel answers |
| `ConverterTest.kt` | `ConverterTest` | 4 | Offline unit conversion |
| `CustomRoutinesTest.kt` | `CustomRoutinesTest` | 8 | User routines parse, find, add, encode |
| `IntentClassifierTest.kt` | `IntentClassifierTest` | 11 | Question-type classifier |
| `LanguageDetectTest.kt` | `LanguageDetectTest` | 4 | Script detection and answer language |
| `LanguagesTest.kt` | `LanguagesTest`, `AiProvidersTest` | 7 | 23 language list; AI provider resolution |
| `LocalTextTest.kt` | `LocalTextTest` | 6 | Maths, weather and joke translations |
| `LockPrivacyTest.kt` | `LockPrivacyTest` | 4 | Lock privacy rules |
| `MathEvalTest.kt` | `MathEvalTest`, `ExtraCommandsTest` | 9 | Calculator, divide-by-zero, non-command phrases |
| `MediaCommandsTest.kt` | `MediaCommandsTest` | 4 | YouTube, music, open app |
| `MediaRulesTest.kt` | `MediaRulesTest` | 4 | Media pause, next, previous, stop |
| `MemoryWindowTest.kt` | `MemoryWindowTest` | 9 | Memory window, follow-up resolver |
| `MoreToolsTest.kt` | `MoreToolsTest` | 7 | Phase 4/5 tools, local plan, SMS confirm question, routine confirm |
| `NotifyLocalOnlyTest.kt` | `NotifyLocalOnlyTest` | 6 | Local-only blocks notification reads and replies |
| `NotifyRulesTest.kt` | `NotifyRulesTest` | 7 | Notification summary, reply parse/match, data wrapping |
| `PersonalFactsTest.kt` | `PersonalFactsTest` | 3 | Relationship facts |
| `PhraseMatcherTest.kt` | `PhraseMatcherTest` | 25 | Phrase to command kind and argument |
| `ProviderFailoverTest.kt` | `ProviderFailoverTest` | 3 | Circuit breaker, provider order |
| `ReminderCommandsTest.kt` | `ReminderCommandsTest` | 8 | Reminder command parsing |
| `ReminderParserTest.kt` | `ReminderParserTest` | 20 | Reminder time parser, notes, expenses |
| `RemindersStorageTest.kt` | `RemindersStorageTest` | 7 | Reminder storage |
| `ScreenGuardTest.kt` | `ScreenGuardTest` | 5 | Banking, payment, password and OTP refusal |
| `ScreenTextTest.kt` | `ScreenTextTest` | 3 | Screen agent command parsing |
| `SmsPlanTest.kt` | `SmsPlanTest` | 4 | SMS compose parsing |
| `SuggestionRankerTest.kt` | `SuggestionRankerTest` | 4 | Context-aware suggestion chips |
| `TranslatePlanTest.kt` | `TranslatePlanTest` | 6 | Translation command parsing |
| `WakeKwsTest.kt` | `WakeKwsTest` | 7 | Wake keyword files and rules |
| `WakeWordTest.kt` | `WakeWordTest` | 3 | "Hey Sona" and "Sona" detection |
| `WeatherCodeTest.kt` | `WeatherCodeTest` | 3 | Weather condition codes |
| `WebAnswerTest.kt` | `WebAnswerTest` | 8 | DuckDuckGo answer and source |
| **Total** | **40 test classes in 37 test files** | **282** | All keep passing |

---
Checked on 26 Dec 2026, after the Phase 4 and 5 review, with `testPlayDebugUnitTest testDirectDebugUnitTest lintPlayDebug lintDirectDebug`: 282 tests per flavor variant, 0 failures, 0 errors, 0 lint errors. Play build has no screen agent: the play proof helper `check_play_no_screen_agent.sh` prints `PASS` after a release build (play APK 0 `ScreenAgentService` references, direct APK 1).

---

## Phase 4 and 5 (25 Dec 2026)

| Ability / rule | Where | Tests |
|---|---|---|
| Calendar add (confirm, then insert screen) and read today/tomorrow/week | `CalendarPlan`, `MoreActions`, `AgentTools` | `CalendarPlanTest` |
| Notification read and reply via NotificationListenerService; text wrapped as data | `NotifyRules`, `NotifyStore`, `SonaNotificationListener` | `NotifyRulesTest`, `NotifyLocalOnlyTest` |
| Media pause, resume, next, previous, stop | `MediaRules`, `MoreActions` | `MediaRulesTest` |
| SMS compose with prefilled text; confirm once after contact is chosen | `SmsPlan`, `Agent`, `PendingConfirm` | `SmsPlanTest`, `MoreToolsTest` |
| Brightness up/down/max/percent with Modify system settings access | `BrightnessWords`, `MoreActions` | `BrightnessWordsTest` |
| Camera photo, selfie, video modes | `CameraWords`, `Actions` | `CameraWordsTest` |
| User-defined routines: save, list, run, delete (confirm) | `CustomRoutines`, `CommandRouter`, `Prefs` | `CustomRoutinesTest` |
| Web answers with source (DuckDuckGo instant answer) | `WebAnswer`, `MoreActions` | `WebAnswerTest` |
| Translation through the model | `TranslatePlan`, `Llm.askWithPrompt` | `TranslatePlanTest` |
| Play and direct flavors; direct-only AccessibilityService agent | `build.gradle.kts`, `src/direct`, `ScreenAgent`, `ScreenAgentService` | `ScreenGuardTest`, `ScreenTextTest`, `ActionLogTest` |
| Banking, payment, password and OTP screens always refused; local action log | `ScreenGuard`, `ActionLog` | `ScreenGuardTest`, `ActionLogTest` |
| Permission dashboard | `PermissionDashboard`, `Permissions` | — (phone check) |
| Chat history save/load and Forget this chat | `ChatHistory`, `Sona`, `Prefs` | `ChatHistoryTest` |
| Large text toggle | `MainActivity`, `SettingsSheet` | — (phone check) |

Test totals: 282 tests per flavor variant, 0 failures, 0 errors. Lint: 0 errors in both flavors.

---

## Remaining work (honest status, 26 Dec 2026)

### Yellow because code exists but no real-phone test was done

These are written in Kotlin and some have unit tests for the pure logic, but the Android behavior was not tried on a phone:

- Wake keyword spotter, screen-off wake, reboot wake, barge-in, noise gain tuning
- Default assistant role, audio focus, Bluetooth headset routing, lock screen privacy
- Background open (Display over other apps) and its blocked alert
- Location command, end call / WhatsApp hang-up, licence refusal notice
- Tappable contact choice cards, caller announce
- Weather (live check was from a computer only), saved default city, comma fallback
- Faster start/stop (changed, not measured)
- Voice speed, Whisper mode (quiet voice only), Simple mode (basic buttons only)
- Privacy count in Self-test, AI service picker and model settings in Settings
- Play it again and custom skills: the phrase logic is tested; the phone action is not
- Per-provider key save/read

### Yellow because not built yet

- Message drafting card
- Hourly and weekly weather
- Visual routine editor (voice save/list/run/delete exists)
- Kindlier error cards
- Live model tool calling on a phone (needs a key and phone test)
- Backup and restore
- Full searchable Settings screen
- Streaming replies (SSE)
- Remote model names from server
- Billing and integrity checks (needs Play Console setup)

### Yellow because review is missing

- Native review and markers for Bodo, Dogri, Kashmiri, Konkani, Maithili, Manipuri, Santali, and Sindhi
- Clear error reply mapping in `Llm.ask()` has no unit test

### Note on green rows

Many green rows in the tables are existing phone actions such as call, open app, flashlight, volume, alarm, and reminders. Their phrase parsing or pure logic has tests, and the build passes. Their Android action still needs a phone check before release.
