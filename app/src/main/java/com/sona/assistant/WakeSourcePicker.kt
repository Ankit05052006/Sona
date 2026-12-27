package com.sona.assistant

import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/** Helper for picking an audio source in [WakeService]. */
private object WakeSourcePicker {
    private val tried = java.util.concurrent.atomic.AtomicBoolean(false)

    fun tryCheck(source: Int): Boolean {
        if (tried.getAndSet(true)) return false
        return mediaScan(source)
    }

    suspend fun tryRecSource(source: Int): AudioRecord? = suspendCancellableCoroutine { cont ->
        val rec = runBlocking {
            try {
                val min = AudioRecord.getMinBufferSize(
                    WakeKws.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                if (min <= 0) null else AudioRecord(source, WakeKws.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 1600 * 2 * 2))
            } catch (_: Exception) { null }
        }
        if (rec != null && rec.state == AudioRecord.STATE_INITIALIZED) cont.resume(rec)
        else cont.resume(null)
    }

    private fun mediaScan(source: Int): Boolean {
        return kotlinx.coroutines.runBlocking {
            try {
                val min = AudioRecord.getMinBufferSize(
                    WakeKws.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
                )
                if (min <= 0) return@runBlocking false
                val rec = AudioRecord(source, WakeKws.SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(min * 2, 1600 * 2 * 2))
                val ok = rec.state == AudioRecord.STATE_INITIALIZED
                try { rec.release() } catch (_: Exception) {}
                ok
            } catch (_: Exception) {
                false
            }
        }
    }
}
