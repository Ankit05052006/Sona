package com.sona.assistant

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import java.util.Locale

/**
 * Speaks Sona's answers.
 * The engine starts in the background, so speak() waits a moment for it before it gives up.
 * The callback gets true when the words were spoken, false when the phone has no voice.
 * Sona takes audio focus while it speaks, stops when focus goes away, and uses a headset when one is on.
 */
object SpeechOut {
    private const val TAG = "SonaSpeechOut"
    private var tts: TextToSpeech? = null
    private var ready = false
    private var appContext: Context? = null
    /** The voice from Settings, used when no answer language is given. */
    private var baseLocale: Locale = Locale.US
    private var locale: Locale = Locale.US
    private var onFinish: ((Boolean) -> Unit)? = null
    private val main = Handler(Looper.getMainLooper())
    /** Each spoken answer gets a new number. Old retries and old callbacks are ignored. */
    private var speakToken = 0
    /** The utterance that is speaking now. Old engine callbacks carry an old id and are ignored. */
    private var activeId: String? = null
    private var focusRequest: AudioFocusRequest? = null
    private var hasFocus = false
    private var routeHeld = false
    /** Streaming speech: sentences are queued while the model is still writing. */
    private val streamIds = mutableSetOf<String>()
    private var streamActive = false
    private var streamSeq = 0
    private var streamOnFinish: ((Boolean) -> Unit)? = null

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        if (change == AudioManager.AUDIOFOCUS_LOSS || change == AudioManager.AUDIOFOCUS_LOSS_TRANSIENT) {
            main.post { stop() }
        }
    }

    fun init(context: Context) {
        if (tts != null) return
        appContext = context.applicationContext
        locale = Locale.forLanguageTag(Prefs.language(context))
        baseLocale = locale
        tts = TextToSpeech(context.applicationContext) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (!ready) return@TextToSpeech
            applyLocale()
            val engine = tts ?: return@TextToSpeech
            engine.setPitch(0.92f)
            engine.setSpeechRate(0.98f)
            engine.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) = done(utteranceId, true)
                override fun onStop(utteranceId: String?, interrupted: Boolean) = done(utteranceId, false)

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) = done(utteranceId, false)
                override fun onError(utteranceId: String?, errorCode: Int) = done(utteranceId, false)
            })
        }
    }

    fun isReady(): Boolean = ready

    /** True when the phone's voice engine can speak this language right now. */
    fun hasVoice(tag: String): Boolean {
        val engine = tts ?: return false
        if (!ready) return false
        val loc = Locale.forLanguageTag(tag)
        if (available(engine, loc)) return true
        return loc.language.isNotBlank() && available(engine, Locale(loc.language))
    }

    private fun available(engine: TextToSpeech, loc: Locale): Boolean =
        try {
            engine.isLanguageAvailable(loc) >= TextToSpeech.LANG_AVAILABLE
        } catch (e: Exception) {
            false
        }

    /** The default voice from Settings. Falls back to English when the phone has no voice for it. */
    fun setLanguage(tag: String) {
        baseLocale = Locale.forLanguageTag(tag)
        locale = baseLocale
        if (ready) applyLocale()
    }

    private fun applyLocale() {
        val engine = tts ?: return
        val tag = locale.language
        val pick = when {
            available(engine, locale) -> locale
            tag.isNotBlank() && available(engine, Locale(tag)) -> Locale(tag)
            available(engine, Locale.forLanguageTag("en-IN")) -> Locale.forLanguageTag("en-IN")
            else -> Locale.US
        }
        engine.language = pick
    }

    /** Speaks with the default voice from Settings. */
    fun speak(text: String, onFinish: (Boolean) -> Unit) {
        locale = baseLocale
        if (ready) applyLocale()
        startSpeak(text, onFinish)
    }

    /** Speaks one answer in the language of the question. Uses English when that voice is missing. */
    fun speak(text: String, languageTag: String, onFinish: (Boolean) -> Unit) {
        locale = Locale.forLanguageTag(languageTag)
        // applyLocale() falls back to English when the voice is missing.
        if (ready) applyLocale()
        startSpeak(text, onFinish)
    }

    private fun startSpeak(text: String, onFinish: (Boolean) -> Unit) {
        this.onFinish = onFinish
        val token = ++speakToken
        val c = appContext
        if (c != null) {
            if (!requestFocus(c)) {
                // Another app holds audio focus, for example a phone call. Do not talk over it.
                finish(false)
                return
            }
            // Keep the route that an older answer may still hold, so it is released once.
            if (!routeHeld) {
                AudioRoute.start(c)
                routeHeld = true
            }
        }
        attempt(text, triesLeft = 4, token = token)
    }

    private fun requestFocus(c: Context): Boolean {
        if (hasFocus) return true
        val am = try {
            c.getSystemService(AudioManager::class.java)
        } catch (e: Exception) {
            null
        }
        if (am == null) return true
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANT)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_EXCLUSIVE)
            .setAudioAttributes(attrs)
            .setAcceptsDelayedFocusGain(false)
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener(focusListener)
            .build()
        return try {
            val result = am.requestAudioFocus(request)
            hasFocus = result == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            if (hasFocus) focusRequest = request
            hasFocus
        } catch (e: Exception) {
            Log.w(TAG, "audio focus request failed", e)
            true
        }
    }

    private fun releaseAudio() {
        val c = appContext
        if (c != null) {
            if (hasFocus) {
                try {
                    val am = c.getSystemService(AudioManager::class.java)
                    val request = focusRequest
                    if (am != null && request != null) am.abandonAudioFocusRequest(request)
                } catch (_: Exception) {
                }
            }
            if (routeHeld) AudioRoute.stop(c)
        }
        hasFocus = false
        focusRequest = null
        routeHeld = false
    }

    fun stop() {
        // Old delayed retries and old callbacks must not speak or finish after this.
        speakToken++
        activeId = null
        synchronized(this) {
            streamIds.clear()
            streamActive = false
            streamOnFinish = null
        }
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        finish(false)
    }

    /** Starts a streaming reply. Sentences can be added with [appendStream]. */
    fun beginStream(languageTag: String) {
        stop()
        locale = Locale.forLanguageTag(languageTag)
        if (ready) applyLocale()
        val token = ++speakToken
        synchronized(this) {
            streamIds.clear()
            streamActive = true
            streamSeq = 0
            streamOnFinish = null
        }
        val c = appContext ?: return
        if (!requestFocus(c)) {
            synchronized(this) { streamActive = false }
            return
        }
        if (!routeHeld) {
            AudioRoute.start(c)
            routeHeld = true
        }
        if (token != speakToken) return
    }

    /** Queues one sentence for speaking. False when streaming is off or the engine is not ready. */
    fun appendStream(text: String): Boolean {
        val clean = ReplyText.clean(text)
        if (clean.isBlank()) return false
        val id: String
        synchronized(this) {
            if (!streamActive) return false
            id = "sona-s-" + speakToken + "-" + (++streamSeq)
            streamIds.add(id)
        }
        val engine = tts ?: run { removeStreamId(id); return false }
        if (!ready) { removeStreamId(id); return false }
        val c = appContext
        val baseRate = c?.let { Prefs.speechRate(it) } ?: VoiceOptions.NORMAL
        val whisper = c?.let { Prefs.whisperMode(it) } ?: false
        val params = android.os.Bundle().apply {
            putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, VoiceOptions.volume(whisper))
        }
        main.post {
            if (!isStreamQueued(id)) return@post
            try {
                engine.setSpeechRate(VoiceOptions.effectiveRate(baseRate, whisper))
                engine.setPitch(VoiceOptions.effectivePitch(whisper))
            } catch (_: Exception) {
            }
            if (engine.speak(clean, TextToSpeech.QUEUE_ADD, params, id) != TextToSpeech.SUCCESS) {
                removeStreamId(id)
            }
        }
        return true
    }

    /** Marks the end of a streaming reply and calls back when the last sentence finishes. */
    fun endStream(onFinish: (Boolean) -> Unit) {
        synchronized(this) {
            streamOnFinish = onFinish
            if (streamIds.isEmpty()) {
                finishStreamNow(true)
            }
        }
    }

    /** Drops a streaming reply that was not used, for example after a model error. */
    fun cancelStream() {
        val had = synchronized(this) {
            val had = streamActive || streamIds.isNotEmpty()
            streamActive = false
            streamIds.clear()
            streamOnFinish = null
            had
        }
        if (!had) return
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
        activeId = null
        releaseAudio()
    }

    private fun removeStreamId(id: String) {
        val finishNow = synchronized(this) {
            streamIds.remove(id)
            // If every sentence failed after the reply ended, do not leave Sona in Speaking.
            streamIds.isEmpty() && streamOnFinish != null
        }
        if (finishNow) main.post { finishStreamNow(true) }
    }

    @Synchronized
    private fun isStreamQueued(id: String): Boolean = streamIds.contains(id)

    /** Called when the last queued sentence finishes. Must be called on the main thread. */
    @Synchronized
    private fun finishStreamNow(ok: Boolean) {
        val cb = streamOnFinish ?: return
        streamOnFinish = null
        streamActive = false
        streamIds.clear()
        releaseAudio()
        main.post { cb(ok) }
    }

    private fun attempt(text: String, triesLeft: Int, token: Int) {
        if (token != speakToken) return
        val engine = tts
        if (engine != null && ready) {
            val id = "sona-" + token + "-" + System.currentTimeMillis()
            activeId = id
            // Voice speed, pitch, and whisper volume from Settings.
            val c = appContext
            val baseRate = c?.let { Prefs.speechRate(it) } ?: VoiceOptions.NORMAL
            val whisper = c?.let { Prefs.whisperMode(it) } ?: false
            try {
                engine.setSpeechRate(VoiceOptions.effectiveRate(baseRate, whisper))
                engine.setPitch(VoiceOptions.effectivePitch(whisper))
            } catch (_: Exception) {
            }
            val params = android.os.Bundle().apply {
                putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME, VoiceOptions.volume(whisper))
            }
            val clean = ReplyText.clean(text)
            if (clean.isBlank()) {
                finish(true)
                return
            }
            if (engine.speak(clean, TextToSpeech.QUEUE_FLUSH, params, id) == TextToSpeech.SUCCESS) return
            finish(false)
            return
        }
        if (triesLeft <= 0) {
            finish(false)
            return
        }
        main.postDelayed({ attempt(text, triesLeft - 1, token) }, 400)
    }

    /** Ignore late callbacks from an old answer. */
    private fun done(utteranceId: String?, ok: Boolean) {
        if (utteranceId != null && isStreamQueued(utteranceId)) {
            val last = synchronized(this) {
                streamIds.remove(utteranceId)
                streamIds.isEmpty()
            }
            if (last) main.post { finishStreamNow(true) }
            return
        }
        if (utteranceId != null && utteranceId == activeId) finish(ok)
    }

    private fun finish(ok: Boolean) {
        val callback = onFinish ?: return
        onFinish = null
        activeId = null
        releaseAudio()
        main.post { callback(ok) }
    }
}
