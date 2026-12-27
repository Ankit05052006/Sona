package com.sona.assistant

import android.Manifest
import android.content.Context
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.speech.SpeechRecognizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/** Pure rules for the quick self-test. Unit-tested without Android. */
object QuickCheckRules {
    /** Names of permissions that are off. */
    fun missingPermissionLabels(checks: List<Pair<String, Boolean>>): List<String> =
        checks.filterNot { it.second }.map { it.first }

    fun keyWorks(reply: String): Boolean = reply.startsWith("Key works")
}

/**
 * Safe one-tap checks for the Self-test screen: microphone, speech, key and permissions.
 * The microphone sample is checked for sound and then thrown away. No audio is saved.
 */
object PhoneCheck {

    data class Result(val label: String, val detail: String, val ok: Boolean)

    suspend fun run(ctx: Context, onResult: (Result) -> Unit) {
        // The wake listener holds the microphone. Pause it for the check, then start it again.
        val wake = WakeService.instance
        wake?.pauseLoop()
        try {
            onResult(safely("Microphone") { checkMicrophone(ctx) })
            onResult(safely("Speech") { checkSpeech(ctx) })
            onResult(safely("Key") { checkKey(ctx) })
            onResult(checkPermissions(ctx))
        } finally {
            wake?.resumeLoop()
        }
    }

    /** One broken check must not stop the other checks. */
    private suspend fun safely(label: String, block: suspend () -> Result): Result = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result(label, "Check error: " + (e.message ?: "unknown"), false)
    }

    private suspend fun checkMicrophone(ctx: Context): Result {
        if (!Permissions.granted(ctx, Manifest.permission.RECORD_AUDIO)) {
            return Result("Microphone", "Microphone permission is off", false)
        }
        return withContext(Dispatchers.IO) {
            var record: AudioRecord? = null
            try {
                val min = AudioRecord.getMinBufferSize(
                    WakeKws.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (min <= 0) return@withContext Result("Microphone", "Microphone is not supported", false)
                val rec = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    WakeKws.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(min * 2, 1600 * 2 * 2)
                )
                record = rec
                if (rec.state != AudioRecord.STATE_INITIALIZED) {
                    return@withContext Result("Microphone", "Microphone is busy or not ready", false)
                }
                rec.startRecording()
                val buffer = ShortArray(maxOf(min, 1600))
                val read = rec.read(buffer, 0, buffer.size)
                if (read > 0) {
                    Result("Microphone", "Recorded a short sample from the microphone", true)
                } else {
                    Result("Microphone", "Microphone gave no audio", false)
                }
            } catch (e: SecurityException) {
                Result("Microphone", "Microphone permission is off", false)
            } catch (e: Exception) {
                Result("Microphone", "Microphone error: " + (e.message ?: "unknown"), false)
            } finally {
                try { record?.stop() } catch (_: Exception) {}
                try { record?.release() } catch (_: Exception) {}
            }
        }
    }

    private suspend fun checkSpeech(ctx: Context): Result {
        if (!Permissions.granted(ctx, Manifest.permission.RECORD_AUDIO)) {
            return Result("Speech", "Microphone permission is off", false)
        }
        if (!SpeechRecognizer.isRecognitionAvailable(ctx)) {
            return Result("Speech", "No speech recognition service on this phone", false)
        }
        if (!SpeechOut.isReady()) {
            return Result("Speech", "Voice engine is not ready", false)
        }
        val spoke = withTimeoutOrNull(6000L) {
            suspendCancellableCoroutine<Boolean> { cont ->
                SpeechOut.speak("Sona check.") { ok -> if (cont.isActive) cont.resume(ok) }
                cont.invokeOnCancellation { SpeechOut.stop() }
            }
        }
        return when (spoke) {
            true -> Result("Speech", "Speech service and voice output work", true)
            false -> Result("Speech", "No voice came out. Check volume or another app using audio", false)
            null -> Result("Speech", "Voice output took too long", false)
        }
    }

    private suspend fun checkKey(ctx: Context): Result {
        if (!Prefs.anyApiKey(ctx) && Prefs.serverUrl(ctx).isBlank()) {
            return Result("Key", "No model key in Settings", false)
        }
        val reply = withTimeoutOrNull(45_000L) { Llm.probe(ctx) }
        return when {
            reply == null -> Result("Key", "No answer from the AI service in 45 seconds", false)
            QuickCheckRules.keyWorks(reply) -> Result("Key", reply.take(100), true)
            else -> Result("Key", AiErrorText.friendly(reply).take(120), false)
        }
    }

    private fun checkPermissions(ctx: Context): Result {
        val missing = QuickCheckRules.missingPermissionLabels(
            Permissions.all.map { (permission, label) -> label to Permissions.granted(ctx, permission) }
        )
        return if (missing.isEmpty()) {
            Result("Permissions", "All ${Permissions.all.size} permissions are on", true)
        } else {
            Result("Permissions", "Missing: " + missing.joinToString(", "), false)
        }
    }
}
