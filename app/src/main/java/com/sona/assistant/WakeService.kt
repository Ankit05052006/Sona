package com.sona.assistant

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.KeywordSpotter
import com.k2fsa.sherpa.onnx.OnlineStream

/**
 * Listens for the wake word "Hey Sona" while the phone is on.
 * Runs only when the user turns the wake word on in Settings, and shows a notification the whole time.
 * It pauses while Sona listens to a command or speaks, so the microphone is never used twice.
 */
class WakeService : Service() {

    private var worker: Thread? = null
    @Volatile
    private var listening = false
    @Volatile
    private var recorder: AudioRecord? = null
    private var paused = false
    /** True while Sona speaks and the spotter listens for "Hey Sona" to interrupt. */
    @Volatile
    private var bargeMode = false
    private var keepAwake: PowerManager.WakeLock? = null
    private var wakeScreenLock: PowerManager.WakeLock? = null
    private var uiToken = 0
    private val handler = Handler(Looper.getMainLooper())
    // Separate from handler: pauseLoop() clears handler, but the blocked-open check must survive it.
    private val checkHandler = Handler(Looper.getMainLooper())

    override fun onCreate() {
        super.onCreate()
        instance = this
        Sona.init(applicationContext)
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "Sona wake word", NotificationManager.IMPORTANCE_LOW).apply {
                    description = "Shown while Sona listens for the wake phrase"
                    setShowBadge(false)
                }
            )
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        bargeMode = false
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setContentTitle("Sona is ready for \"Hey Sona\"")
            .setContentText("Say \"Hey Sona\" or \"OK Sona\" to wake me. Tap to open Sona.")
            .setSmallIcon(R.drawable.ic_mic)
            .setContentIntent(open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
        try {
            startForeground(NOTIFICATION_ID, notification)
            running = true
        } catch (e: Exception) {
            Log.w(TAG, "startForeground failed", e)
            // Android blocked the microphone service in the background. Ask the user to tap.
            if (Prefs.wakeEnabled(this)) notifyRestartNeeded(this)
            stopSelf()
            return START_NOT_STICKY
        }
        if (!Prefs.wakeEnabled(this) || !micGranted()) {
            stopSelf()
            return START_NOT_STICKY
        }
        // If Sona is already handling a command, stay quiet until it is idle again.
        if (Sona.state.value != SonaState.IDLE) {
            paused = true
            return START_STICKY
        }
        paused = false
        listen()
        return START_STICKY
    }

    private fun micGranted(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun listen() {
        bargeMode = false
        if (paused) return
        // Never compete with Sona's own microphone use.
        if (Sona.state.value != SonaState.IDLE) {
            paused = true
            return
        }
        if (!micGranted()) {
            stopSelf()
            return
        }
        stopEngine()
        if (!WakeKws.modelPresent(this)) {
            Log.w(TAG, "wake word model missing")
            Prefs.setLastError(this, "Wake word model missing")
            Sona.pushSystem(WakeKws.ERROR_MESSAGE)
            notifyAlert(this, "Hey Sona is off", WakeKws.ERROR_MESSAGE)
            stopSelf()
            return
        }
        holdCpuAwake()
        listening = true
        worker = Thread({ runSpotter() }, "SonaWakeKws").apply { start() }
    }

    /** Runs the on-device keyword spotter: microphone -> sherpa-onnx -> wake. */
    @SuppressLint("MissingPermission")
    private fun runSpotter(barge: Boolean = false) {
        var engine: KeywordSpotter? = null
        var stream: OnlineStream? = null
        var rec: AudioRecord? = null
        var failure: Throwable? = null
        var modelFailed = false
        var woke = false
        try {
            try {
                engine = WakeKws.create(this, bargeOnly = barge)
                stream = engine.createStream()
            } catch (e: Throwable) {
                modelFailed = true
                throw e
            }
            val minBytes = AudioRecord.getMinBufferSize(
                WakeKws.SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
            )
            if (minBytes <= 0) throw IllegalStateException("microphone buffer not available")
            // While Sona speaks, the communication source can use echo cancellation.
            // Some phones refuse VOICE_RECOGNITION in the background, so fall back to MIC.
            val sources = if (barge) intArrayOf(MediaRecorder.AudioSource.VOICE_COMMUNICATION)
                else intArrayOf(MediaRecorder.AudioSource.VOICE_RECOGNITION, MediaRecorder.AudioSource.MIC)
            val bufferSize = maxOf(minBytes * 2, 1600 * 2 * 2)
            for (source in sources) {
                val candidate = try {
                    AudioRecord(
                        source,
                        WakeKws.SAMPLE_RATE,
                        AudioFormat.CHANNEL_IN_MONO,
                        AudioFormat.ENCODING_PCM_16BIT,
                        bufferSize
                    )
                } catch (_: Exception) {
                    null
                }
                if (candidate != null && candidate.state == AudioRecord.STATE_INITIALIZED) {
                    rec = candidate
                    break
                }
                try { candidate?.release() } catch (_: Exception) {}
            }
            if (rec == null) throw IllegalStateException("microphone not ready")
            recorder = rec
            rec.startRecording()
            val pcm = ShortArray(1600) // 100 ms at 16 kHz
            val samples = FloatArray(pcm.size)
            // Noise-aware gain for quiet voices. Barge mode keeps gain 1 so echo is not raised.
            var gainState = WakeKws.GainState()
            var lastCpuLock = SystemClock.elapsedRealtime()
            while (listening && (barge || !paused)) {
                val n = rec.read(pcm, 0, pcm.size)
                if (n <= 0) {
                    if (n < 0) throw IllegalStateException("microphone read failed: $n")
                    continue
                }
                // A partial wake lock can time out. Set it again while listening.
                if (SystemClock.elapsedRealtime() - lastCpuLock > 10 * 60 * 1000L) {
                    holdCpuAwake()
                    lastCpuLock = SystemClock.elapsedRealtime()
                }
                val gain = if (barge) 1f else {
                    gainState = WakeKws.nextGain(gainState, WakeKws.rms(pcm, n))
                    gainState.gain
                }
                WakeKws.amplify(pcm, n, gain, samples)
                stream.acceptWaveform(if (n == samples.size) samples else samples.copyOf(n), WakeKws.SAMPLE_RATE)
                while (engine.isReady(stream)) {
                    engine.decode(stream)
                    val result = engine.getResult(stream)
                    if (result.keyword.isNotBlank()) {
                        engine.reset(stream)
                        if (WakeKws.isWakeResult(result.keyword)) {
                            Log.i(TAG, "wake word heard: " + result.keyword)
                            woke = true
                            break
                        }
                    }
                }
                if (woke) break
            }
        } catch (e: Throwable) {
            failure = e
        } finally {
            // Free the microphone and the model before reporting an error or retry.
            if (recorder === rec) recorder = null
            try { rec?.stop() } catch (_: Exception) {}
            try { rec?.release() } catch (_: Exception) {}
            try { stream?.release() } catch (_: Exception) {}
            try { engine?.release() } catch (_: Exception) {}
            listening = false
        }
        // The microphone is free now, so Sona can start listening at once.
        if (woke) {
            handler.post { wake() }
            return
        }
        val e = failure ?: return
        if (barge) {
            // The reply ended or the user interrupted. Do not stop the wake service for this.
            Log.w(TAG, "barge listener failed", e)
            return
        }
        Log.w(TAG, "wake listener failed", e)
        val modelProblem = modelFailed || !WakeKws.modelPresent(this)
        if (modelProblem) {
            // The model is missing or broken. Retrying cannot fix it, so show why and stop.
            Prefs.setLastError(this, "Wake word model: " + (e.message ?: "failed"))
            handler.post {
                if (!paused) {
                    Sona.pushSystem(WakeKws.ERROR_MESSAGE)
                    notifyAlert(this, "Hey Sona is off", WakeKws.ERROR_MESSAGE)
                }
                stopSelf()
            }
            return
        }
        // A pause is normal when Sona listens or speaks. resumeLoop() starts the listener again.
        if (!WakeKws.shouldRetryAfterFailure(
                modelFailed = false,
                modelPresent = true,
                paused = paused,
                serviceRunning = running
            )
        ) return
        Prefs.setLastError(this, "Wake word: " + (e.message ?: "failed"))
        handler.post { retry(400) }

    }

    /** Keeps the CPU awake while the wake word listener runs with the screen off. */
    private fun holdCpuAwake() {
        try {
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (keepAwake == null) {
                keepAwake = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Sona:wakeWord").apply {
                    setReferenceCounted(false)
                }
            }
            val lock = keepAwake ?: return
            if (lock.isHeld) lock.release()
            lock.acquire(15 * 60 * 1000L)
        } catch (e: Exception) {
            Log.w(TAG, "cpu wake lock failed", e)
        }
    }

    /** Turns the screen on when the wake word is heard. */
    @Suppress("DEPRECATION")
    private fun wakeScreen() {
        try {
            val pm = getSystemService(PowerManager::class.java) ?: return
            if (wakeScreenLock == null) {
                wakeScreenLock = pm.newWakeLock(
                    PowerManager.SCREEN_BRIGHT_WAKE_LOCK or
                        PowerManager.ACQUIRE_CAUSES_WAKEUP or
                        PowerManager.ON_AFTER_RELEASE,
                    "Sona:wakeScreen"
                ).apply { setReferenceCounted(false) }
            }
            wakeScreenLock?.acquire(8000L)
        } catch (e: Exception) {
            Log.w(TAG, "screen wake lock failed", e)
        }
    }

    private fun releaseWakeLocks() {
        try { keepAwake?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        try { wakeScreenLock?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
    }

    /** The wake word was heard. Open the screen if Android allows it, and start listening. */
    private fun wake() {
        // During barge-in the wake loop is paused, but "Hey Sona" must still work.
        if (paused && !bargeMode) return
        bargeMode = false
        paused = true
        handler.removeCallbacksAndMessages(null)
        stopEngine()
        WakeFeedback.wakeHeard(this)
        wakeScreen()
        val open = Intent(this, MainActivity::class.java).apply {
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP
            )
            putExtra(EXTRA_WAKE, true)
        }
        // Android 15 and 16 need a visible overlay window to open the screen from the background.
        if (!AppForeground.visible) {
            val overlayShown = Build.VERSION.SDK_INT >= Build.VERSION_CODES.VANILLA_ICE_CREAM &&
                OverlayWindow.showBrief(this)
            // Without the overlay window, a full-screen alert opens Sona when the normal open is blocked.
            if (!overlayShown && !Permissions.canOpenFromBackground(this)) {
                notifyAlert(this, "Sona heard you", "Opening Sona…", fullScreen = true)
            }
        }
        // Android can silently block this launch. Check that the screen really opened.
        val myToken = ++uiToken
        try {
            startActivity(open)
        } catch (e: Exception) {
            Log.w(TAG, "could not open screen", e)
        }
        checkHandler.postDelayed({
            if (myToken == uiToken && !AppForeground.visible) onOpenBlocked()
        }, 4000L)
        Sona.startListening(fromWake = true)
    }

    /** Called when Sona comes to the screen, so the block check can stand down. */
    fun onUiShown() {
        uiToken++
        checkHandler.removeCallbacksAndMessages(null)
        OverlayWindow.remove(this)
        try {
            getSystemService(NotificationManager::class.java)?.cancel(ALERT_ID)
        } catch (_: Exception) {
        }
    }

    /** Android blocked the screen open. Tell the user in the chat and in a notification. */
    private fun onOpenBlocked() {
        Log.w(TAG, "Android blocked the background screen open")
        Sona.pushSystem(Permissions.BLOCKED_OPEN_MESSAGE)
        notifyAlert(this, "Sona heard you", Permissions.BLOCKED_OPEN_MESSAGE)
    }

    /**
     * Listens for "Hey Sona" while Sona speaks, so the user can interrupt the answer.
     * Only runs when the wake word is on. Uses the full wake phrase to avoid waking on echo.
     */
    fun startBargeIn() {
        if (!Prefs.wakeEnabled(this) || !micGranted() || !running) return
        if (Sona.state.value != SonaState.SPEAKING) return
        if (!WakeKws.modelPresent(this)) return
        handler.removeCallbacksAndMessages(null)
        stopEngine()
        bargeMode = true
        listening = true
        worker = Thread({ runSpotter(barge = true) }, "SonaBargeKws").apply { start() }
    }

    /** Stop listening for now while Sona handles a command or speaks. The service stays alive. */
    fun pauseLoop() {
        bargeMode = false
        paused = true
        handler.removeCallbacksAndMessages(null)
        stopEngine()
    }

    /** Start listening for the wake word again. */
    fun resumeLoop() {
        val wasBarge = bargeMode
        bargeMode = false
        // A barge listener runs while the loop is paused, so stop it before normal listening.
        if (wasBarge) stopEngine()
        if (!Prefs.wakeEnabled(this) || !micGranted()) return
        if (!paused) return
        if (Sona.state.value != SonaState.IDLE) return
        paused = false
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ listen() }, 30)
    }

    private fun retry(delayMs: Long) {
        handler.removeCallbacksAndMessages(null)
        handler.postDelayed({ listen() }, delayMs)
    }

    /** Stops the microphone reader. The worker thread then frees the model and stream. */
    private fun stopEngine() {
        listening = false
        val rec = recorder
        try {
            rec?.stop()
        } catch (_: Exception) {
        }
        val w = worker
        worker = null
        if (w != null && w !== Thread.currentThread()) {
            try {
                w.join(800)
            } catch (_: InterruptedException) {
            }
        }
    }

    override fun onDestroy() {
        instance = null
        running = false
        handler.removeCallbacksAndMessages(null)
        checkHandler.removeCallbacksAndMessages(null)
        stopEngine()
        releaseWakeLocks()
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }

    /** The app was swiped away from recent apps. Keep listening, so the wake word still opens Sona. */
    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (Prefs.wakeEnabled(this) && micGranted()) {
            start(applicationContext)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "SonaWake"
        private const val CHANNEL = "sona_wake"
        private const val NOTIFICATION_ID = 2
        private const val ALERT_CHANNEL = "sona_alerts"
        private const val ALERT_ID = 3
        const val EXTRA_WAKE = "wake"

        @Volatile
        var instance: WakeService? = null
            private set

        @Volatile
        private var running = false

        /**
         * Ask the wake word service to run. onStartCommand decides whether it may listen now.
         * If Sona is already listening, thinking, or speaking, the service stays paused.
         */
        fun start(c: Context): Boolean {
            val inst = instance
            if (inst != null && running) {
                // If the loop was left paused, wake it up again.
                inst.resumeLoop()
                return true
            }
            return try {
                ContextCompat.startForegroundService(c, Intent(c, WakeService::class.java))
                true
            } catch (e: Exception) {
                Log.w(TAG, "wake service start failed", e)
                false
            }
        }

        /** High-priority notification for a clear message when something needs the user. */
        fun notifyAlert(c: Context, title: String, text: String, fullScreen: Boolean = false) {
            try {
                val manager = c.getSystemService(NotificationManager::class.java) ?: return
                manager.createNotificationChannel(
                    NotificationChannel(ALERT_CHANNEL, "Sona alerts", NotificationManager.IMPORTANCE_HIGH).apply {
                        description = "Shown when Android blocks Sona or Sona needs your attention"
                        setShowBadge(true)
                    }
                )
                val open = PendingIntent.getActivity(
                    c, 1,
                    Intent(c, MainActivity::class.java).apply {
                        addFlags(
                            Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        )
                        // Only a wake alert should start listening at once.
                        if (fullScreen) putExtra(EXTRA_WAKE, true)
                    },
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
                )
                val n = NotificationCompat.Builder(c, ALERT_CHANNEL)
                    .setContentTitle(title)
                    .setContentText(text)
                    .setStyle(NotificationCompat.BigTextStyle().bigText(text))
                    .setSmallIcon(R.drawable.ic_mic)
                    .setContentIntent(open)
                    .setAutoCancel(true)
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .apply { if (fullScreen) setFullScreenIntent(open, true) }
                    .build()
                manager.notify(ALERT_ID, n)
            } catch (e: Exception) {
                Log.w(TAG, "alert failed", e)
            }
        }

        /** Tell the user that Android blocked a background open, with a tap-to-open notification. */
        fun notifyBlocked(c: Context) {
            notifyAlert(c, "Sona could not open", Permissions.BLOCKED_ACTION_MESSAGE)
        }

        /** After a restart Android may block the wake service. Ask the user to tap to turn it on. */
        fun notifyRestartNeeded(c: Context) {
            notifyAlert(
                c,
                "Turn Hey Sona back on",
                "Tap to open Sona and turn the wake word back on after the restart."
            )
        }

        fun stop(c: Context) {
            running = false
            try {
                val intent = Intent(c, WakeService::class.java)
                c.stopService(intent)
            } catch (_: Exception) {
            }
        }

        /** Reloads the wake word service after a setting change such as stricter wake words. */
        fun reload(c: Context) {
            stop(c)
            if (!Prefs.wakeEnabled(c)) return
            // Let the old service finish onDestroy before the new one starts.
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                if (Prefs.wakeEnabled(c)) start(c)
            }, 400L)
        }
    }
}
