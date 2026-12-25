# Sona Design Notes

## Architecture Assumptions

1. **Pure Kotlin logic, no DI framework** — All command matching (PhraseMatcher), math (MathEval), contact matching (ContactMatch), language detection (LanguageDetect), and local text (LocalText) are pure Kotlin objects with JVM unit tests. No Dagger/Hilt injection. Tests run on the computer with no phone.

2. **Sona singleton state machine** — `Sona` object holds `StateFlow<SonaState>` (IDLE, LISTENING, THINKING, SPEAKING). `CommandRouter` handles one command at a time. `SpeechIn`/`SpeechOut` manage TTS and speech recognition. `WakeService`/`SonaService` are foreground services with `FOREGROUND_SERVICE_MICROPHONE` type.

3. **Prefs = SharedPreferences** — All settings (language, AI key, voice on/off, blocked numbers, etc.) live in `Prefs` object using `Context.MODE_PRIVATE`. Migration path: when a new pref is added, read the old key and default to safe value.

4. **Manifest `<queries>` replaces `QUERY_ALL_PACKAGES`** — The fixed app list in `AndroidManifest.xml` under `<queries>` + `Actions.appList` covers all "open <app>" intents. No runtime query of installed apps.

5. **Licence server is computer-side Python, not hosted** — The server code lives in `sona/server/`. Per-device licence ids in `licenses.txt` with daily cap. For Play Store, the server must be hosted with HTTPS.

6. **No analytics, ads, or trackers** — All new data stays on the phone unless the user configures an AI provider or licence server. `usesCleartextTraffic` is debug-only; production uses HTTPS.

7. **23 languages, script-based detection** — `LanguageDetect.detect()` maps scripts to languages. `AnswerLanguage.forQuestion()` returns the detected language or English fallback. Speech input still uses the Settings language.

8. **Material 3, dark first** — Color tokens: ink #07060F, surface #12101F, violet #7C5CFF, cyan #2DE2E6, magenta #FF4DA6, amber #FFB86B. Glass at 8% fill, 1dp border at 14%. Sora/Inter/Mono fonts bundled in `res/font`.

9. **Motion communicates state** — Orb breathes (idle), follows loudness (listening), swirls (thinking), pulses on word boundaries (speaking). Error shakes once and fades. `Reduce motion` setting swaps animation for static colour.

10. **Haptics respect system settings** — Soft tick on wake, double tick when done, low pulse on error. No sound when phone is silent.

## Risk List

| Risk | Mitigation |
|---|---|
| `Reduce motion` break orb animation | Fall back to static colour instantly; test on emulator with `animation-scale=0` |
| New permission causes Play rejection | Only add when feature truly needs it; explain in onboarding and PRIVACY.md |
| Script detection misses mixed-script text | Null → English fallback; never guess wrong language |
| AI provider key expires mid-use | Circuit breaker skips failing provider for a few minutes; show which one answered |
| Orbb slow on low-end phone | Cap at 55 fps; use simpler canvas fallback on older API levels |
| `usesCleartextTraffic` flag fails Play review | Move to network_security_config; allow cleartext only for local licence server in debug |
| Voice detection fails for some Indian scripts | Native-review markers on 8 best-effort languages; fallback to English |
| Conversation memory bloats DB | Room stores only last 8 turns; "Forget this chat" clears it |

## New Permissions (only when needed)

- CAMERA already declared for torch; no new permissions added yet.
- Any future permission (e.g. CALL_SCREENING role) must have a clear onboarding reason and be optional.

## Build & Lint

- `testDebugUnitTest assembleDebug lintDebug` must pass with 0 errors.
- Lint warnings are acceptable if they do not become errors.
- Release build: R8 shrinking, keystore from `local.properties`, APK < 15 MB.

## Files I Will Not Touch (existing behaviour preserved)

- `PhraseMatcherTest` — all 23 existing phrases must keep matching
- `LanguageDetectTest` — 4 detector tests must keep passing
- `MathEvalTest` — 5 maths tests must keep passing
- `ContactMatchTest` — 7 contact tests must keep passing
- All `AiProvidersTest` — 4 tests must keep passing
- `WakeWordTest` — 3 wake word tests must keep passing
- `WeatherCodeTest` — 3 weather code tests must keep passing
- `CallChoiceTest` — 3 call choice tests must keep passing
- `ExtraCommandsTest` — 4 extra command tests must keep passing
- `LocalTextTest` — 6 local text tests must keep passing
- `MediaCommandsTest` — 4 media command tests must keep passing
- `Manifest` — keep every declared permission; remove nothing that works
- `Prefs` — keep every existing key; migration only, no deletion
- `SonaService` / `WakeService` — keep foreground service structure
- `CommandRouter` — keep every `CommandKind` handler; add new ones as fallthroughs

## 2026-12-15 update — build decisions in this continuation

- **Memory**: conversation last 8 turns are kept in a plain SharedPreferences store, not Room. Reason: Android/Kotlin Room code generation failed repeatedly in this build environment, and SharedPreferences is enough for 8 short turns. It is easy to replace later without changing `MemoryWindow`. The timeline itself is still bounded at 60 lines in `Sona`, and “Forget this chat” clears both memory and lines.
- **Key storage**: API keys now go through `SecurePrefs`, a two-part Android Keystore + AES-GCM encrypted store. Existing plaintext keys are migrated on first read and the plaintext copy is removed. No API key is built into the APK now (the old `SONA_ARK_KEY` / `BuildConfig.ARK_KEY` option was removed in Phase 3); use the licence server for a shared key. No key is sent anywhere except its provider or the user’s licence server.
- **Failover**: `ProviderFailover` is a small in-process circuit breaker. On a failover-shaped error (429/5xx/timeout/network) the current provider is marked down for 3 minutes and Sona tries the next configured provider that has a key. The answer remains usable; no blank error is shown.
- **Local-only mode**: `Prefs.localOnly` blocks the licence-server and BYOK paths in `Llm.ask`, while device commands, maths, converter, jokes, reminders, notes, expenses, and facts keep working.
- **Speech language**: Android 13+ speech recognition now allows a preferred-language list (`en-US`, then the Settings language), falling back to only the Settings language on older Android. Reply language still comes from `AnswerLanguage.forQuestion`.
- **Reminder alarm**: Sona uses `AlarmClock.ACTION_SET_ALARM`, so Play does not require `USE_EXACT_ALARM` for a basic alarm; the reminder time is opened in the clock app and Sona reports the result honestly.
- **Android Auto**: no Car App Library media/voice app was added. Car use stays a high-contrast in-app car surface because voice-assistant categorisation differs by region and is not verified in this build.
- **Release**: release signing reads from `local.properties` keys `SONA_STORE_FILE`, `SONA_STORE_PASSWORD`, `SONA_KEY_ALIAS`, `SONA_KEY_PASSWORD` when present. R8 and resource shrinking are on for release, with keep-rules in `proguard-rules.pro` that currently keep all `com.sona.assistant.**` classes. The release APK size and behaviour are not measured in this build.

## What I Will Add (incremental, backward-compatible)

1. **Design system** — `Theme.kt` colour tokens, radii, motion durations, font loading
2. **Orb (SonaOrb)** — Compose component with state-based colour and animation, AGSL shader on API 13+, Canvas fallback on API 8-12
3. **Home screen** — Drifting gradient, live transcript, glass input bar, suggestion chips, conversation timeline
4. **Result cards** — `SonaReply` sealed model (spoken text + typed payload), weather, maths, contact choice, music/app launch, alarm/timer, joke with replay, error, licence notice
5. **Onboarding** — 3 screens with orb, plain-language permission reasons, live "say hello" demo (replaces microphone notice)
6. **Settings redesign** — Searchable glass sections: Voice, Language, AI, Calls and privacy, Routines and skills, Appearance, Advanced. New: Reduce motion, Local-only mode, voice/speed options, Whisper mode, Simple mode, backup/restore, privacy dashboard
7. **Self-test** — Glass checklist with green/amber/coral dots, "Run all" button, new checks: battery optimisation, wake-service health, TTS voice per language, call screening role, error counts last 24h
8. **Memory (last 8 turns)** — Room persistence, send with AI requests, "Forget this chat"
9. **Streaming AI replies** — SSE on OpenAI-compatible endpoints, show text as it arrives, speak first complete sentence
10. **Free answer router** — 6-layer pipeline: device commands → local answers → free live sources → free cloud model → on-device model → graceful finish
11. **Suggestion chips** — Context-aware (mornings: weather/alarm, evenings: Good night, driving: navigate/call), learn from local usage only
12. **Personal facts** — "Remember that my mother is Rina" → stored encrypted in Android Keystore → "call my mother" works
13. **Routines builder** — Visual editor to chain actions (volume, flashlight, open app, speak text, webhook); four existing routines become editable templates
14. **Custom skills** — User defines phrase that opens URL, app, or deep link; small JSON files exportable and shareable
15. **Converter** — Units offline; currency with cached rates refreshed when online
16. **Translate mode** — "Translate to Tamil: where is the station" → text + speak + Copy; two-language conversation mode
17. **Message drafting** — "Write polite message to landlord about late rent" → editable card with Copy and Share to WhatsApp
18. **Dictation mode** — Speak freely, Sona fixes punctuation/grammar in spoken language, then share sheet to any app
19. **Ask about a photo** — Camera/picker → vision model after user tap → show what's being sent
20. **Study buddy/tutor** — Voice quizzes, flashcards, simple spoken explanations, practice conversation with gentle corrections
21. **Cooking mode** — Hands-free steps: "next", "repeat", "start timer for this step", screen kept awake
22. **Health/habit reminders** — Medicine/water reminders with "Did you take it?" and weekly card; no medical advice
23. **Lists and money** — Checkable shopping list + voice expense log ("spent 250 on lunch") → local storage + weekly bar-chart
24. **Focus and sleep** — Pomodoro timer with orb progress ring + optional Do Not Disturb; bedside clock with sleep timer + on-device white noise
25. **Festival helper** — Local list of major Indian festivals + regional calendar dates, works offline
26. **Caller announce** — When call rings, speak contact name + "Answer or reject?" + voice reply
27. **SOS phrase** — "Sona emergency" → 5-second countdown → dial chosen emergency contact + prefilled location message (user sends)
28. **Simple mode** — Large buttons for Call, Weather, Time, Help only; family photos as one-tap call tiles
29. **Biometric gate** — Fingerprint/face check before unblocking all numbers, revealing keys, or deleting history
30. **Jetpack Glance widget** — Small orb + mic button on home screen
31. **Quick Settings tile** — Start Sona in one tap
32. **App shortcuts** — Talk, Timer, Weather, Good night on icon long-press
33. **VoiceInteractionService** — User can choose Sona as default assistant (power-button long-press), with clear opt-in
34. **Headset-button trigger** + share-sheet entry (summarise, translate, explain shared text)
35. **Public broadcast intents** — Tasker/Automate can trigger Sona and receive replies
36. **Smart-home webhooks** — "Turn on the fan" → user-configured webhook (Home Assistant, IFTTT, local server)
37. **Wear OS companion** — Tap wrist, speak, read result card on watch
38. **Car App Library check** — Note which categories allow voice assistants; findings in DESIGN_NOTES.md

## Play Store Safety Checklist

- [ ] No `QUERY_ALL_PACKAGES` — fixed app list only
- [ ] No `READ_CALL_LOG` — call log removed
- [ ] No accessibility service screen reading
- [ ] No notification-listener data collection
- [ ] Always-open microphone notice on first start
- [ ] Foreground service permanent notification while listening
- [ ] Wake word disclosure text if wake word added
- [ ] Play Billing for Pro plan (optional)
- [ ] Play Integrity to prevent licence id copy
- [ ] HTTPS licence server (for release)
- [ ] Data safety form: voice text + random licence id, not shared
- [ ] Privacy policy at public web address