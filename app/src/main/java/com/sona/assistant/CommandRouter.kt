package com.sona.assistant

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Runs the command that [PhraseMatcher] found.
 * Returns the spoken reply, or null when Sona should ask the AI model instead.
 */
object CommandRouter {

    suspend fun handle(
        c: Context,
        raw: String,
        answerLang: String? = null,
        confirmed: Boolean = false
    ): String? = withContext(Dispatchers.IO) {
        // A yes or no answer to a waiting confirmation.
        val waitingAction = PendingConfirm.get()
        if (waitingAction != null) {
            val answer = raw.trim()
            if (PendingConfirm.isYes(answer)) {
                PendingConfirm.clear()
                return@withContext when (waitingAction) {
                    is PendingAction.Phrase ->
                        handle(c, waitingAction.raw, waitingAction.lang ?: answerLang, confirmed = true)
                    is PendingAction.Steps ->
                        Agent.executePlanned(c, waitingAction.steps, waitingAction.lang ?: answerLang)
                }
            }
            if (PendingConfirm.isNo(answer)) {
                PendingConfirm.clear()
                return@withContext "Cancelled."
            }
            PendingConfirm.clear()
        }
        val replyLang = answerLang ?: LocalText.replyLanguage(c)
        // The user is answering "which contact?". Check that first.
        val waiting = PendingCall.get()
        if (waiting != null) {
            when (val decision = CallChoice.decide(raw, waiting.options)) {
                is CallDecision.Dial -> {
                    // The contact is chosen now. Confirm once, then call or open the chat.
                    val chosen = decision.option
                    PendingCall.clear()
                    return@withContext Agent.continueAfterChoice(
                        c, waiting, chosen, waiting.lang ?: answerLang
                    )
                }
                CallDecision.Cancel -> {
                    PendingCall.clear()
                    return@withContext "Cancelled."
                }
                null -> PendingCall.clear()
            }
        }
        // The user is answering a reminder question: morning/evening, or yes/no for delete.
        val waitingReminder = PendingReminder.get()
        if (waitingReminder != null) {
            when (waitingReminder) {
                is PendingReminder.Waiting.AskTime -> {
                    if (raw.trim().equals("cancel", true)) {
                        PendingReminder.clear()
                        return@withContext "Cancelled."
                    }
                    val pm = ReminderParser.resolveAmbiguous(raw)
                    if (pm != null) {
                        PendingReminder.clear()
                        val now = LocalDateTime.now()
                        val at = ReminderParser.atFor(
                            waitingReminder.date, waitingReminder.hour12, waitingReminder.minute, pm, now
                        )
                        val millis = at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        val editId = waitingReminder.editId
                        if (editId != null) {
                            if (!Reminders.update(c, editId, millis, waitingReminder.message)) {
                                return@withContext SAVE_FAILED
                            }
                            return@withContext "Updated. " + ReminderParser.replyText(at, waitingReminder.message, now)
                        }
                        if (!Reminders.add(c, millis, waitingReminder.message)) {
                            return@withContext SAVE_FAILED
                        }
                        return@withContext ReminderParser.replyText(at, waitingReminder.message, now)
                    }
                    PendingReminder.clear()
                }
                is PendingReminder.Waiting.ConfirmDelete -> {
                    val t = raw.trim()
                    when {
                        YES.containsMatchIn(t) -> {
                            PendingReminder.clear()
                            if (waitingReminder.id == PendingReminder.ALL) {
                                val failed = Reminders.all(c).count { !Reminders.delete(c, it.id) }
                                return@withContext if (failed > 0) DELETE_FAILED else "Deleted all reminders."
                            }
                            val old = Reminders.all(c).firstOrNull { it.id == waitingReminder.id }
                            if (!Reminders.delete(c, waitingReminder.id)) return@withContext DELETE_FAILED
                            return@withContext if (old != null) "Deleted reminder: ${old.message}." else "Deleted."
                        }
                        NO.containsMatchIn(t) -> {
                            PendingReminder.clear()
                            return@withContext "Kept it."
                        }
                        else -> PendingReminder.clear()
                    }
                }
            }
        }
        suspend fun localCommands(): String? {
            // Reminder, note, expense, fact, and conversion are local; no network. Ordered so local tools never cost an AI call.
            if (WakeTuning.isWrongWake(raw)) {
                val count = Prefs.bumpFalseWakes(c)
                val becameStrict = !Prefs.wakeStrict(c) && WakeTuning.nextStrict(count, false)
                if (becameStrict) {
                    Prefs.setWakeStrict(c, true)
                    WakeService.reload(c)
                    return "Sorry about that. I made the wake word stricter."
                }
                return "Sorry about that. I will remember that."
            }
            Regex("^(?:add|save)\\s+(.+?)\\s+(?:to|in)\\s+(?:my\\s+)?favou?rites$", RegexOption.IGNORE_CASE)
                .matchEntire(raw.trim())?.let { m ->
                    val name = m.groupValues[1].trim()
                    val next = Favourites.add(Prefs.favourites(c), name)
                    if (next.size == Prefs.favourites(c).size) {
                        return if (next.any { ContactMatch.spokenNorm(it) == ContactMatch.spokenNorm(name) })
                            "$name is already in your favourites." else "Tell me a contact name to add to favourites."
                    }
                    Prefs.setFavourites(c, next)
                    return "Added $name to favourites."
                }
            Regex("^(?:remove|delete)\\s+(.+?)\\s+from\\s+(?:my\\s+)?favou?rites$", RegexOption.IGNORE_CASE)
                .matchEntire(raw.trim())?.let { m ->
                    val name = m.groupValues[1].trim()
                    val old = Prefs.favourites(c)
                    val next = Favourites.remove(old, name)
                    if (next.size == old.size) return "I did not find $name in your favourites."
                    Prefs.setFavourites(c, next)
                    return "Removed $name from favourites."
                }
            if (Regex("^(?:show|list|what are)\\s+(?:my\\s+)?favou?rites$", RegexOption.IGNORE_CASE)
                    .matches(raw.trim())
            ) {
                val favs = Prefs.favourites(c)
                return if (favs.isEmpty()) "You have no favourites yet. Say: add Ritam to favourites."
                else "Your favourites: " + favs.joinToString(", ") + "."
            }
            if (PlayAgainRules.isRepeat(raw)) return Actions.playAgain(c)
            CustomSkills.find(Prefs.customSkills(c), raw)?.let { skill ->
                return if (CustomSkills.isUrl(skill.target)) Actions.openUrl(c, skill.target)
                else Actions.openApp(c, skill.target)
            }
            CustomSkills.parse(raw)?.let { skill ->
                Prefs.setCustomSkills(c, CustomSkills.add(Prefs.customSkills(c), skill))
                return "Saved skill. Say ${skill.phrase} to run it."
            }
            CustomSkills.parseDelete(raw)?.let { phrase ->
                val old = Prefs.customSkills(c)
                val next = CustomSkills.remove(old, phrase)
                if (next.size == old.size) return "I did not find a skill called $phrase."
                Prefs.setCustomSkills(c, next)
                return "Deleted skill $phrase."
            }
            if (CustomSkills.isList(raw)) {
                val names = Prefs.customSkills(c).map { it.phrase }
                return if (names.isEmpty()) "You have no skills yet."
                else "Your skills: " + names.joinToString(", ") + "."
            }
            ReminderCommands.parse(raw)?.let { cmd ->
                return when (cmd) {
                    is ReminderCommand.ListAll -> listReminders(c)
                    is ReminderCommand.Delete -> if (confirmed) performDelete(c, cmd) else beginDelete(c, cmd)
                    is ReminderCommand.Edit -> beginEdit(c, cmd)
                }
            }
            ReminderParser.parseAt(raw)?.let { parsed ->
                return when (parsed) {
                    is ReminderResult.Ok -> {
                        val millis = parsed.at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                        if (!Reminders.add(c, millis, parsed.message)) SAVE_FAILED
                        else ReminderParser.replyText(parsed.at, parsed.message)
                    }
                    is ReminderResult.Ambiguous -> {
                        PendingReminder.askTime(parsed.date, parsed.hour12, parsed.minute, parsed.message)
                        "Do you mean ${parsed.hour12} in the morning or ${parsed.hour12} in the evening?"
                    }
                    is ReminderResult.NeedTime -> {
                        val what = parsed.message.lowercase(Locale.US)
                        if (what == "reminder") "When should I remind you? Say: remind me at 7 pm to call home."
                        else "When should I remind you to $what? Say: remind me at 7 pm to $what."
                    }
                }
            }
            if (ReminderParser.isNote(raw)) {
                val text = ReminderParser.noteText(raw)
                if (text.isBlank()) return "Tell me what to note."
                Prefs.addNote(c, text)
                return "Noted: $text"
            }
            if (ReminderParser.isExpense(raw)) {
                val amount = ReminderParser.expenseAmount(raw) ?: return "Tell me the amount. Say: spent 250 on lunch."
                val item = ReminderParser.expenseItem(raw)
                Prefs.addExpense(c, amount, item)
                val shown = if (amount == amount.toLong().toDouble()) amount.toLong().toString() else amount.toString()
                return "Logged $shown rupees for $item."
            }
            PersonalFacts.parse(raw)?.let { fact ->
                Prefs.setFact(c, fact.relation, fact.name)
                return "I will remember that your ${fact.relation} is ${fact.name}."
            }
            if (PersonalFacts.isRecall(raw)) {
                val relation = PersonalFacts.relationIn(raw) ?: return "Who should I call?"
                val name = Prefs.fact(c, relation) ?: return "I do not know who your $relation is yet. Say: remember that my $relation is <name>."
                return Actions.call(c, name, replyLang)
            }
            Corrections.parseRemember(raw)?.let { (alias, target) ->
                Prefs.addContactAlias(c, alias, target)
                return "I will remember that $alias means $target."
            }
            Converter.convert(raw)?.let { result ->
                return "${result.text}."
            }
            // ---- Phase 4: more abilities (local first) ----
            CalendarPlan.parseAdd(raw)?.let { event ->
                if (!confirmed) {
                    val q = "Add \"${event.title}\" to your calendar at " +
                        CalendarPlan.describeWhen(event.at) + "? Say yes or cancel."
                    PendingConfirm.ask(q, PendingAction.Phrase(raw, answerLang))
                    return q
                }
                return MoreActions.calendarAdd(c, event)
            }
            CalendarPlan.parseQuery(raw)?.let { ask ->
                return MoreActions.calendarRead(c, ask)
            }
            BrightnessWords.parse(raw)?.let { cmd ->
                if (!confirmed) {
                    val q = "Change the screen brightness? Say yes or cancel."
                    PendingConfirm.ask(q, PendingAction.Phrase(raw, answerLang))
                    return q
                }
                return MoreActions.brightness(c, cmd)
            }
            MediaRules.parse(raw)?.let { key ->
                return MoreActions.mediaKey(c, key)
            }
            SmsPlan.parse(raw)?.let { sms ->
                return Agent.runCalls(c, listOf(SmsPlan.callFor(sms)), answerLang)
            }
            if (NotifyRules.isReadCommand(raw)) {
                if (Prefs.localOnly(c)) return NotifyRules.LOCAL_ONLY_READ
                return NotifyStore.readSummary(c)
            }
            NotifyRules.parseReply(raw)?.let { reply ->
                // Local-only mode blocks replies before any notification is read or shown.
                if (Prefs.localOnly(c)) return NotifyRules.LOCAL_ONLY_REPLY
                if (!confirmed) {
                    if (!NotifyStore.available()) return NotifyStore.NEED_ACCESS
                    val target = NotifyStore.findItem(reply.who)
                        ?: return "I did not find a notification from ${reply.who}."
                    val name = target.title.ifBlank { target.app }
                    if (reply.text.isBlank()) return "What should I reply to $name?"
                    if (!target.canReply) {
                        return "That notification has no reply button, so I cannot reply to it."
                    }
                    val q = "Reply to $name on ${target.app}: ${reply.text}. Say yes or cancel."
                    PendingConfirm.ask(q, PendingAction.Phrase(raw, answerLang))
                    return q
                }
                return NotifyStore.reply(c, reply.who, reply.text)
            }
            CustomRoutines.parseCreate(raw)?.let { routine ->
                if (!confirmed) {
                    val q = "Save routine ${routine.name} with ${routine.steps.size} step(s)? Say yes or cancel."
                    PendingConfirm.ask(q, PendingAction.Phrase(raw, answerLang))
                    return q
                }
                val saved = CustomRoutines.add(Prefs.customRoutines(c), routine)
                Prefs.setCustomRoutines(c, saved)
                return "Saved routine ${routine.name}."
            }
            CustomRoutines.parseDelete(raw)?.let { name ->
                if (!confirmed) {
                    if (Prefs.customRoutines(c).none {
                            ContactMatch.norm(it.name) == ContactMatch.norm(name)
                        }
                    ) return "I did not find a routine called $name."
                    val q = "Delete the routine $name? Say yes or cancel."
                    PendingConfirm.ask(q, PendingAction.Phrase(raw, answerLang))
                    return q
                }
                val old = Prefs.customRoutines(c)
                val next = CustomRoutines.remove(old, name)
                if (next.size == old.size) return "I did not find a routine called $name."
                Prefs.setCustomRoutines(c, next)
                return "Deleted routine $name."
            }
            if (CustomRoutines.isList(raw)) {
                return routineList(c)
            }
            CustomRoutines.find(Prefs.customRoutines(c), raw)?.let { routine ->
                // Runs through the tool gate, so a routine asks once before it runs.
                return Agent.runCalls(
                    c,
                    listOf(ToolCall("run_routine", mapOf("name" to routine.name))),
                    answerLang
                )
            }
            TranslatePlan.parse(raw)?.let { ask ->
                return MoreActions.translate(c, ask)
            }
            WebAnswer.lookUp(raw)?.let { query ->
                return MoreActions.webAnswer(c, query)
            }
            // ---- Phase 5: screen agent, direct build only ----
            if (BuildConfig.SCREEN_CONTROL) {
                ScreenText.parse(raw)?.let { cmd ->
                    if (!confirmed) {
                        if (!Prefs.screenAgentConsent(c)) {
                            return "Turn on Screen control in Settings first."
                        }
                        if (!Permissions.accessibilityServiceEnabled(c)) {
                            return "Allow Sona screen control in Accessibility settings first."
                        }
                        val q = ScreenText.confirmQuestion(cmd)
                        PendingConfirm.ask(q, PendingAction.Phrase(raw, answerLang))
                        return q
                    }
                    return ScreenAgent.run(c, raw)
                }
            }
            return null
        }
        // Calls, messages, deletion and settings changes need a yes first.
        if (!confirmed) {
            LocalPlan.confirmQuestion(raw)?.let { question ->
                PendingConfirm.ask(question, PendingAction.Phrase(raw, answerLang))
                return@withContext question
            }
        }
        localCommands()?.let { return@withContext it }
        val command = PhraseMatcher.match(raw) ?: return@withContext null

        when (command.kind) {
            CommandKind.ROUTINE -> runRoutine(c, command.arg, replyLang)
            CommandKind.STOP -> {
                FindPhone.stop()
                SpeechOut.stop()
                "Okay."
            }

            CommandKind.FIND_PHONE -> {
                FindPhone.start(c)
                "I am here."
            }

            CommandKind.BLOCK ->
                if (command.arg.isBlank()) "Tell me which number to block."
                else CallRules.block(c, command.arg)

            CommandKind.UNBLOCK ->
                if (command.arg.isBlank()) "Tell me the digits to unblock."
                else CallRules.unblock(c, command.arg)

            CommandKind.UNBLOCK_ALL -> CallRules.clear(c)
            CommandKind.BLOCK_UNKNOWN -> {
                Prefs.setRejectUnknown(c, true)
                "I will reject calls from numbers that are not in your contacts."
            }

            CommandKind.BLOCK_LIST -> {
                val list = CallRules.list(c)
                if (list.isEmpty()) "Nothing is blocked." else "Blocked: " + list.joinToString(", ") + "."
            }

            CommandKind.CALL ->
                if (command.arg.isBlank()) "Who should I call?" else Actions.call(c, command.arg, replyLang)

            CommandKind.ANSWER_CALL -> Actions.answerCall(c)
            CommandKind.END_CALL -> {
                val reply = Actions.endCall(c)
                if (!raw.lowercase().contains("whatsapp") || reply == "Call ended.") reply
                else "I tried to end the call. WhatsApp calls may not let Sona hang up. Use the red button in WhatsApp."
            }

            CommandKind.CAMERA -> Actions.openCamera(c, CameraWords.parse(raw) ?: CameraMode.PHOTO)
            CommandKind.TORCH_ON -> Actions.torch(c, true)
            CommandKind.TORCH_OFF -> Actions.torch(c, false)

            CommandKind.VOLUME_UP -> Actions.volume(c, true)
            CommandKind.VOLUME_DOWN -> Actions.volume(c, false)
            CommandKind.SILENT -> Actions.ringer(c, silent = true)
            CommandKind.RINGER_ON -> Actions.ringer(c, silent = false)

            CommandKind.ALARM -> {
                if (command.arg.isBlank()) {
                    "What time should I set the alarm for?"
                } else {
                    val parts = command.arg.split(":")
                    Actions.setAlarm(c, parts[0].toIntOrNull() ?: 7, parts.getOrNull(1)?.toIntOrNull() ?: 0)
                }
            }

            CommandKind.TIMER -> {
                if (command.arg.isBlank()) "How long should the timer be?"
                else Actions.setTimer(c, command.arg.toIntOrNull() ?: 60, formatSeconds(command.arg.toIntOrNull() ?: 60))
            }

            CommandKind.TIME ->
                "It is " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)) + "."

            CommandKind.DATE ->
                "Today is " + LocalDateTime.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.US)) + "."

            CommandKind.BATTERY -> Actions.battery(c)

            CommandKind.WEATHER -> Weather.current(c, command.arg, replyLang)

            CommandKind.LOCATION -> Actions.location(c)

            CommandKind.JOKE -> Jokes.random(replyLang)

            CommandKind.MATH -> when (val answer = MathEval.solve(command.arg)) {
                is MathAnswer.Ok -> LocalText.answer(replyLang, answer.value)
                MathAnswer.DivideByZero -> LocalText.divideByZero(replyLang)
                MathAnswer.Bad -> LocalText.badSum(replyLang)
            }

            CommandKind.PANEL -> Actions.panel(c, command.arg)

            CommandKind.SEARCH ->
                if (command.arg.isBlank()) "What should I search for?" else Actions.webSearch(c, command.arg)

            CommandKind.NAVIGATE ->
                if (command.arg.isBlank()) "Where should I go?" else Actions.navigate(c, command.arg)

            CommandKind.PLAY ->
                if (command.arg.isBlank()) "What should I play?" else Actions.play(c, command.arg)

            CommandKind.PLAY_ON -> {
                val parts = command.arg.split("|||", limit = 2)
                val song = parts.getOrNull(0).orEmpty()
                val app = parts.getOrNull(1).orEmpty()
                if (song.isBlank() || app.isBlank()) "What should I play, and on which app?"
                else Actions.playOn(c, song, app)
            }

            CommandKind.YOUTUBE_SEARCH -> Actions.youtubeSearch(c, command.arg)

            CommandKind.WHATSAPP -> {
                val reply = Actions.openApp(c, "whatsapp")
                if (reply.startsWith("I did not find")) reply
                else "Opening WhatsApp. Pick the chat and tap send."
            }

            CommandKind.WHATSAPP_CHAT -> {
                if (command.arg.isBlank()) {
                    "Who should I message on WhatsApp?"
                } else {
                    val msg = MessageParser.parse(raw)
                    if (msg != null && msg.text.isNotBlank()) {
                        Actions.whatsappMessage(c, msg.contact, msg.text, replyLang)
                    } else {
                        Actions.whatsappChat(c, command.arg, lang = replyLang)
                    }
                }
            }

            CommandKind.WHATSAPP_CALL ->
                if (command.arg.isBlank()) "Who should I call on WhatsApp?"
                else Actions.whatsappChat(c, command.arg, announceCall = true, lang = replyLang)

            CommandKind.OPEN_APP ->
                if (command.arg.isBlank()) "Which app?" else Actions.openApp(c, command.arg)

            CommandKind.GREETING -> {
                val name = Prefs.userName(c)
                if (name.isBlank()) "Hello. I am Sona. What can I do?" else "Hello $name. What can I do?"
            }

            CommandKind.HELP ->
                "I can open apps and the camera, call someone, end or block calls, use the flashlight, " +
                    "change the volume, set alarms and timers, run routines like good night, do maths, " +
                    "check the weather, tell a joke, open settings, search the web and answer questions. " +
                    "I can also add and read calendar events, read notifications and reply, control music, " +
                    "open a text message with your words typed in, change brightness, save routines, " +
                    "look up facts with a source and translate. Say where are you to find this phone."
        }
    }

    private const val SAVE_FAILED =
        "I could not save the reminder. Reminder storage is not available on this phone."
    private const val DELETE_FAILED =
        "I could not delete the reminder. Reminder storage is not available on this phone."

    private val YES = Regex("""^(yes|yeah|yep|ya|haan|han|ha|हाँ|हां|হ্যাঁ|হ্যা|ok|okay|delete|confirm|sure)\b""", RegexOption.IGNORE_CASE)
    private val NO = Regex("""^(no|nope|nah|nahi|nahin|नहीं|না|cancel|keep|stop)\b""", RegexOption.IGNORE_CASE)

    /** "You have 2 reminders. 1. 7:00 PM today: Call home. 2. ..." */
    private fun listReminders(c: Context): String {
        val list = Reminders.all(c)
        if (list.isEmpty()) return "You have no reminders."
        val now = LocalDateTime.now()
        val parts = list.mapIndexed { i, r -> "${i + 1}. ${describe(r, now)}" }
        val count = if (list.size == 1) "1 reminder." else "${list.size} reminders."
        return "You have $count " + parts.joinToString(". ") + "."
    }

    /** "7:00 PM today: Call home" for one reminder. */
    private fun describe(r: Reminder, now: LocalDateTime): String {
        val at = java.time.Instant.ofEpochMilli(r.atMillis)
            .atZone(java.time.ZoneId.systemDefault()).toLocalDateTime()
        return ReminderParser.replyText(at, r.message, now)
            .removePrefix("Reminder set for ")
            .removeSuffix(".")
    }

    private fun beginDelete(c: Context, cmd: ReminderCommand.Delete): String {
        val list = Reminders.all(c)
        if (list.isEmpty()) return "You have no reminders."
        if (cmd.all) {
            PendingReminder.confirmDelete(PendingReminder.ALL, "")
            val word = if (list.size == 1) "reminder" else "reminders"
            return "Delete all ${list.size} $word? Say yes or cancel."
        }
        val target: Reminder = when {
            cmd.index != null -> {
                val r = list.getOrNull(cmd.index - 1)
                if (r == null) return "I do not have a reminder number ${cmd.index}. Say: my reminders."
                r
            }
            !cmd.text.isNullOrBlank() -> {
                val q = cmd.text.trim().lowercase(Locale.US)
                val matches = list.filter { it.message.lowercase(Locale.US).contains(q) }
                val exact = matches.firstOrNull { it.message.lowercase(Locale.US) == q }
                if (matches.isEmpty()) return "I did not find a reminder with $q."
                if (exact == null && matches.size > 1) {
                    return "More than one reminder matches $q. Say: my reminders, then delete reminder 2."
                }
                exact ?: matches.first()
            }
            else -> return "Which reminder? Say: my reminders, then delete reminder 2."
        }
        PendingReminder.confirmDelete(target.id, target.message)
        return "Delete reminder: ${describe(target, LocalDateTime.now())}? Say yes or cancel."
    }

    /** Deletes without asking again. Used after a tool call or a phrase was already confirmed. */
    private fun performDelete(c: Context, cmd: ReminderCommand.Delete): String {
        val list = Reminders.all(c)
        if (list.isEmpty()) return "You have no reminders."
        if (cmd.all) {
            val failed = list.count { !Reminders.delete(c, it.id) }
            return if (failed > 0) DELETE_FAILED else "Deleted all reminders."
        }
        val target: Reminder = when {
            cmd.index != null -> list.getOrNull(cmd.index - 1)
                ?: return "I do not have a reminder number ${cmd.index}."
            !cmd.text.isNullOrBlank() -> {
                val q = cmd.text.trim().lowercase(Locale.US)
                val matches = list.filter { it.message.lowercase(Locale.US).contains(q) }
                val exact = matches.firstOrNull { it.message.lowercase(Locale.US) == q }
                exact ?: matches.firstOrNull() ?: return "I did not find a reminder with $q."
            }
            else -> return "Which reminder? Say: my reminders, then delete reminder 2."
        }
        if (!Reminders.delete(c, target.id)) return DELETE_FAILED
        return "Deleted reminder: ${target.message}."
    }

    private fun beginEdit(c: Context, cmd: ReminderCommand.Edit): String {
        val list = Reminders.all(c)
        if (list.isEmpty()) return "You have no reminders."
        val index = cmd.index ?: return "Which reminder number? Say: my reminders."
        val r = list.getOrNull(index - 1) ?: return "I do not have a reminder number $index. Say: my reminders."
        val rest = cmd.rest.trim()
        if (rest.isBlank()) {
            return "What should I change reminder $index to? Say: change reminder $index to 8 pm."
        }
        val now = LocalDateTime.now()
        return when (val parsed = ReminderParser.parseAt("remind me at $rest", now)) {
            is ReminderResult.Ok -> {
                val newMessage = if (parsed.message == "Reminder") r.message else parsed.message
                val millis = parsed.at.atZone(java.time.ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (!Reminders.update(c, r.id, millis, newMessage)) SAVE_FAILED
                else "Updated. " + ReminderParser.replyText(parsed.at, newMessage, now)
            }
            is ReminderResult.Ambiguous -> {
                val newMessage = if (parsed.message == "Reminder") r.message else parsed.message
                PendingReminder.askTime(parsed.date, parsed.hour12, parsed.minute, newMessage, editId = r.id)
                "Do you mean ${parsed.hour12} in the morning or ${parsed.hour12} in the evening?"
            }
            is ReminderResult.NeedTime -> {
                // No time in the words, so the rest is the new reminder text.
                val newMessage = rest.replaceFirstChar { it.titlecase(Locale.US) }
                if (!Reminders.update(c, r.id, r.atMillis, newMessage)) SAVE_FAILED
                else "Updated reminder $index: $newMessage."
            }
            null -> "I could not change that reminder."
        }
    }

    /** The built-in routine names and the user's own routine names, as one spoken list. */
    internal fun routineList(c: Context): String {
        val custom = Prefs.customRoutines(c).map { it.name }
        return "Your routines: " + (Routines.names() + custom).joinToString(", ") + "."
    }

    private suspend fun runRoutine(c: Context, name: String, answerLang: String): String {
        val routine = Routines.byName(name) ?: return "I do not know that routine."
        val replies = routine.commands.mapNotNull { phrase -> handle(c, phrase, answerLang, confirmed = true) }
        val failed = replies.count { it.startsWith("I could not") || it.contains("blocked") }
        val done = replies.filterNot { it.startsWith("I could not") || it.contains("blocked") }
        val head = if (failed == 0) routine.reply else routine.reply + " $failed step(s) failed."
        return (listOf(head) + done).joinToString(" ")
    }

    private fun formatSeconds(seconds: Int): String = when {
        seconds % 3600 == 0 -> "${seconds / 3600} hours"
        seconds % 60 == 0 -> "${seconds / 60} minutes"
        else -> "$seconds seconds"
    }
}

/** "play it again" and "repeat that" repeat the last media request. Pure Kotlin, unit-tested. */
object PlayAgainRules {
    private val REPEAT = Regex(
        "^(?:play|put)\\s+(?:it|that|the same)(?:\\s+again)?$|^repeat(?:\\s+(?:that|it|it again))?$",
        RegexOption.IGNORE_CASE
    )

    fun isRepeat(raw: String): Boolean =
        REPEAT.matches(raw.trim().trimEnd('.', '!', '?'))
}
