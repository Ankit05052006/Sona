package com.sona.assistant

import android.speech.SpeechRecognizer

/** Speech input helpers: word hints, best-result choice and clear error reasons. */
object SpeechAssist {
    private val commandPhrases = listOf(
        "Hey Sona", "call", "dial", "open", "WhatsApp", "camera", "flashlight", "torch",
        "alarm", "timer", "reminder", "play", "pause", "resume", "next track",
        "previous track", "weather", "volume up", "volume down", "battery", "screenshot",
        "settings", "calendar", "notes", "calculator", "YouTube", "YouTube Music",
        "Google Maps", "Chrome", "Gmail", "Instagram", "Facebook", "Telegram", "Netflix",
        "Spotify", "JioSaavn", "Gaana", "Phone", "Messages", "Clock", "Contacts"
    )

    /** Words and app names that the recognizer should expect from Sona commands. */
    fun biasingPhrases(): ArrayList<String> = ArrayList(commandPhrases)

    /** Chooses the result with the highest confidence. Uses the first result when scores are missing. */
    fun pickResult(candidates: List<String>?, scores: List<Float>?): String {
        val clean = candidates.orEmpty().map { it.trim() }
        val firstIndex = clean.indexOfFirst { it.isNotEmpty() }
        if (firstIndex < 0) return ""
        if (scores == null || scores.size != clean.size) return clean[firstIndex]
        var bestIndex = firstIndex
        for (i in clean.indices) {
            if (clean[i].isNotEmpty() && scores[i] > scores[bestIndex]) bestIndex = i
        }
        return clean[bestIndex]
    }

    /** One clear reason for each speech error, so different faults do not show the same line. */
    fun speechErrorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK ->
            "I could not reach the speech service because there is no internet. Connect and try again, or turn on offline speech in Settings."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "The speech service took too long to answer. Check your internet connection and try again."
        SpeechRecognizer.ERROR_AUDIO ->
            "The microphone had an audio fault. Another app may be using the microphone. Close other apps that use it and try again."
        SpeechRecognizer.ERROR_SERVER ->
            "The speech service had a server problem. Try again in a moment."
        SpeechRecognizer.ERROR_CLIENT ->
            "The speech service app had a problem. Update or reopen the speech service and try again."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "I did not hear any words. Move closer to the microphone and try again."
        SpeechRecognizer.ERROR_NO_MATCH ->
            "I heard you, but the speech service could not match your words. Please say it again clearly."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "Another app is using the speech service right now. Close it and try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "I cannot use the microphone because the microphone permission is off. Turn it on in Settings."
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ->
            "The speech service is getting too many requests. Wait a few seconds and try again."
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
            "The connection to the speech service broke during listening. Try again."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "This phone's speech service does not support the chosen language. Pick another language or type below."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "This phone's speech service does not have the chosen language installed. Install it or pick another language."
        else -> "The speech service stopped with error code $error. Please try again or type below."
    }
}
