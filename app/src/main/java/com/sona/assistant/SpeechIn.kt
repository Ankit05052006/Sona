package com.sona.assistant

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import android.Manifest
import android.os.Build

/** Turns the microphone into text with the Android speech recognizer. */
class SpeechIn(
    private val context: Context,
    private val onPartial: (String) -> Unit,
    private val onFinal: (String) -> Unit,
    private val onError: (String) -> Unit,
) {
    private var recognizer: SpeechRecognizer? = null
    private var running = false
    /** Each start() gets a new number. Old engines cannot send callbacks. */
    private var session = 0
    /** True while this listener asked for the Bluetooth headset route. */
    private var routeHeld = false
    /** True after a network error already tried the phone's own offline speech model. */
    private var triedOnDevice = false

    fun start() {
        if (running) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            onError("I need the microphone permission to hear you.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("This phone has no speech service. Type your words below.")
            return
        }
        triedOnDevice = false
        startEngine(onDevice = false)
    }

    private fun onDeviceAvailable(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            try {
                SpeechRecognizer.isOnDeviceRecognitionAvailable(context)
            } catch (_: Exception) {
                false
            }
        } else false

    private fun startEngine(onDevice: Boolean) {
        destroyEngine()
        val mySession = ++session
        val useOnDevice = onDevice && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
        val engine = try {
            if (useOnDevice) SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
            else SpeechRecognizer.createSpeechRecognizer(context)
        } catch (e: Exception) {
            if (useOnDevice) SpeechRecognizer.createSpeechRecognizer(context) else throw e
        }
        recognizer = engine
        engine.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onError(error: Int) {
                if (mySession != session) return
                if (OfflineSpeech.shouldRetryOnDevice(error, triedOnDevice, Build.VERSION.SDK_INT, onDeviceAvailable())) {
                    triedOnDevice = true
                    releaseRoute()
                    destroyEngine()
                    startEngine(onDevice = true)
                    return
                }
                running = false
                releaseRoute()
                destroyEngine()
                onError(SpeechAssist.speechErrorText(error))
                Sona.stopListening()
            }

            override fun onResults(results: Bundle?) {
                if (mySession != session) return
                running = false
                releaseRoute()
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull()?.trim().orEmpty()
                destroyEngine()
                if (text.isEmpty()) onError("The speech service finished, but it returned no words. Please try speaking again.") else onFinal(text)
                Sona.stopListening()
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (mySession != session) return
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull()?.trim().orEmpty()
                if (text.isNotEmpty()) onPartial(text)
            }

        })

        val selectedLanguage = Prefs.language(context)
        // English, Hindi and Bengali are the three main languages. The selected one comes first,
        // so the recognizer starts there and can switch to the other two when the user changes language.
        val mainLanguages = listOf("en-IN", "hi-IN", "bn-IN", "en-US")
        val preferred = ArrayList<String>()
        preferred.add(selectedLanguage)
        mainLanguages.forEach { if (it !in preferred) preferred.add(it) }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, selectedLanguage)
            putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, context.packageName)
            // Let the recognizer switch between the preferred languages while listening.
            putExtra("android.speech.extra.LANGUAGE_SWITCH_ALLOWED", true)
            putExtra("android.speech.extra.LANGUAGE_SWITCH_MAX_DELAY", 1500)
            // Android 13+ can pick the spoken language itself from this preferred list.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, preferred)
                putExtra(RecognizerIntent.EXTRA_ONLY_RETURN_LANGUAGE_PREFERENCE, false)
                // Tell the recognizer which commands and app names to expect.
                putStringArrayListExtra(
                    RecognizerIntent.EXTRA_BIASING_STRINGS,
                    SpeechAssist.biasingPhrases()
                )
            }
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            // Finish listening fast when the user stops talking.
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 600L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 350L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 800L)
            if (useOnDevice || Prefs.preferOfflineSpeech(context)) {
                putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            }
        }
        running = true
        // Use the Bluetooth headset microphone when one is connected.
        AudioRoute.start(context)
        routeHeld = true
        try {
            engine.startListening(intent)
        } catch (e: Exception) {
            running = false
            releaseRoute()
            destroyEngine()
            onError("I could not start the microphone because the speech service did not start. Close other apps that use the microphone and try again.")
        }
    }

    fun stop() {
        running = false
        releaseRoute()
        // Ignores any callback from the engine we are closing.
        destroyEngine()
    }

    fun destroy() {
        running = false
        releaseRoute()
        destroyEngine()
    }

    private fun releaseRoute() {
        if (!routeHeld) return
        routeHeld = false
        AudioRoute.stop(context)
    }

    private fun destroyEngine() {
        session++
        try {
            recognizer?.cancel()
            recognizer?.destroy()
        } catch (_: Exception) {
        }
        recognizer = null
    }
}
