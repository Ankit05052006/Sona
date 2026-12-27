package com.sona.assistant

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Runs the agent steps after the local rules: several steps in one request,
 * model tool calls, validation, and the yes or cancel gate for risky actions.
 * Calls and messages ask once, after the contact is chosen.
 */
object Agent {
    private const val TAG = "SonaAgent"

    /** Local rules first. Handles a multi-step sentence when every step is local. */
    suspend fun runLocalSteps(c: Context, steps: List<String>, lang: String?): String? {
        if (PendingConfirm.isWaiting()) return null
        val calls = LocalPlan.planSteps(steps) ?: return null
        return planAndRun(c, calls, emptyList(), lang)
    }

    /** One model call: runs valid tool calls, or returns the model's plain answer. */
    data class ModelResult(val text: String, val fromTools: Boolean = false)

    suspend fun askWithTools(
        c: Context,
        question: String,
        lang: String?,
        onSentence: ((String) -> Unit)? = null
    ): String = askWithToolsResult(c, question, lang, onSentence).text

    /** Same as [askWithTools], and says whether the reply came from a tool action. */
    
    suspend fun askWithToolsResult(
        c: Context,
        question: String,
        lang: String?,
        onSentence: ((String) -> Unit)? = null
    ): ModelResult {
        return when (val turn = Llm.turn(c, question, lang, withTools = true, onSentence = onSentence)) {
            is ModelTurn.Answer -> ModelResult(turn.text)
            is ModelTurn.Problem -> ModelResult(OfflineReplies.answer(question) ?: turn.message)
            is ModelTurn.Calls -> {
                val checked = validateRaw(turn.calls)
                val calls = checked.first
                if (calls == null || calls.isEmpty()) {
                    ModelResult(checked.second ?: "I did not get an answer.")
                } else {
                    ModelResult(planAndRun(c, calls, emptyList(), lang), fromTools = true)
                }
            }
            else -> ModelResult("I could not get an answer.")
        }
    }


    /** The user picked a contact from the choices. Calls dial at once; messages confirm once. */
    suspend fun continueAfterChoice(
        c: Context,
        choice: PendingChoice,
        chosen: ContactOption,
        lang: String?
    ): String {
        // Learn from the user's pick: the spoken name now points to this contact.
        if (choice.query.isNotBlank()) Prefs.addContactAlias(c, choice.query, chosen.name)
        val planned = ArrayList<PlannedStep>()
        planned.addAll(choice.before)
        planned.add(PlannedStep.Contact(choice.kind, chosen.name, chosen.number, choice.text))
        return planAndRun(c, choice.after, planned, lang)
    }

    /** Runs a list of validated-looking tool calls through the same safety gate. */
    suspend fun runCalls(c: Context, calls: List<ToolCall>, lang: String?): String {
        val checked = ArrayList<ToolCall>()
        for (call in calls) {
            when (val check = ToolRegistry.validate(call.name, call.args)) {
                is ToolCheck.Ok -> checked.add(check.call)
                is ToolCheck.Rejected -> return "I cannot do that. " + check.reason
            }
        }
        return planAndRun(c, checked, emptyList(), lang)
    }

    /** Finds each contact first, so the one yes question can name the chosen contact. */
    private suspend fun planAndRun(
        c: Context,
        calls: List<ToolCall>,
        done: List<PlannedStep>,
        lang: String?
    ): String {
        val planned = done.toMutableList()
        for (i in calls.indices) {
            val call = calls[i]
            val rest = calls.drop(i + 1)
            when (call.name) {
                "call_contact" -> {
                    val r = Actions.resolveContact(
                        c, call.args["contact"].orEmpty(), PendingKind.CALL, "", lang
                    )
                    when (r) {
                        is ContactResolution.Found ->
                            planned.add(PlannedStep.Contact(PendingKind.CALL, r.name, r.number))
                        is ContactResolution.Asked -> {
                            PendingCall.set(
                                r.options, r.kind, r.text, lang,
                                before = planned.toList(), after = rest
                            )
                            return r.reply
                        }
                        is ContactResolution.Failed -> return r.reply
                    }
                }
                "message_whatsapp", "send_sms" -> {
                    val text = call.args["message"].orEmpty()
                    val kind = if (call.name == "send_sms") PendingKind.SMS else PendingKind.WHATSAPP_CHAT
                    val r = Actions.resolveContact(c, call.args["contact"].orEmpty(), kind, text, lang)
                    when (r) {
                        is ContactResolution.Found ->
                            planned.add(PlannedStep.Contact(kind, r.name, r.number, text))
                        is ContactResolution.Asked -> {
                            PendingCall.set(
                                r.options, r.kind, r.text, lang,
                                before = planned.toList(), after = rest
                            )
                            return r.reply
                        }
                        is ContactResolution.Failed -> return r.reply
                    }
                }
                else -> {
                    // Local-only mode blocks notification tools before any question or read.
                    if (call.name == "read_notifications" && Prefs.localOnly(c)) {
                        return NotifyRules.LOCAL_ONLY_READ
                    }
                    if (call.name == "reply_notification" && Prefs.localOnly(c)) {
                        return NotifyRules.LOCAL_ONLY_REPLY
                    }
                    planned.add(PlannedStep.Tool(call))
                }
            }
        }
        return confirmOrRun(c, planned, lang)
    }

    /** Asks one yes question for risky steps, or runs safe steps at once. */
    private suspend fun confirmOrRun(c: Context, planned: List<PlannedStep>, lang: String?): String {
        if (planned.isEmpty()) return "I could not do that."
        if (!PlanText.needsConfirm(planned)) return executePlanned(c, planned, lang)
        val question = PlanText.confirmQuestion(planned)
        PendingConfirm.ask(question, PendingAction.Steps(planned, lang))
        return question
    }

    /** Checks a model's tool calls before anything runs. */
    private fun validateRaw(raw: List<RawToolCall>): Pair<List<ToolCall>?, String?> {
        val calls = ArrayList<ToolCall>()
        for (r in raw) {
            val args = parseArgs(r.arguments)
                ?: return null to "I could not do that safely, so I did nothing."
            when (val check = ToolRegistry.validate(r.name, args)) {
                is ToolCheck.Ok -> calls.add(check.call)
                is ToolCheck.Rejected -> return null to "I cannot do that. " + check.reason
            }
        }
        return calls to null
    }

    private fun parseArgs(json: String): Map<String, String>? {
        val t = json.trim()
        if (t.isBlank()) return emptyMap()
        return try {
            val obj = JSONObject(t)
            val out = HashMap<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                val value = obj.opt(key)
                if (value == null || value == JSONObject.NULL) continue
                out[key] = value.toString()
            }
            out
        } catch (_: Exception) {
            null
        }
    }

    /** Runs the confirmed steps in order and joins their replies. */
    suspend fun executePlanned(c: Context, steps: List<PlannedStep>, lang: String?): String {
        val replies = ArrayList<String>()
        for (step in steps) {
            val reply = try {
                when (step) {
                    is PlannedStep.Contact -> when (step.kind) {
                        PendingKind.CALL -> Actions.dial(c, step.name, step.number)
                        PendingKind.SMS ->
                            MoreActions.openSmsCompose(c, step.name, step.number, step.text)
                        else -> Actions.openWhatsAppChat(
                            c, step.name, step.number,
                            announceCall = step.kind == PendingKind.WHATSAPP_CALL,
                            text = step.text
                        )
                    }
                    is PlannedStep.Tool -> execute(c, step.call, lang)
                }
            } catch (e: Exception) {
                Log.w(TAG, "step failed", e)
                FaultText.actionFailed("finish that step", e)
            }.trim()
            if (reply.isNotBlank()) replies.add(reply)
        }
        return replies.joinToString(" ").ifBlank { "I could not do that." }
    }

    private suspend fun execute(c: Context, call: ToolCall, lang: String?): String =
        withContext(Dispatchers.IO) {
            val a = call.args
            val replyLang = lang ?: LocalText.replyLanguage(c)
            try {
                when (call.name) {
                    "open_app" -> Actions.openApp(c, a["app"].orEmpty())
                    "open_camera" -> Actions.openCamera(c, CameraWords.parseValue(a["mode"].orEmpty()))
                    "flashlight" -> Actions.torch(c, a["on"] == "true")
                    "volume" -> Actions.volume(c, a["direction"] == "up")
                    "set_ringer" -> Actions.ringer(c, silent = a["mode"] == "silent")
                    "set_alarm" -> {
                        val time = TimeWords.alarm(a["time"].orEmpty())
                        if (time == null) "What time should I set the alarm for?"
                        else Actions.setAlarm(c, time.first, time.second)
                    }
                    "set_timer" -> {
                        val seconds = TimeWords.seconds(a["duration"].orEmpty())
                        if (seconds == null) "How long should the timer be?"
                        else Actions.setTimer(c, seconds, durationText(seconds))
                    }
                    "set_reminder" -> CommandRouter.handle(
                        c,
                        "remind me ${a["when"].orEmpty()} to ${a["message"].orEmpty()}",
                        lang,
                        confirmed = true
                    ) ?: "I could not set the reminder."
                    "list_reminders" -> CommandRouter.handle(c, "my reminders", lang, confirmed = true)
                        ?: "You have no reminders."
                    "edit_reminder" -> CommandRouter.handle(
                        c,
                        "change reminder ${a["index"].orEmpty()} to ${a["change"].orEmpty()}",
                        lang,
                        confirmed = true
                    ) ?: "I could not change that reminder."
                    "delete_reminder" -> CommandRouter.handle(
                        c,
                        "delete reminder ${a["index"].orEmpty()}",
                        lang,
                        confirmed = true
                    ) ?: "I could not delete the reminder."
                    "delete_all_reminders" -> CommandRouter.handle(
                        c,
                        "delete all reminders",
                        lang,
                        confirmed = true
                    ) ?: "I could not delete the reminders."
                    "weather" -> {
                        val city = a["city"].orEmpty()
                        if (city.isBlank()) Weather.current(c, Prefs.lastCity(c), replyLang)
                        else Weather.current(c, city, replyLang)
                    }
                    "joke" -> Jokes.random(replyLang)
                    "calculate" -> when (val answer = MathEval.solve(a["expression"].orEmpty())) {
                        is MathAnswer.Ok -> LocalText.answer(replyLang, answer.value)
                        MathAnswer.DivideByZero -> LocalText.divideByZero(replyLang)
                        MathAnswer.Bad -> LocalText.badSum(replyLang)
                    }
                    "web_search" -> Actions.webSearch(c, a["query"].orEmpty())
                    "navigate" -> Actions.navigate(c, a["place"].orEmpty())
                    "play_music" -> {
                        val song = a["query"].orEmpty()
                        val app = a["app"].orEmpty()
                        if (app.isBlank()) Actions.play(c, song) else Actions.playOn(c, song, app)
                    }
                    "youtube_search" -> Actions.youtubeSearch(c, a["query"].orEmpty())
                    "time" -> "It is " +
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)) + "."
                    "date" -> "Today is " +
                        LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.US)) + "."
                    "battery" -> Actions.battery(c)
                    "location" -> Actions.location(c)
                    "save_note" -> {
                        val text = a["text"].orEmpty()
                        Prefs.addNote(c, text)
                        "Noted: $text"
                    }
                    "log_expense" -> {
                        val amount = a["amount"].orEmpty().toDoubleOrNull()
                            ?: return@withContext "Tell me the amount. Say: spent 250 on lunch."
                        val item = a["item"].orEmpty().ifBlank { "expense" }
                        Prefs.addExpense(c, amount, item)
                        "Logged ${LocalPlan.plainNumber(amount)} rupees for $item."
                    }
                    "call_contact" -> Actions.call(c, a["contact"].orEmpty(), lang)
                    "message_whatsapp" -> Actions.whatsappMessage(
                        c, a["contact"].orEmpty(), a["message"].orEmpty(), lang
                    )
                    "answer_call" -> Actions.answerCall(c)
                    "end_call" -> Actions.endCall(c)
                    "block_number" -> CallRules.block(c, a["number"].orEmpty())
                    "unblock_number" -> CallRules.unblock(c, a["number"].orEmpty())
                    "clear_blocked_numbers" -> CallRules.clear(c)
                    "reject_unknown_callers" -> {
                        val on = a["on"] == "true"
                        Prefs.setRejectUnknown(c, on)
                        if (on) "I will reject calls from numbers that are not in your contacts."
                        else "I will stop rejecting calls from unknown numbers."
                    }
                    "add_calendar_event" -> {
                        val title = a["title"].orEmpty()
                        val at = CalendarPlan.parseWhen(a["when"].orEmpty())
                        if (at == null) "What time should I add it for? Say the time with am or pm."
                        else MoreActions.calendarAdd(c, CalendarEvent(title, at))
                    }
                    "read_calendar" ->
                        MoreActions.calendarRead(c, CalendarPlan.askFor(a["day"].orEmpty()))
                    "media_control" -> {
                        val key = MediaRules.fromValue(a["action"].orEmpty())
                        if (key == null) "Say pause, play, next, previous or stop."
                        else MoreActions.mediaKey(c, key)
                    }
                    "set_brightness" -> {
                        val level = BrightnessWords.parseKey(a["level"].orEmpty())
                        if (level == null) "Say up, down, max or a number from 0 to 100."
                        else MoreActions.brightness(c, level)
                    }
                    "read_notifications" -> NotifyStore.readSummary(c)
                    "reply_notification" ->
                        NotifyStore.reply(c, a["contact"].orEmpty(), a["message"].orEmpty())
                    "save_routine" -> {
                        val name = CustomRoutines.cleanName(a["name"].orEmpty())
                        if (name.length < 2) return@withContext "What should I call the routine?"
                        val stepsText = a["steps"].orEmpty()
                        val split = MultiStep.split(stepsText)
                            .let { if (it.size >= 2) it else listOf(stepsText) }
                        val steps = split.map { it.trim() }.filter { it.isNotBlank() }
                            .take(CustomRoutines.MAX_STEPS)
                        if (steps.isEmpty()) return@withContext "Tell me the steps for the routine."
                        val saved = CustomRoutines.add(
                            Prefs.customRoutines(c), CustomRoutine(name, steps)
                        )
                        Prefs.setCustomRoutines(c, saved)
                        "Saved routine $name."
                    }
                    "run_routine" -> runRoutineByName(c, a["name"].orEmpty(), lang)
                    "list_routines" -> CommandRouter.routineList(c)
                    "delete_routine" -> {
                        val name = a["name"].orEmpty()
                        val old = Prefs.customRoutines(c)
                        val next = CustomRoutines.remove(old, name)
                        if (next.size == old.size) return@withContext "I did not find a routine called $name."
                        Prefs.setCustomRoutines(c, next)
                        "Deleted routine $name."
                    }
                    "web_answer" -> MoreActions.webAnswer(c, a["query"].orEmpty())
                    "translate" -> {
                        val ask = TranslatePlan.askFor(a["text"].orEmpty(), a["language"].orEmpty())
                        if (ask == null) "I do not know that language."
                        else MoreActions.translate(c, ask)
                    }
                    else -> "I cannot do that."
                }
            } catch (e: Exception) {
                Log.w(TAG, "tool failed: " + call.name, e)
                FaultText.actionFailed("use the ${call.name.replace('_', ' ')} tool", e)
            }
        }

    /** Runs a routine after the user confirmed it once. */
    private suspend fun runRoutineByName(c: Context, name: String, lang: String?): String {
        val custom = CustomRoutines.find(Prefs.customRoutines(c), name)
        if (custom != null) {
            val replies = custom.steps.mapNotNull { step ->
                CommandRouter.handle(c, step, lang, confirmed = true)
            }
            val done = replies.joinToString(" ").trim()
            return if (done.isBlank()) "Done: ${custom.name}." else done
        }
        val built = Routines.all.firstOrNull {
            ContactMatch.norm(it.name) == ContactMatch.norm(name)
        } ?: return "I do not know a routine called $name."
        return CommandRouter.handle(c, built.keys.first(), lang, confirmed = true)
            ?: "I could not run that routine."
    }

    

        
    private fun durationText(seconds: Int): String = when {
        seconds % 3600 == 0 -> "${seconds / 3600} hours"
        seconds % 60 == 0 -> "${seconds / 60} minutes"
        else -> "$seconds seconds"
    }
}

