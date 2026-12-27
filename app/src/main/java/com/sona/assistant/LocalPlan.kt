package com.sona.assistant

/**
 * Turns an ordinary local sentence into a typed tool call, and says which
 * local sentences need a yes first. Pure Kotlin, so it has unit tests.
 */
object LocalPlan {

    /** One local sentence as a tool call. Null when it is not a simple local action. */
    fun callFor(raw: String): ToolCall? {
        val text = raw.trim()
        if (text.isBlank()) return null
        if (MessageParser.looksLikeMessage(text)) {
            // "whatsapp call X" is not a message.
            if (Regex("^(?:whatsapp|wa)\\s+call\\b", RegexOption.IGNORE_CASE).containsMatchIn(text)) return null
            val msg = MessageParser.parse(text) ?: return null
            val args = mutableMapOf("contact" to msg.contact)
            if (msg.text.isNotBlank()) args["message"] = msg.text
            return ToolCall("message_whatsapp", args)
        }
        if (ReminderParser.isExpense(text)) {
            val amount = ReminderParser.expenseAmount(text) ?: return null
            return ToolCall(
                "log_expense",
                mapOf("amount" to plainNumber(amount), "item" to ReminderParser.expenseItem(text))
            )
        }
        if (SmsPlan.looksLikeSms(text)) {
            val intent = SmsPlan.parse(text) ?: return null
            return SmsPlan.callFor(intent)
        }
        BrightnessWords.parse(text)?.let { cmd ->
            return ToolCall("set_brightness", mapOf("level" to BrightnessWords.key(cmd)))
        }
        CalendarPlan.parseAdd(text)?.let { event ->
            return ToolCall(
                "add_calendar_event",
                mapOf("title" to event.title, "when" to event.at.toString())
            )
        }
        CameraWords.parse(text)?.let { mode ->
            if (Regex("\\b(take|open|click|record|capture|start)\\b", RegexOption.IGNORE_CASE)
                    .containsMatchIn(text)
            ) return ToolCall("open_camera", mapOf("mode" to CameraWords.value(mode)))
        }
        val cmd = PhraseMatcher.match(text) ?: return null
        return fromCommand(cmd)
    }

    /** Several steps, each a valid tool call. Null when any step is not local. */
    fun planSteps(steps: List<String>): List<ToolCall>? {
        if (steps.size < 2) return null
        val calls = steps.map { callFor(it) ?: return null }
        return calls.map { call ->
            when (val check = ToolRegistry.validate(call.name, call.args)) {
                is ToolCheck.Ok -> check.call
                is ToolCheck.Rejected -> return null
            }
        }
    }

    /** The question for a risky local sentence. Null when no confirmation is needed. */
    fun confirmQuestion(raw: String): String? {
        val text = raw.trim()
        if (ReminderParser.isExpense(text)) {
            val amount = ReminderParser.expenseAmount(text) ?: return null
            val item = ReminderParser.expenseItem(text)
            return "Log ${plainNumber(amount)} rupees for $item? Say yes or cancel."
        }
        val cmd = PhraseMatcher.match(text) ?: return null
        // Calls and messages confirm after the contact is chosen (see Actions.resolveContact).
        return when (cmd.kind) {
            CommandKind.ANSWER_CALL -> "Answer the call? Say yes or cancel."
            // Hang up runs at once: the user already gave a clear command.
            CommandKind.END_CALL -> null
            CommandKind.BLOCK ->
                if (cmd.arg.isBlank()) null
                else "Block calls that start with ${digits(cmd.arg)}? Say yes or cancel."
            CommandKind.UNBLOCK ->
                if (cmd.arg.isBlank()) null
                else "Unblock ${digits(cmd.arg)}? Say yes or cancel."
            CommandKind.UNBLOCK_ALL -> "Unblock all numbers? Say yes or cancel."
            CommandKind.BLOCK_UNKNOWN -> "Reject calls from unknown numbers? Say yes or cancel."
            CommandKind.SILENT -> "Switch the phone to silent? Say yes or cancel."
            CommandKind.RINGER_ON -> "Turn the ringer on? Say yes or cancel."
            else -> null
        }
    }

    private fun fromCommand(cmd: Command): ToolCall? {
        val a = cmd.arg
        return when (cmd.kind) {
            CommandKind.CALL -> if (a.isBlank()) null else ToolCall("call_contact", mapOf("contact" to a))
            CommandKind.ANSWER_CALL -> ToolCall("answer_call", emptyMap())
            CommandKind.END_CALL -> ToolCall("end_call", emptyMap())
            CommandKind.CAMERA -> ToolCall("open_camera", mapOf("mode" to "photo"))
            CommandKind.LOCATION -> ToolCall("location", emptyMap())
            CommandKind.TORCH_ON -> ToolCall("flashlight", mapOf("on" to "true"))
            CommandKind.TORCH_OFF -> ToolCall("flashlight", mapOf("on" to "false"))
            CommandKind.VOLUME_UP -> ToolCall("volume", mapOf("direction" to "up"))
            CommandKind.VOLUME_DOWN -> ToolCall("volume", mapOf("direction" to "down"))
            CommandKind.SILENT -> ToolCall("set_ringer", mapOf("mode" to "silent"))
            CommandKind.RINGER_ON -> ToolCall("set_ringer", mapOf("mode" to "normal"))
            CommandKind.ALARM ->
                if (a.isBlank()) null else ToolCall("set_alarm", mapOf("time" to alarmText(a)))
            CommandKind.TIMER -> {
                val secs = a.toIntOrNull() ?: return null
                ToolCall("set_timer", mapOf("duration" to durationText(secs)))
            }
            CommandKind.TIME -> ToolCall("time", emptyMap())
            CommandKind.DATE -> ToolCall("date", emptyMap())
            CommandKind.BATTERY -> ToolCall("battery", emptyMap())
            CommandKind.WEATHER ->
                ToolCall("weather", if (a.isBlank()) emptyMap() else mapOf("city" to a))
            CommandKind.JOKE -> ToolCall("joke", emptyMap())
            CommandKind.MATH -> ToolCall("calculate", mapOf("expression" to a))
            CommandKind.SEARCH -> if (a.isBlank()) null else ToolCall("web_search", mapOf("query" to a))
            CommandKind.NAVIGATE -> if (a.isBlank()) null else ToolCall("navigate", mapOf("place" to a))
            CommandKind.PLAY -> if (a.isBlank()) null else ToolCall("play_music", mapOf("query" to a))
            CommandKind.YOUTUBE_SEARCH ->
                if (a.isBlank()) null else ToolCall("youtube_search", mapOf("query" to a))
            CommandKind.WHATSAPP -> ToolCall("open_app", mapOf("app" to "whatsapp"))
            CommandKind.OPEN_APP -> if (a.isBlank()) null else ToolCall("open_app", mapOf("app" to a))
            CommandKind.BLOCK -> if (a.isBlank()) null else ToolCall("block_number", mapOf("number" to a))
            CommandKind.UNBLOCK -> if (a.isBlank()) null else ToolCall("unblock_number", mapOf("number" to a))
            CommandKind.UNBLOCK_ALL -> ToolCall("clear_blocked_numbers", emptyMap())
            CommandKind.BLOCK_UNKNOWN -> ToolCall("reject_unknown_callers", mapOf("on" to "true"))
            else -> null
        }
    }

    private fun alarmText(arg: String): String {
        val parts = arg.split(":")
        val hour = parts.getOrNull(0) ?: return arg
        val minute = parts.getOrNull(1)?.toIntOrNull() ?: 0
        return "$hour:" + minute.toString().padStart(2, '0')
    }

    private fun durationText(seconds: Int): String = when {
        seconds % 3600 == 0 -> "${seconds / 3600} hours"
        seconds % 60 == 0 -> "${seconds / 60} minutes"
        else -> "$seconds seconds"
    }

    fun plainNumber(value: Double): String =
        if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

    private fun digits(text: String): String = text.filter { it.isDigit() }
}
