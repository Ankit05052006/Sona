package com.sona.assistant

import android.content.Context
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log

/** Short beeps and vibrations that tell the user Sona heard the wake word. */
object WakeFeedback {
    private const val TAG = "SonaWakeFeedback"
    private val main = Handler(Looper.getMainLooper())
    @Volatile
    private var lastWake = 0L

    /** A clear chime and a double vibration when the wake word is heard. */
    fun wakeHeard(c: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastWake < 700L) return
        lastWake = now
        val mode = Prefs.wakeFeedback(c)
        if (mode == Prefs.FEEDBACK_VIBRATE || mode == Prefs.FEEDBACK_BOTH) {
            vibrate(c, longArrayOf(0, 80, 70, 140))
        }
        if (mode == Prefs.FEEDBACK_BEEP || mode == Prefs.FEEDBACK_BOTH) {
            beep(c, ToneGenerator.TONE_PROP_ACK, 200)
        }
    }

    /** A short beep and a small vibration when listening starts from a tap. */
    fun listening(c: Context) {
        val mode = Prefs.wakeFeedback(c)
        if (mode == Prefs.FEEDBACK_VIBRATE || mode == Prefs.FEEDBACK_BOTH) {
            vibrate(c, longArrayOf(0, 30))
        }
        if (mode == Prefs.FEEDBACK_BEEP || mode == Prefs.FEEDBACK_BOTH) {
            beep(c, ToneGenerator.TONE_PROP_BEEP, 110)
        }
    }

    private fun beep(c: Context, toneType: Int, durationMs: Int) {
        try {
            val am = c.getSystemService(AudioManager::class.java)
            if (am?.ringerMode == AudioManager.RINGER_MODE_SILENT) return
            val tone = ToneGenerator(AudioManager.STREAM_MUSIC, 80)
            try {
                tone.startTone(toneType, durationMs)
            } finally {
                main.postDelayed({ try { tone.release() } catch (_: Exception) {} }, durationMs + 250L)
            }
        } catch (e: Exception) {
            Log.w(TAG, "beep failed", e)
        }
    }

    private fun vibrate(c: Context, pattern: LongArray) {
        try {
            val v: Vibrator? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                c.getSystemService(VibratorManager::class.java)?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (v == null || !v.hasVibrator()) return
            v.vibrate(VibrationEffect.createWaveform(pattern, -1))
        } catch (e: Exception) {
            Log.w(TAG, "vibrate failed", e)
        }
    }
}
