package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechAssistTest {

    @Test
    fun eachSpeechErrorGetsItsOwnReason() {
        val errors = listOf(
            android.speech.SpeechRecognizer.ERROR_NO_MATCH,
            android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            android.speech.SpeechRecognizer.ERROR_NETWORK,
            android.speech.SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
            android.speech.SpeechRecognizer.ERROR_AUDIO,
            android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            android.speech.SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
            android.speech.SpeechRecognizer.ERROR_SERVER,
            android.speech.SpeechRecognizer.ERROR_CLIENT,
            android.speech.SpeechRecognizer.ERROR_TOO_MANY_REQUESTS,
            android.speech.SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
            android.speech.SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE,
            999
        ).map { SpeechAssist.speechErrorText(it) }
        assertEquals(errors.size, errors.toSet().size)
        assertTrue(errors.last().contains("stopped"))
    }

    @Test
    fun aiAndFaultErrorsGiveDifferentReasons() {
        val timeout = AiErrorText.friendly("java.net.SocketTimeoutException: timed out")
        val server = AiErrorText.friendly("Error 503. Service unavailable")
        val noNet = AiErrorText.friendly("UnknownHostException: Unable to resolve host")
        assertTrue(timeout.contains("too long"))
        assertTrue(server.contains("not working"))
        assertTrue(noNet.contains("No internet"))
        assertEquals(3, setOf(timeout, server, noNet).size)
        assertTrue(FaultText.actionFailed("open the camera", SecurityException()).contains("permission"))
        assertTrue(FaultText.actionFailed("open the camera", IllegalStateException("Camera is busy")).contains("Camera is busy"))
    }
}
