package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Test

class LocalPlanEndCallTest {

    @Test
    fun endCallPhrasesMatch() {
        for (phrase in listOf(
            "hang up", "hang up the call", "end the call", "end call",
            "reject the call", "hang up my WhatsApp call"
        )) {
            assertEquals(phrase, CommandKind.END_CALL, PhraseMatcher.match(phrase)?.kind)
        }
    }
}
