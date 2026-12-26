# Wake word engine choice, Phase 2

Date: 24 December 2026. Sona needs an on-device wake word for “Hey Sona” and “Sona”.

## Comparison

| | Porcupine, Picovoice | openWakeWord | sherpa-onnx KWS |
|---|---|---|---|
| Licence | Closed source. The SDK is Apache-2.0, but it needs a Picovoice AccessKey. Free tier AccessKeys were shut down on 30 June 2026. The company says there is no non-commercial tier and that it focuses on enterprise deployments. Commercial use needs a paid key. | Code is Apache-2.0. The shipped pre-trained models are CC BY-NC-SA 4.0, non-commercial. Models trained on openwakeword.com are non-commercial unless you buy a commercial licence. | Code is Apache-2.0. The English KWS model package, GigaSpeech 3.3M from 2024-01-01, is marked Apache-2.0 in its README. The GigaSpeech data terms restrict the dataset to non-commercial research and say trained models may be eligible for commercial use. Check before selling the app. |
| “Hey Sona” support | Yes. It can be typed in the Picovoice Console in seconds, but that needs an account and a paid plan for commercial use. A custom keyword is a `.ppn` file. | No pre-trained “Hey Sona”. Needs a custom model trained with the training notebook, 30 to 60+ minutes, with synthetic TTS and large datasets. | Yes. Open-vocabulary KWS means any phrase can be typed into a keywords file. No retraining. We used SentencePiece BPE tokens `▁HE Y ▁SO N A` and `▁SO N A`. |
| Accuracy | Best. Public benchmark: 97.3% detection at 1 false alarm per 10 hours, noise robust. | Good. Target: under 5% missed, under 0.5 false alarms per hour. Third-party 10 dB noise test: about 63 to 88% hit rate depending on the word. No “Hey Sona” data. | Weaker. Third-party 10 dB noise test: about 66% mean hit rate across six words, with large word-to-word variation. Threshold and score can be tuned. Not phone-tested yet. |
| Battery / CPU | Very low: about 0.6% CPU on a Raspberry Pi 5, vendor benchmark. | Low: small CPU models per 80 ms frame. | Low to moderate: 3.3M parameter streaming Zipformer in ONNX Runtime, 1 thread, 100 ms chunks. Likely more CPU than Porcupine, less than speech recognition. Needs a measurement on a phone. |
| App size | Small: SDK and model in the low megabytes. | Runtime, ONNX Runtime, about 10 to 20 MB per ABI, plus about 3.5 MB of models. | Runtime: the static-link AAR is 41 MB, arm64-v8a 26 MB and armeabi-v7a 18 MB `.so`. With two ABIs the debug APK grew from 8.8 MB to 56 MB. Model: about 5 MB int8, about 3.9 MB encoder, 0.27 MB decoder, 0.16 MB joiner, and tokens. |
| Key or account needed | Yes: an AccessKey, and a console account to make “Hey Sona”. A key in the APK breaks the project rule “no API key inside the APK”. | No key. Needs a custom model file, which is not available here. | No key, no account, no network. Works offline. |

## Choice: sherpa-onnx keyword spotting

Reason: Porcupine is the best engine on accuracy, battery, and size, but it needs a paid AccessKey and a console account after the free tier shutdown, and it would put a key in the APK. openWakeWord has no “Hey Sona” model, and its shipped models are non-commercial. sherpa-onnx is the only option that works today, offline, with no key, and can detect a custom “Hey Sona” phrase without training.

Trade-offs accepted:

- Larger APK, about +47 MB with two ABIs. x86 and x86_64 native files are left out.
- Accuracy is lower than Porcupine. Threshold tuning and real-phone testing are needed.
- English only for the wake phrase. Hindi and Bengali wake words are not included.
- Model weights licence: the model package says Apache-2.0. The GigaSpeech dataset terms are non-commercial research, with a route to commercial licensing. Check before selling the app.

## How the wake word works now

- `WakeService` opens `AudioRecord` at 16 kHz mono, reads 100 ms chunks, and feeds them to the sherpa-onnx `KeywordSpotter` with the model files in `app/src/main/assets/sona_kws/`.
- Keywords: `HEY SONA`, `SONA`, `OK SONA`, and `OKAY SONA`, with BPE tokens in `keywords.txt`. Each line has its own boost and threshold, `:2.0 #0.15`. After two "wrong wake" reports, Sona uses `keywords_strict.txt` with `#0.20` until the count is reset in Settings.
- Quiet voices: the spotter lifts weak audio toward a target level before the model sees it. The gain goes up slowly to at most 4 times, only when a chunk is clearly above the noise floor. Background noise is not amplified, a short gap between words holds the gain, and a loud chunk drops the gain to 1 at once. Barge mode keeps gain 1 so Sona's own voice echo is not raised.
- The spotter runs on a worker thread. It pauses and frees the microphone while Sona listens to a command or speaks, then resumes.
- The partial wake lock is set again every 10 minutes while listening, so the CPU stays awake for long sessions.
- No audio is sent off the phone. No network or key is used.

## APK size check, 24 December 2026

- Official v2.0.4 Android downloads: `sherpa-onnx-2.0.4.aar`, 55.4 MB, needs a separate ONNX Runtime library, and `sherpa-onnx-static-link-onnxruntime-2.0.4.aar`, 40.1 MB, used here. There is no keyword-spotter-only AAR. The other small file, 28.9 MB RKNN, is for Rockchip NPU chips, not phones. The sherpa-onnx docs say the prebuilt library uses the full ONNX Runtime build. A smaller one needs a custom source build with the Android NDK.
- The AAR has native code for four ABIs. We keep `arm64-v8a`, 26.5 MB, and `armeabi-v7a`, 18.0 MB. Both are kept because some budget phones are still 32-bit only. The model files add about 5 MB, about 3.9 MB compressed in the APK.
- Measured APK sizes, one APK with both ABIs, current build:
  - Debug: 55.1 MiB, 57,761,635 bytes.
  - Release unsigned: 47.5 MiB, 49,845,618 bytes.
- Test build with ABI splits, one APK per ABI, so every phone is still supported:
  - Debug: arm64-v8a 37.8 MiB, armeabi-v7a 29.8 MiB.
  - Release unsigned: arm64-v8a 30.3 MiB, armeabi-v7a 22.2 MiB.
- The test split setting was reverted. The build again makes one APK with both ABIs.

Sources:

- https://github.com/Picovoice/porcupine/issues/1574, free tier shutdown, 2026
- https://picovoice.ai/docs/benchmark/wake-word/, Porcupine accuracy and CPU
- https://github.com/dscripka/openWakeWord, models, licence, targets
- https://k2-fsa.github.io/sherpa/onnx/kws/pretrained_models/index.html, models, keywords
- https://github.com/k2-fsa/sherpa-onnx/issues/4235, KWS model licence discussion
- https://github.com/phonlet-ai/wake/blob/main/docs/benchmark.md, third-party benchmark table
