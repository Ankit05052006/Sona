package com.sona.assistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.content.ContextCompat

/**
 * "Sona, where are you": rings on the alarm stream at full volume, vibrates,
 * and flashes the torch. Stops by itself after a while, or when the user stops it.
 *
 * Ringing starts when Sona has spoken "I am here." ([ringNow], called from the
 * speech callback). A delayed fallback starts the ring anyway if that callback
 * never comes, so the phone is never silent.
 */
object FindPhone {
    private const val TAG = "SonaFindPhone"
    private const val RUN_MS = 20_000L
    private const val FLASH_MS = 450L
    private const val FALLBACK_RING_DELAY_MS = 3_000L
    private const val MAX_TORCH_FAILURES = 40

    private val main = Handler(Looper.getMainLooper())
    // Volatile: start/stop may run on a background thread (command routing),
    // while the flash and ring callbacks run on the main thread.
    @Volatile private var context: Context? = null
    @Volatile private var active = false
    @Volatile private var player: MediaPlayer? = null
    @Volatile private var tone: ToneGenerator? = null
    @Volatile private var vibrator: Vibrator? = null
    @Volatile private var camera: CameraManager? = null
    @Volatile private var flashId: String? = null
    @Volatile private var flashOn = false
    @Volatile private var torchFailures = 0

    private val flashTask = object : Runnable {
        override fun run() {
            if (!active) return
            val manager = camera ?: return
            val id = flashId ?: return
            try {
                val next = !flashOn
                manager.setTorchMode(id, next)
                flashOn = next
                torchFailures = 0
            } catch (e: Exception) {
                // The camera may be busy for a moment. Keep the camera id so
                // stop() can still force the torch off, and retry a while.
                flashOn = false
                torchFailures++
                if (torchFailures == 1) Log.w(TAG, "torch failed, will retry", e)
                if (torchFailures >= MAX_TORCH_FAILURES) return
            }
            if (active) main.postDelayed(this, FLASH_MS)
        }
    }

    private val stopTask = Runnable { stop() }
    private val ringTask = Runnable { if (active) startRing() }

    @Synchronized
    fun start(c: Context) {
        stop()
        val app = c.applicationContext
        context = app
        active = true

        // If a past run was killed before it could restore the volume, put the
        // old volume back now, then save the current volume before raising it.
        restoreSavedVolume(app)
        val audio = app.getSystemService(AudioManager::class.java)
        if (audio != null) {
            try {
                val current = audio.getStreamVolume(AudioManager.STREAM_ALARM)
                Prefs.setFindSavedVolume(app, current)
                audio.setStreamVolume(
                    AudioManager.STREAM_ALARM,
                    audio.getStreamMaxVolume(AudioManager.STREAM_ALARM),
                    0
                )
            } catch (e: Exception) {
                Log.w(TAG, "alarm volume failed", e)
                Prefs.setFindSavedVolume(app, -1)
            }
        }

        startVibrate(app)
        startTorch(app)
        main.postDelayed(ringTask, FALLBACK_RING_DELAY_MS)
        main.postDelayed(stopTask, RUN_MS)
    }

    /** Starts the ring now. Sona calls this after speaking "I am here.". Safe to call twice. */
    @Synchronized
    fun ringNow() {
        main.removeCallbacks(ringTask)
        if (!active) return
        if (player == null && tone == null) startRing()
    }

    @Synchronized
    fun stop() {
        if (!active && context == null) return
        active = false
        main.removeCallbacks(flashTask)
        main.removeCallbacks(stopTask)
        main.removeCallbacks(ringTask)

        val mp = player
        player = null
        if (mp != null) {
            try {
                mp.stop()
            } catch (_: Exception) {
            }
            releaseQuietly(mp)
        }
        val tg = tone
        tone = null
        if (tg != null) {
            try {
                tg.stopTone()
            } catch (_: Exception) {
            }
            try {
                tg.release()
            } catch (_: Exception) {
            }
        }
        try {
            vibrator?.cancel()
        } catch (_: Exception) {
        }
        vibrator = null
        // Always try to switch the torch off, even when our on/off state is
        // unsure, so the torch is never left on by mistake.
        val manager = camera
        val id = flashId
        if (manager != null && id != null) {
            try {
                manager.setTorchMode(id, false)
            } catch (e: Exception) {
                Log.w(TAG, "torch off failed", e)
            }
        }
        flashOn = false
        torchFailures = 0
        camera = null
        flashId = null

        val app = context
        if (app != null) restoreSavedVolume(app)
        context = null
    }

    /** Puts back the alarm volume saved at start, then clears the saved value. */
    private fun restoreSavedVolume(c: Context) {
        val saved = Prefs.findSavedVolume(c)
        if (saved < 0) return
        try {
            c.getSystemService(AudioManager::class.java)
                ?.setStreamVolume(AudioManager.STREAM_ALARM, saved, 0)
        } catch (e: Exception) {
            Log.w(TAG, "restore volume failed", e)
        } finally {
            Prefs.setFindSavedVolume(c, -1)
        }
    }

    private fun startVibrate(c: Context) {
        val v = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            c.getSystemService(VibratorManager::class.java)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            c.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (v == null || !v.hasVibrator()) return
        try {
            v.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 800, 400), 0))
            vibrator = v
        } catch (e: Exception) {
            Log.w(TAG, "vibrate failed", e)
        }
    }

    private fun startTorch(c: Context) {
        val allowed = ContextCompat.checkSelfPermission(c, Manifest.permission.CAMERA) ==
            PackageManager.PERMISSION_GRANTED
        if (!allowed) return
        val manager = c.getSystemService(CameraManager::class.java) ?: return
        val id = try {
            manager.cameraIdList.firstOrNull { cameraId ->
                manager.getCameraCharacteristics(cameraId)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "torch find failed", e)
            null
        } ?: return
        camera = manager
        flashId = id
        flashOn = false
        torchFailures = 0
        flashTask.run()
    }

    @Synchronized
    private fun startRing() {
        val c = context ?: return
        if (!active || player != null || tone != null) return
        var uri = try {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        } catch (e: Exception) {
            Log.w(TAG, "alarm sound lookup failed", e)
            null
        }
        if (uri == null) {
            uri = try {
                RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)
            } catch (e: Exception) {
                Log.w(TAG, "ringtone lookup failed", e)
                null
            }
        }
        if (uri == null) {
            startToneFallback()
            return
        }
        try {
            val mp = MediaPlayer()
            // Keep the player in a field from the start, so stop() can always
            // reach it, even while it is still preparing.
            player = mp
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(c, uri)
            mp.isLooping = true
            mp.setOnPreparedListener {
                synchronized(this) {
                    if (!active || player !== mp) {
                        releaseQuietly(mp)
                        return@setOnPreparedListener
                    }
                    try {
                        mp.start()
                    } catch (e: Exception) {
                        Log.w(TAG, "ring start failed", e)
                        releaseQuietly(mp)
                        if (player === mp) player = null
                        if (active) startToneFallback()
                    }
                }
            }
            mp.setOnErrorListener { _, _, _ ->
                synchronized(this) {
                    Log.w(TAG, "ring player error")
                    releaseQuietly(mp)
                    if (player === mp) player = null
                    if (active) startToneFallback()
                }
                true
            }
            // Async prepare: stop() stays responsive and the main thread never blocks.
            mp.prepareAsync()
        } catch (e: Exception) {
            Log.w(TAG, "ring failed", e)
            val mp = player
            player = null
            if (mp != null) releaseQuietly(mp)
            if (active) startToneFallback()
        }
    }

    /** Fallback beep when the phone has no usable alarm sound file. */
    @Synchronized
    private fun startToneFallback() {
        if (!active || tone != null) return
        try {
            val t = ToneGenerator(AudioManager.STREAM_ALARM, 100)
            tone = t
            t.startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, -1)
        } catch (e: Exception) {
            Log.w(TAG, "tone failed", e)
            val t = tone
            tone = null
            if (t != null) {
                try {
                    t.release()
                } catch (_: Exception) {
                }
            }
        }
    }

    private fun releaseQuietly(mp: MediaPlayer) {
        try {
            mp.release()
        } catch (_: Exception) {
        }
    }
}
