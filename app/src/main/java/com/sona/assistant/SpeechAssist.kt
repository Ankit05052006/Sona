package com.sona.assistant

import android.speech.SpeechRecognizer

/** Speech input helpers: word hints and clear error reasons. */
object SpeechAssist {
    private val commandPhrases = listOf(
        "Hey Sona", "call", "dial", "open", "WhatsApp", "camera", "gallery", "flashlight", "torch",
        "alarm", "timer", "reminder", "play", "pause", "resume", "next track",
        "previous track", "weather", "volume up", "volume down", "battery", "screenshot",
        "settings", "calendar", "notes", "calculator", "YouTube", "YouTube Music",
        "Google Maps", "Chrome", "Gmail", "Instagram", "Facebook", "Telegram", "Netflix",
        "Spotify", "JioSaavn", "Gaana", "Phone", "Messages", "Clock", "Contacts"
    )

    /** Words and app names that the recognizer should expect from Sona commands. */
    fun biasingPhrases(): ArrayList<String> = ArrayList(commandPhrases)

    /** One clear reason for each speech error, so different faults do not show the same line. */
    fun speechErrorText(error: Int): String = when (error) {
        SpeechRecognizer.ERROR_NETWORK ->
            "No internet. Connect and try again, or turn on Prefer offline speech in Settings."
        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
            "Speech took too long to answer. Check your internet connection and try again."
        SpeechRecognizer.ERROR_AUDIO ->
            "The microphone could not record. Another app may be using it. Close other apps and try again."
        SpeechRecognizer.ERROR_SERVER ->
            "Speech is not working right now. Try again in a moment."
        SpeechRecognizer.ERROR_CLIENT ->
            "Speech stopped with a problem. Close and open Sona again, then try."
        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
            "I did not hear any words. Move closer to the microphone and try again."
        SpeechRecognizer.ERROR_NO_MATCH ->
            "I heard you, but could not match your words. Please say it again clearly."
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
            "Another app is using speech right now. Close it and try again."
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
            "Microphone permission is off. Turn it on in Settings."
        SpeechRecognizer.ERROR_TOO_MANY_REQUESTS ->
            "Speech is busy right now. Wait a few seconds and try again."
        SpeechRecognizer.ERROR_SERVER_DISCONNECTED ->
            "The speech connection broke during listening. Try again."
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED ->
            "This phone does not support speech in the chosen language. Pick another language or type below."
        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
            "This phone does not have speech in the chosen language. Install it or pick another language."
        else -> "Speech stopped. Please try again or type below."
    }
}
