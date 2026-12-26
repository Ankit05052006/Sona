# Sona Design Notes

These are the choices I made while building Sona. They are written down here so the project stays consistent.

## Architecture assumptions

1. **Pure Kotlin logic, no DI framework.** All command matching lives in `PhraseMatcher`. Math lives in `MathEval`. Contact matching lives in `ContactMatch`. Language detection lives in `LanguageDetect`. Local text lives in `LocalText`. These are plain Kotlin objects with JVM unit tests. There is no Dagger or Hilt injection. Tests run on the computer, not on a phone.

2. **Sona is a singleton state machine.** The `Sona` object holds `StateFlow<SonaState>`, with the states IDLE, LISTENING, THINKING, and SPEAKING. `CommandRouter` handles one command at a time. `SpeechIn` and `SpeechOut` manage TTS and speech recognition. `WakeService` and `SonaService` are foreground services with the `FOREGROUND_SERVICE_MICROPHONE` type.

3. **Prefs uses SharedPreferences.** All settings live in a `Prefs` object using `Context.MODE_PRIVATE`. This includes language, AI key, voice on/off, blocked numbers, and the rest. If a new pref is added later, the old key is read first and a safe default is used.

4. **Manifest `<queries>` replaces `QUERY_ALL_PACKAGES`.** The fixed app list in `AndroidManifest.xml` under `<queries>`, together with `Actions.appList`, covers every “open <app>” intent. The app does not query installed apps at runtime.

5. **The licence server is Python on the computer, not hosted.** The server code lives in `sona/server/`. Per-device licence ids are kept in `licenses.txt`, with a daily cap. For the Play Store, the server would need to be hosted with HTTPS.

6. **No analytics, ads, or trackers.** All new data stays on the phone unless the user configures an AI provider or a licence server. `usesCleartextTraffic` is debug-only. Production uses HTTPS.

7. **23 languages, script-based detection.** `LanguageDetect.detect()` maps scripts to languages. `AnswerLanguage.forQuestion()` returns the detected language, or English as a fallback. Speech input still uses the Settings language.

8. **Material 3, dark first.** Color tokens: ink `#07060F`, surface `#12101F`, violet `#7C5CFF`, cyan `#2DE2E6`, magenta `#FF4DA6`, amber `#FFB86B`. Glass is 8% fill with a 1dp border at 14%. Sora, Inter, and Mono fonts are bundled in `res/font`.

9. **Motion communicates state.** The orb breathes while idle, follows loudness while listening, swirls while thinking, and pulses on word boundaries while speaking. An error shakes once and fades. The `Reduce motion` setting swaps the animation for a static color.

10. **Haptics respect system settings.** There is a soft tick on wake, a double tick when done, and a low pulse on error. No sound is played when the phone is silent.

## Risk list

| Risk | Mitigation |
|---|---|
| `Reduce motion` breaks the orb animation | Fall back to static color instantly. Test on an emulator with `animation-scale=0`. |
| A new permission causes Play rejection | Only add a permission when the feature truly needs it. Explain it in onboarding and in `PRIVACY.md`. |
| Script detection misses mixed-script text | Null falls back to English. Never guess the wrong language. |
| An AI provider key expires mid-use | A circuit breaker skips the failing provider for a few minutes and shows which one answered. |
| The orb is slow on a low-end phone | Cap it at 55 fps. Use a simpler canvas fallback on older API levels. |
| `usesCleartextTraffic` fails Play review | Move to `network_security_config`. Allow cleartext only for the local licence server in debug. |
| Voice detection fails for some Indian scripts | Native-review markers are placed on 8 best-effort languages. Fall back to English. |
| Conversation memory bloats the database | Room stores only the last 8 turns. “Forget this chat” clears it. |

## New permissions

New permissions are added only when a feature needs them.

- CAMERA is already declared for the torch. No new permissions have been added yet.
- Any future permission, for example a `CALL_SCREENING` role, must have a clear onboarding reason and be optional.

## Build and lint

- `testDebugUnitTest assembleDebug lintDebug` must pass with 0 errors.
- Lint warnings are acceptable if they do not become errors.
- Release build: R8 shrinking is on, the keystore comes from `local.properties`, and the APK should stay under 15 MB.

## Files I will not touch

These parts keep their existing behavior:

- `PhraseMatcherTest` — all 23 existing phrases must keep matching.
- `LanguageDetectTest` — 4 detector tests must keep passing.
- `MathEvalTest` — 5 maths tests must keep passing.
- `ContactMatchTest` — 7 contact tests must keep passing.
- All `AiProvidersTest` — 4 tests must keep passing.
- `WakeWordTest` — 3 wake word tests must keep passing.
- `WeatherCodeTest` — 3 weather code tests must keep passing.
- `CallChoiceTest` — 3 call choice tests must keep passing.
- `ExtraCommandsTest` — 4 extra command tests must keep passing.
- `LocalTextTest` — 6 local text tests must keep passing.
- `MediaCommandsTest` — 4 media command tests must keep passing.
- `Manifest` — keep every declared permission. Remove nothing that works.
- `Prefs` — keep every existing key. Migration only, no deletion.
- `SonaService` / `WakeService` — keep the foreground service structure.
- `CommandRouter` — keep every `CommandKind` handler. Add new ones as fallthroughs.

## 2026-12-15 update

These are the build decisions from this continuation:

- **Memory.** The conversation’s last 8 turns are kept in a plain SharedPreferences store, not Room. The reason is that Android/Kotlin Room code generation failed repeatedly in this build environment. SharedPreferences is enough for 8 short turns, and it is easy to replace later without changing `MemoryWindow`. The timeline itself is still bounded at 60 lines in `Sona`, and “Forget this chat” clears both memory and the on-screen lines.
- **Key storage.** API keys now go through `SecurePrefs`, a two-part Android Keystore + AES-GCM encrypted store. Existing plaintext keys are migrated on first read, and the plaintext copy is removed. No API key is built into the APK now. The old `SONA_ARK_KEY` / `BuildConfig.ARK_KEY` option was removed in Phase 3. Use the licence server for a shared key instead. No key is sent anywhere except its provider or the user’s licence server.
- **Failover.** `ProviderFailover` is a small in-process circuit breaker. On a failover-shaped error, such as 429, 5xx, timeout, or network failure, the current provider is marked down for 3 minutes. Then Sona tries the next configured provider that has a key. The answer is still usable. No blank error is shown.
- **Local-only mode.** `Prefs.localOnly` blocks the licence-server and BYOK paths in `Llm.ask`. Device commands, maths, converter, jokes, reminders, notes, expenses, and facts keep working.
- **Speech language.** On Android 13+, speech recognition now allows a preferred-language list, `en-US` first and then the Settings language. On older Android, it falls back to only the Settings language. Reply language still comes from `AnswerLanguage.forQuestion`.
- **Reminder alarm.** Sona uses `AlarmClock.ACTION_SET_ALARM`, so Play does not require `USE_EXACT_ALARM` for a basic alarm. The reminder time is opened in the clock app, and Sona reports the result honestly.
- **Android Auto.** No Car App Library media or voice app was added. Car use stays a high-contrast in-app car surface, because voice-assistant categorization differs by region and was not verified in this build.
- **Release.** Release signing reads from the `local.properties` keys `SONA_STORE_FILE`, `SONA_STORE_PASSWORD`, `SONA_KEY_ALIAS`, and `SONA_KEY_PASSWORD` when they are present. R8 and resource shrinking are on for release. Keep-rules in `proguard-rules.pro` currently keep all `com.sona.assistant.**` classes. The release APK size and behavior are not measured in this build.

## What I will add

These are the planned additions, one at a time, and backward-compatible:

1. **Design system.** `Theme.kt` color tokens, radii, motion durations, and font loading.
2. **Orb.** A Compose component, `SonaOrb`, with state-based color and animation. It uses an AGSL shader on API 13+ and a Canvas fallback on API 8-12.
3. **Home screen.** A drifting gradient, live transcript, glass input bar, suggestion chips, and a conversation timeline.
4. **Result cards.** `SonaReply` as a sealed model with spoken text and typed payload. Card types include weather, maths, contact choice, music and app launch, alarm and timer, joke with replay, error, and licence notice.
5. **Onboarding.** 3 screens with the orb, plain-language permission reasons, and a live “say hello” demo. This replaces the microphone notice.
6. **Settings redesign.** Searchable glass sections for Voice, Language, AI, Calls and privacy, Routines and skills, Appearance, and Advanced. New options: Reduce motion, Local-only mode, voice and speed options, Whisper mode, Simple mode, backup and restore, and a privacy dashboard.
7. **Self-test.** A glass checklist with green, amber, and coral dots, plus a “Run all” button. New checks: battery optimisation, wake-service health, TTS voice per language, call screening role, and error counts over the last 24 hours.
8. **Memory.** Last 8 turns kept with Room persistence, sent with AI requests, and cleared by “Forget this chat”.
9. **Streaming AI replies.** SSE on OpenAI-compatible endpoints, with text shown as it arrives and the first complete sentence spoken.
10. **Free answer router.** A 6-layer pipeline: device commands, local answers, free live sources, free cloud model, on-device model, and a graceful finish.
11. **Suggestion chips.** Context-aware chips. Mornings suggest weather and alarm. Evenings suggest Good night. Driving suggests navigate and call. They learn from local usage only.
12. **Personal facts.** “Remember that my mother is Rina” saves the fact encrypted in the Android Keystore. Later, “call my mother” works.
13. **Routines builder.** A visual editor to chain actions such as volume, flashlight, open app, speak text, and webhook. Four existing routines become editable templates.
14. **Custom skills.** A user-defined phrase can open a URL, app, or deep link. The skill files are small JSON files that can be exported and shared.
15. **Converter.** Offline unit conversion. Currency uses cached rates that refresh when online.
16. **Translate mode.** “Translate to Tamil: where is the station” returns text, speech, and Copy. There is also a two-language conversation mode.
17. **Message drafting.** “Write a polite message to my landlord about late rent” returns an editable card with Copy and Share to WhatsApp.
18. **Dictation mode.** Speak freely, and Sona fixes punctuation and grammar in the spoken language. Then the text goes to a share sheet for any app.
19. **Ask about a photo.** Camera or picker, then a vision model after a user tap, with a clear preview of what is being sent.
20. **Study buddy / tutor.** Voice quizzes, flashcards, simple spoken explanations, and practice conversation with gentle corrections.
21. **Cooking mode.** Hands-free steps: “next”, “repeat”, “start timer for this step”, with the screen kept awake.
22. **Health and habit reminders.** Medicine and water reminders with “Did you take it?” and a weekly card. No medical advice.
23. **Lists and money.** A checkable shopping list and a voice expense log, such as “spent 250 on lunch”, stored locally with a weekly bar chart.
24. **Focus and sleep.** A Pomodoro timer with an orb progress ring and an optional Do Not Disturb. A bedside clock with a sleep timer and on-device white noise.
25. **Festival helper.** A local list of major Indian festivals and regional calendar dates. Works offline.
26. **Caller announce.** When a call rings, Sona speaks the contact name and “Answer or reject?”, then waits for a voice reply.
27. **SOS phrase.** “Sona emergency” starts a 5-second countdown, then dials the chosen emergency contact with a prefilled location message that the user sends.
28. **Simple mode.** Large buttons for Call, Weather, Time, and Help only, plus family photos as one-tap call tiles.
29. **Biometric gate.** A fingerprint or face check before unblocking all numbers, revealing keys, or deleting history.
30. **Jetpack Glance widget.** A small orb and mic button on the home screen.
31. **Quick Settings tile.** Start Sona in one tap.
32. **App shortcuts.** Talk, Timer, Weather, and Good night on the icon long-press.
33. **VoiceInteractionService.** The user can choose Sona as the default assistant with a clear opt-in.
34. **Headset-button trigger** and a share-sheet entry for summarize, translate, and explain shared text.
35. **Public broadcast intents.** Tasker and Automate can trigger Sona and receive replies.
36. **Smart-home webhooks.** “Turn on the fan” sends a user-configured webhook, such as Home Assistant, IFTTT, or a local server.
37. **Wear OS companion.** Tap the wrist, speak, and read the result card on the watch.
38. **Car App Library check.** Note which categories allow voice assistants, and keep the findings in `DESIGN_NOTES.md`.

## Play Store safety checklist

- [ ] No `QUERY_ALL_PACKAGES`. The app uses a fixed list only.
- [ ] No `READ_CALL_LOG`.
- [ ] No accessibility service screen reading.
- [ ] No notification-listener data collection.
- [ ] Always-open microphone notice on first start.
- [ ] Foreground service permanent notification while listening.
- [ ] Wake word disclosure text if a wake word is added.
- [ ] Play Billing for the Pro plan, if needed.
- [ ] Play Integrity to prevent licence id copy.
- [ ] HTTPS licence server for release.
- [ ] Data safety form: voice text and a random licence id, not shared.
- [ ] Privacy policy at a public web address.
