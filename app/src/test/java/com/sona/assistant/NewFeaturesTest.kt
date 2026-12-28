package com.sona.assistant

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NewFeaturesTest {

    @Test
    fun aiErrorsAreClearAndSafe() {
        assertTrue(AiErrorText.friendly("UnknownHostException: Unable to resolve host").contains("No internet"))
        assertTrue(AiErrorText.friendly("Error 429. quota").contains("busy"))
        assertTrue(AiErrorText.friendly("Error 401. unauthorized").contains("refused"))
        assertTrue(AiErrorText.friendly("Error 404. model not found").contains("could not find"))
        assertTrue(AiErrorText.friendly("Error 404. modelnotopen").contains("not ready"))
        assertTrue(AiErrorText.friendly("Error 404. model not open").contains("not ready"))
        assertTrue(AiErrorText.friendly("has not activated the model").contains("not ready"))
        assertTrue(AiErrorText.friendly("model does not exist").contains("could not find"))
        assertTrue(AiErrorText.friendly("invalid name").contains("could not find"))
        assertTrue(AiErrorText.friendly("invalid model").contains("could not find"))
        for (raw in listOf("Error 401. unauthorized", "modelnotopen", "model not found", "weird failure")) {
            val text = AiErrorText.friendly(raw)
            assertFalse(text.contains("Gemini", ignoreCase = true))
            assertFalse(text.contains("BytePlus", ignoreCase = true))
            assertFalse(text.contains("key", ignoreCase = true))
            assertFalse(text.contains("Settings", ignoreCase = true))
        }
        val generic = AiErrorText.friendly("weird failure")
        assertTrue(generic.contains("not working"))
        assertTrue(generic.contains("help"))
        assertFalse(generic.contains("weird failure"))
    }

    @Test
    fun offlineRepliesWork() {
        assertEquals("Hello. How can I help?", OfflineReplies.answer("namaste"))
        assertEquals("You are welcome.", OfflineReplies.answer("shukriya"))
        assertNull(OfflineReplies.answer("what is the capital of France"))
    }

    @Test
    fun replyTextRemovesBracketsAndMarkdown() {
        assertEquals("Delhi is the capital of India.", ReplyText.clean("**Delhi** is the capital of India."))
        assertEquals("The answer is 4.", ReplyText.clean("The answer is [4]."))
        assertEquals("The word sona works.", ReplyText.clean("The word `sona` works."))
        assertEquals("No brackets left.", ReplyText.clean("No {brackets} [left]."))
    }

    @Test
    fun mixedHindiEnglishCommandsBecomeEnglish() {
        assertEquals("call Ritam", MixedLanguage.normalize("call karo Ritam"))
        assertEquals("call Ritam", MixedLanguage.normalize("Ritam ko phone karo"))
        assertEquals("open gallery", MixedLanguage.normalize("गैलरी खोलो"))
        assertEquals("open camera", MixedLanguage.normalize("ক্যামেরা খোলো"))
        assertEquals("open gallery", MixedLanguage.normalize("গ্যালারি খোলো"))
        assertEquals("what time is it", MixedLanguage.normalize("kitne baje hain?"))
        assertEquals("weather", MixedLanguage.normalize("aaj ka mausam"))
        assertEquals("battery", MixedLanguage.normalize("battery kitni hai"))
        assertEquals("flashlight on", MixedLanguage.normalize("torch chalu karo"))
        assertEquals("volume down", MixedLanguage.normalize("volume kam karo"))
        assertEquals("set an alarm for 7 am", MixedLanguage.normalize("alarm laga do 7 am"))
        assertEquals("open camera", MixedLanguage.normalize("selfie kheencho"))
        assertEquals("play Tum Hi Ho", MixedLanguage.normalize("gaana bajao Tum Hi Ho"))
        assertEquals("what can you do", MixedLanguage.normalize("kya kar sakte ho"))
        assertNull(MixedLanguage.normalize("what is the capital of France"))
    }

    @Test
    fun correctionAliasesParseAndApply() {
        assertEquals("Reetam" to "Ritam", Corrections.parseRemember("remember Reetam as Ritam"))
        assertEquals("Bobby" to "Ritam Das", Corrections.parseRemember("remember Bobby means Ritam Das"))
        assertNull(Corrections.parseRemember("remember that my brother is Ritam"))
        assertNull(Corrections.parseRemember("remember Ritam is my friend"))
        assertNull(Corrections.parseRemember("Ritam is my friend"))
        val aliases = mapOf("ritam" to "Ritam", "boby" to "Ritam Das")
        assertEquals("Ritam", Corrections.applyAlias("Reetam", aliases))
        assertEquals("Ritam Das", Corrections.applyAlias("Bobby", aliases))
        assertEquals("Sara", Corrections.applyAlias("Sara", aliases))
        val back = Corrections.decodeAliases(Corrections.encodeAliases(aliases))
        assertEquals(aliases, back)
        assertTrue(Corrections.decodeAliases("bad data").isEmpty())
    }

    @Test
    fun sentenceStreamSpeaksEarly() {
        val s = SentenceStream()
        assertTrue(s.feed("The weather is").isEmpty())
        val first = s.feed(" warm today. Tomorrow it may rain.")
        assertEquals(listOf("The weather is warm today.", "Tomorrow it may rain."), first)
        assertTrue(s.flush().isEmpty())
        val s2 = SentenceStream()
        assertTrue(s2.feed("It is 3.5 degrees").isEmpty())
        assertEquals("It is 3.5 degrees", s2.flush())
    }

    @Test
    fun shortFollowUpWindowAndTopicExpansion() {
        assertTrue(FollowUpWindow.within(1_000L, 61_000L))
        assertFalse(FollowUpWindow.within(1_000L, 1_000L + FollowUpWindow.WINDOW_MS + 1L))
        assertFalse(FollowUpWindow.within(0L, 61_000L))
        val turns = listOf(MemoryTurn(false, "what is the weather today"))
        assertEquals("what is the weather tomorrow", FollowUpResolver.expandFollowUp("what about tomorrow?", turns))
        val city = listOf(MemoryTurn(false, "weather in Delhi"))
        assertEquals("weather in Mumbai", FollowUpResolver.expandFollowUp("what about Mumbai?", city))
    }

    @Test
    fun reminderRulesRescheduleLateReminders() {
        val now = 1_000_000L
        assertEquals(now + 2000L, ReminderRules.alarmTime(now - 5000L, now))
        assertEquals(now + 60_000L, ReminderRules.alarmTime(now + 60_000L, now))
        assertTrue(ReminderRules.isOverdue(now - 120_000L, now))
        assertFalse(ReminderRules.isOverdue(now, now))
    }

    @Test
    fun favouritesAddCleanAndLimit() {
        var list = emptyList<String>()
        list = Favourites.add(list, "ritam")
        assertEquals(listOf("Ritam"), list)
        list = Favourites.add(list, "RITAM")
        assertEquals(1, list.size)
        repeat(10) { i -> list = Favourites.add(list, "Person $i") }
        assertEquals(Favourites.MAX, list.size)
        list = Favourites.remove(list, "ritam")
        assertFalse(list.any { it == "Ritam" })
    }

    @Test
    fun wakeTuningGetsStrictAfterTwoWrongWakes() {
        assertTrue(WakeTuning.isWrongWake("wrong wake"))
        assertTrue(WakeTuning.isWrongWake("Sona, wrong wake!"))
        assertFalse(WakeTuning.isWrongWake("call Ritam"))
        assertFalse(WakeTuning.nextStrict(1, false))
        assertTrue(WakeTuning.nextStrict(2, false))
        assertTrue(WakeTuning.nextStrict(0, true))
    }

    @Test
    fun offlineSpeechRetriesOnlyAfterNetworkError() {
        val net = android.speech.SpeechRecognizer.ERROR_NETWORK
        val noMatch = android.speech.SpeechRecognizer.ERROR_NO_MATCH
        assertTrue(OfflineSpeech.shouldRetryOnDevice(net, false, 34, true))
        assertFalse(OfflineSpeech.shouldRetryOnDevice(net, false, 32, true))
        assertFalse(OfflineSpeech.shouldRetryOnDevice(net, true, 34, true))
        assertFalse(OfflineSpeech.shouldRetryOnDevice(net, false, 34, false))
        assertFalse(OfflineSpeech.shouldRetryOnDevice(noMatch, false, 34, true))
    }

    @Test
    fun backupRoundTripKeepsDataButNotKeys() {
        val data = BackupData(
            settings = mapOf("language" to "hi-IN", "api_key_gemini" to "secret"),
            notes = listOf("buy milk", "call home"),
            expenses = listOf(250.0 to "lunch"),
            facts = mapOf("brother" to "Ritam"),
            aliases = mapOf("reetam" to "Ritam"),
            favourites = listOf("Ritam"),
            skills = listOf(CustomSkill("open bank", "com.bank")),
            reminders = listOf(BackupReminder(2_000_000L, "take medicine"))
        )
        val text = BackupCodec.encode(data)
        assertFalse(text.contains("secret"))
        val back = BackupCodec.decode(text)
        assertNotNull(back)
        back!!
        assertEquals("hi-IN", back.settings["language"])
        assertNull(back.settings["api_key_gemini"])
        assertEquals(data.notes, back.notes)
        assertEquals(data.expenses, back.expenses)
        assertEquals(data.facts, back.facts)
        assertEquals(data.aliases, back.aliases)
        assertEquals(data.favourites, back.favourites)
        assertEquals(data.skills, back.skills)
        assertEquals(data.reminders, back.reminders)
        assertNull(BackupCodec.decode("not a backup"))
        assertTrue(BackupCodec.open("not a backup") is BackupOpen.BadFile)
    }

    @Test
    fun streamingParserAssemblesTextAndToolChunks() {
        assertNull(SseParser.dataPayload(": keep-alive"))
        assertNull(SseParser.dataPayload(""))
        assertNull(SseParser.dataPayload("data: [DONE]"))
        assertEquals("{\"a\":1}", SseParser.dataPayload("data: {\"a\":1}"))

        val a = StreamAssembler()
        a.add(StreamDelta(content = "Hello "))
        a.add(StreamDelta(content = "world"))
        a.add(StreamDelta(toolIndex = 1, toolName = "send_sms", toolArguments = "{\"contact\":"))
        a.add(StreamDelta(toolIndex = 0, toolName = "call_contact", toolArguments = "{\"contact\":\"Ritam\"}"))
        a.add(StreamDelta(toolIndex = 1, toolArguments = "\"Ritam\"}"))
        assertEquals("Hello world", a.contentText())
        val calls = a.toolCalls()
        assertEquals(listOf("call_contact", "send_sms"), calls.map { it.name })
        assertEquals("{\"contact\":\"Ritam\"}", calls[0].arguments)
        assertEquals("{\"contact\":\"Ritam\"}", calls[1].arguments)
    }

    @Test
    fun restoreRulesKeepOnlyFutureRemindersAndKnownProviders() {
        val data = BackupData(
            settings = mapOf("language" to "hi-IN", "api_key_gemini" to "secret"),
            reminders = listOf(
                BackupReminder(1_000L, "past"),
                BackupReminder(1_001L, "boundary"),
                BackupReminder(1_002L, "future")
            )
        )
        val plan = BackupRules.planRestore(data, nowMillis = 1_001L, validProviders = setOf("gemini", "byteplus"))
        assertEquals(listOf(1_002L), plan.reminders.map { it.atMillis })
        assertEquals(2, plan.skippedOld)
        assertNull(BackupRules.safeSettings(data.settings)["api_key_gemini"])
        assertEquals("hi-IN", BackupRules.safeSettings(data.settings)["language"])
        assertEquals("gemini", BackupRules.providerOrNull("gemini", setOf("gemini", "byteplus")))
        assertNull(BackupRules.providerOrNull("bad", setOf("gemini", "byteplus")))
    }

    @Test
    fun lockedBackupNeedsTheRightPassword() {
        val data = BackupData(
            notes = listOf("buy milk"),
            reminders = listOf(BackupReminder(2_000_000L, "take medicine"))
        )
        val locked = BackupCodec.encodeLocked(data, "correct horse")
        assertTrue(locked.startsWith(BackupCodec.LOCKED_HEADER))
        assertFalse(locked.contains("buy milk"))
        assertFalse(locked.contains("take medicine"))
        assertNull(BackupCodec.decode(locked))
        assertTrue(BackupCodec.open(locked, null) is BackupOpen.NeedPassword)
        assertTrue(BackupCodec.open(locked, "") is BackupOpen.NeedPassword)
        assertTrue(BackupCodec.open(locked, "wrong password") is BackupOpen.WrongPassword)
        val ok = BackupCodec.open(locked, "correct horse")
        assertTrue(ok is BackupOpen.Ok)
        val back = (ok as BackupOpen.Ok).data
        assertEquals(data.notes, back.notes)
        assertEquals(data.reminders, back.reminders)
        // Changing one character of the locked file must not open it.
        val tampered = locked.dropLast(2) + (if (locked.endsWith("AA")) "BB" else "AA")
        assertTrue(BackupCodec.open(tampered, "correct horse") is BackupOpen.WrongPassword)
    }
}
