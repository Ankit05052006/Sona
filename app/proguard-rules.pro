# Sona release rules. Keep the tiny hand-rolled JSON and reflection entry points.
-keep class com.sona.assistant.** { *; }
# sherpa-onnx reads config objects by field name from native code, so keep them.
-keep class com.k2fsa.sherpa.onnx.** { *; }
-dontwarn org.json.**
-keepattributes Signature
