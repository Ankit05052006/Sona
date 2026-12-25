package com.sona.assistant

import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase 4 and 5: new tools are typed, checked and confirmed like the old ones. */
class MoreToolsTest {

    @After
    fun cleanUp() {
        PendingConfirm.clear()
        PendingCall.clear()
    }

    @Test
    fun newToolsAreRegisteredWithPermissionAndRisk() {
        val names = listOf(
            "add_calendar_event", "read_calendar", "media_control", "send_sms",
            "set_brightness", "read_notifications", "reply_notification",
            "save_routine", "run_routine", "list_routines", "delete_routine",
            "web_answer", "translate"
        )
        names.forEach { name ->
            val spec = ToolRegistry.find(name)
            assertNotNull("missing tool $name", spec)
            assertTrue(spec!!.permission.isNotBlank())
            assertTrue(spec.description.isNotBlank())
        }
        assertEquals(RiskLevel.HIGH, ToolRegistry.find("send_sms")!!.risk)
        assertEquals(RiskLevel.HIGH, ToolRegistry.find("reply_notification")!!.risk)
        assertEquals(RiskLevel.HIGH, ToolRegistry.find("delete_routine")!!.risk)
        assertEquals(RiskLevel.MEDIUM, ToolRegistry.find("add_calendar_event")!!.risk)
        assertEquals(RiskLevel.MEDIUM, ToolRegistry.find("set_brightness")!!.risk)
        assertEquals(RiskLevel.LOW, ToolRegistry.find("read_calendar")!!.risk)
        assertEquals(RiskLevel.LOW, ToolRegistry.find("media_control")!!.risk)
        assertEquals(RiskLevel.LOW, ToolRegistry.find("web_answer")!!.risk)
        assertEquals(RiskLevel.LOW, ToolRegistry.find("translate")!!.risk)
        // A routine can change settings, so it asks once before it runs.
        assertEquals(RiskLevel.MEDIUM, ToolRegistry.find("run_routine")!!.risk)
    }

    @Test
    fun customRoutineAsksBeforeItRuns() = runBlocking {
        val ctx = FakeContext()
        Prefs.setCustomRoutines(ctx, listOf(CustomRoutine("party mode", listOf("silent"))))
        val question = CommandRouter.handle(ctx, "party mode", "en-US")
        assertEquals("Run the routine party mode. Say yes or cancel.", question)
        assertNotNull(PendingConfirm.get())
        PendingConfirm.clear()
    }

    @Test
    fun newToolsAreValidated() {
        assertTrue(ToolRegistry.validate("send_sms", mapOf("contact" to "Mum", "message" to "Hi")) is ToolCheck.Ok)
        assertTrue(ToolRegistry.validate("send_sms", emptyMap()) is ToolCheck.Rejected)
        assertTrue(ToolRegistry.validate("media_control", mapOf("action" to "next")) is ToolCheck.Ok)
        assertTrue(ToolRegistry.validate("media_control", mapOf("action" to "rewind")) is ToolCheck.Rejected)
        assertTrue(ToolRegistry.validate("set_brightness", mapOf("level" to "60")) is ToolCheck.Ok)
        assertTrue(ToolRegistry.validate("read_calendar", emptyMap()) is ToolCheck.Ok)
        assertTrue(ToolRegistry.validate("open_camera", mapOf("mode" to "selfie")) is ToolCheck.Ok)
        assertTrue(ToolRegistry.validate("open_camera", mapOf("mode" to "panorama")) is ToolCheck.Rejected)
        assertTrue(ToolRegistry.validate("reply_notification", mapOf("contact" to "Mum")) is ToolCheck.Rejected)
        assertTrue(ToolRegistry.validate("web_answer", emptyMap()) is ToolCheck.Rejected)
        assertTrue(ToolRegistry.validate("translate", mapOf("text" to "hi", "language" to "Hindi")) is ToolCheck.Ok)
    }

    @Test
    fun newToolsAppearInSchemaAndQuestions() {
        val schema = ToolRegistry.jsonSchema()
        listOf("send_sms", "read_calendar", "media_control", "web_answer", "translate", "save_routine")
            .forEach { assertTrue(schema.contains("\"$it\"")) }
        val sms = ToolCall("send_sms", mapOf("contact" to "Mum", "message" to "I'm late"))
        val q = ToolRegistry.confirmQuestion(listOf(sms))
        assertTrue(q.contains("text message"))
        assertTrue(q.contains("I'm late"))
        assertTrue(q.endsWith("Say yes or cancel."))
        assertTrue(ToolRegistry.describe(ToolCall("media_control", mapOf("action" to "next")))
            .contains("next track"))
        assertTrue(ToolRegistry.describe(ToolCall("open_camera", mapOf("mode" to "selfie")))
            .contains("selfie"))
    }

    @Test
    fun localPlanMapsNewLocalCommands() {
        val sms = LocalPlan.callFor("send sms to Mum I'm late")
        assertEquals("send_sms", sms!!.name)
        assertEquals("Mum", sms.args["contact"])
        assertEquals("I'm late", sms.args["message"])

        val brightness = LocalPlan.callFor("set brightness to 60%")
        assertEquals("set_brightness", brightness!!.name)
        assertEquals("60", brightness.args["level"])

        val camera = LocalPlan.callFor("take a selfie")
        assertEquals("open_camera", camera!!.name)
        assertEquals("selfie", camera.args["mode"])

        val calendar = LocalPlan.callFor("add event dentist tomorrow at 5 pm")
        assertEquals("add_calendar_event", calendar!!.name)
        assertEquals("Dentist", calendar.args["title"])
        assertNotNull(CalendarPlan.parseWhen(calendar.args["when"].orEmpty()))
    }

    @Test
    fun smsConfirmQuestionNamesTheContact() {
        val step = PlannedStep.Contact(PendingKind.SMS, "Mum", "98765", "I'm late")
        assertEquals(
            "Open a text message to Mum with this text typed in: I'm late. Say yes or cancel.",
            PlanText.confirmQuestion(listOf(step))
        )
        val plain = PlannedStep.Contact(PendingKind.SMS, "Mum", "98765")
        assertEquals("Open a text message to Mum. Say yes or cancel.", PlanText.confirmQuestion(listOf(plain)))
    }

    @Test
    fun stillNoPaymentTool() {
        ToolRegistry.names().forEach { name ->
            assertFalse(name.contains("pay"))
            assertFalse(name.contains("transfer"))
            assertFalse(name.contains("bank"))
        }
    }
}
