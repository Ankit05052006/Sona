package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickCheckTest {

    @Test
    fun permissionsListOnlyMissingNames() {
        val checks = listOf("Microphone" to true, "Camera" to false, "Contacts" to false)
        assertEquals(listOf("Camera", "Contacts"), QuickCheckRules.missingPermissionLabels(checks))
        assertTrue(QuickCheckRules.missingPermissionLabels(listOf("Microphone" to true)).isEmpty())
    }

    @Test
    fun keyCheckNeedsKeyWorksReply() {
        assertTrue(QuickCheckRules.keyWorks("Key works (Google Gemini (free tier)). The model said: ready"))
        assertFalse(QuickCheckRules.keyWorks("Failed. Error 401"))
        assertFalse(QuickCheckRules.keyWorks("No model key set. Add it in Settings."))
    }
}
