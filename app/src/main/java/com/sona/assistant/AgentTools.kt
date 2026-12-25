package com.sona.assistant

import java.util.Locale

/** How risky a tool action is. Medium and high risk actions need a yes first. */
enum class RiskLevel { LOW, MEDIUM, HIGH }

enum class ParamType { TEXT, NUMBER, BOOL, ENUM }

data class ToolParam(
    val name: String,
    val type: ParamType,
    val required: Boolean = true,
    val description: String = "",
    val choices: List<String> = emptyList()
)

/** One action Sona can run. The model may ask for it, but only a valid call runs. */
data class ToolSpec(
    val name: String,
    val description: String,
    val params: List<ToolParam>,
    val permission: String,
    val risk: RiskLevel
) {
    /** True when the user must confirm before Sona runs this tool. */
    val needsConfirm: Boolean get() = risk != RiskLevel.LOW
}

data class ToolCall(val name: String, val args: Map<String, String>)

sealed class ToolCheck {
    data class Ok(val call: ToolCall) : ToolCheck()
    data class Rejected(val reason: String) : ToolCheck()
}

/**
 * The complete list of Sona's actions. Pure Kotlin, unit-tested.
 * Every tool states its name, parameters, needed permission and risk level.
 * There is no payment or bank tool, so the model cannot ask Sona to move money.
 */
object ToolRegistry {
    const val PERM_NONE = "none"
    const val PERM_CONTACTS = "android.permission.READ_CONTACTS"
    const val PERM_CALL = "android.permission.CALL_PHONE"
    const val PERM_ANSWER = "android.permission.ANSWER_PHONE_CALLS"
    const val PERM_END = "android.permission.ANSWER_PHONE_CALLS and android.permission.READ_PHONE_STATE"
    const val PERM_LOCATION =
        "android.permission.ACCESS_FINE_LOCATION or android.permission.ACCESS_COARSE_LOCATION"
    const val PERM_CALENDAR = "android.permission.READ_CALENDAR"
    const val PERM_WRITE_SETTINGS = "android.permission.WRITE_SETTINGS"
    const val PERM_NOTIFICATION_ACCESS = "notification listener access"

    private fun t(name: String, description: String) =
        ToolParam(name, ParamType.TEXT, description = description)

    private fun opt(name: String, description: String) =
        ToolParam(name, ParamType.TEXT, required = false, description = description)

    val all: List<ToolSpec> = listOf(
        ToolSpec("open_app", "Open an app from Sona's fixed app list.",
            listOf(t("app", "App name, for example WhatsApp or Gmail.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("open_camera", "Open the phone's camera app for a photo, selfie or video.",
            listOf(ToolParam("mode", ParamType.ENUM, required = false,
                description = "photo, selfie or video. Default is photo.",
                choices = listOf("photo", "selfie", "video"))), PERM_NONE, RiskLevel.LOW),
        ToolSpec("call_contact", "Start a phone call to a contact name or phone number.",
            listOf(t("contact", "Contact name or phone number.")), PERM_CONTACTS + " and " + PERM_CALL, RiskLevel.HIGH),
        ToolSpec("message_whatsapp",
            "Open a WhatsApp chat with a contact. Sona types the text but never sends it.",
            listOf(t("contact", "Contact name or phone number."), opt("message", "Text to type in the chat.")),
            PERM_CONTACTS, RiskLevel.HIGH),
        ToolSpec("answer_call", "Answer the incoming call.", emptyList(), PERM_ANSWER, RiskLevel.HIGH),
        ToolSpec("end_call", "End the current call.", emptyList(), PERM_END, RiskLevel.HIGH),
        ToolSpec("block_number", "Block calls that start with a number or prefix.",
            listOf(t("number", "At least three digits.")), PERM_NONE, RiskLevel.HIGH),
        ToolSpec("unblock_number", "Remove a number or prefix from the block list.",
            listOf(t("number", "Digits to unblock.")), PERM_NONE, RiskLevel.MEDIUM),
        ToolSpec("clear_blocked_numbers", "Unblock all blocked numbers.", emptyList(), PERM_NONE, RiskLevel.HIGH),
        ToolSpec("reject_unknown_callers", "Turn reject unknown callers on or off.",
            listOf(ToolParam("on", ParamType.BOOL, description = "true to reject unknown callers.")),
            PERM_NONE, RiskLevel.MEDIUM),
        ToolSpec("flashlight", "Turn the flashlight on or off.",
            listOf(ToolParam("on", ParamType.BOOL, description = "true for on, false for off.")),
            PERM_NONE, RiskLevel.LOW),
        ToolSpec("volume", "Make the media volume one step louder or quieter.",
            listOf(ToolParam("direction", ParamType.ENUM, description = "up or down.",
                choices = listOf("up", "down"))), PERM_NONE, RiskLevel.LOW),
        ToolSpec("set_ringer", "Change the ringer mode.",
            listOf(ToolParam("mode", ParamType.ENUM, description = "silent or normal.",
                choices = listOf("silent", "normal"))), PERM_NONE, RiskLevel.MEDIUM),
        ToolSpec("set_alarm", "Set an alarm in the phone's alarm app.",
            listOf(t("time", "Time, for example 6:30 pm or 18:00.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("set_timer", "Start a timer.",
            listOf(t("duration", "Length, for example 5 minutes.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("set_reminder", "Save a reminder that rings at a time.",
            listOf(t("when", "Time, for example at 7 pm, in 20 minutes or tomorrow at 8 am."),
                t("message", "What to remind about.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("list_reminders", "List saved reminders.", emptyList(), PERM_NONE, RiskLevel.LOW),
        ToolSpec("edit_reminder", "Change a saved reminder.",
            listOf(ToolParam("index", ParamType.NUMBER, description = "Reminder number from the list."),
                t("change", "New time or new text, for example 8 pm or buy milk.")),
            PERM_NONE, RiskLevel.LOW),
        ToolSpec("delete_reminder", "Delete one saved reminder.",
            listOf(ToolParam("index", ParamType.NUMBER, description = "Reminder number from the list.")),
            PERM_NONE, RiskLevel.HIGH),
        ToolSpec("delete_all_reminders", "Delete every saved reminder.", emptyList(), PERM_NONE, RiskLevel.HIGH),
        ToolSpec("weather", "Read the weather for a city or for the last city.",
            listOf(opt("city", "City name, for example Delhi.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("joke", "Tell a joke.", emptyList(), PERM_NONE, RiskLevel.LOW),
        ToolSpec("calculate", "Work out a sum, percentage or conversion.",
            listOf(t("expression", "For example 12 + 8 or 15% of 200.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("web_search", "Open a web search.",
            listOf(t("query", "Words to search for.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("navigate", "Open a map to a place.",
            listOf(t("place", "Place name or address.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("play_music", "Play or search a song.",
            listOf(t("query", "Song name."), opt("app", "App name, for example Spotify.")),
            PERM_NONE, RiskLevel.LOW),
        ToolSpec("youtube_search", "Search YouTube.",
            listOf(t("query", "Words to search on YouTube.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("time", "Read the current time.", emptyList(), PERM_NONE, RiskLevel.LOW),
        ToolSpec("date", "Read today's date.", emptyList(), PERM_NONE, RiskLevel.LOW),
        ToolSpec("battery", "Read the battery level.", emptyList(), PERM_NONE, RiskLevel.LOW),
        ToolSpec("location", "Read the phone's last known location.", emptyList(), PERM_LOCATION, RiskLevel.LOW),
        ToolSpec("save_note", "Save a note on the phone.",
            listOf(t("text", "Text of the note.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("log_expense", "Log money spent on an item.",
            listOf(ToolParam("amount", ParamType.NUMBER, description = "Amount in rupees."),
                opt("item", "What the money was spent on.")), PERM_NONE, RiskLevel.MEDIUM),
        // Phase 4 tools.
        ToolSpec("add_calendar_event", "Open the calendar app with a new event filled in for the user to save.",
            listOf(t("title", "Event title, for example Dentist."),
                t("when", "Time, for example tomorrow at 5 pm or 18:00.")),
            PERM_NONE, RiskLevel.MEDIUM),
        ToolSpec("read_calendar", "Read calendar events for today, tomorrow or this week.",
            listOf(opt("day", "today, tomorrow or this week.")),
            PERM_CALENDAR, RiskLevel.LOW),
        ToolSpec("media_control", "Pause, resume, skip or stop the music that is playing.",
            listOf(ToolParam("action", ParamType.ENUM, description = "play_pause, next, previous or stop.",
                choices = listOf("play_pause", "next", "previous", "stop"))), PERM_NONE, RiskLevel.LOW),
        ToolSpec("send_sms", "Open the SMS app with a contact and the text typed in. Sona never taps send.",
            listOf(t("contact", "Contact name or phone number."), opt("message", "Text to type in the message.")),
            PERM_CONTACTS, RiskLevel.HIGH),
        ToolSpec("set_brightness", "Change the screen brightness. Needs Modify system settings access.",
            listOf(t("level", "up, down, max or a number from 0 to 100.")),
            PERM_WRITE_SETTINGS, RiskLevel.MEDIUM),
        ToolSpec("read_notifications", "Read the current notifications aloud.",
            emptyList(), PERM_NOTIFICATION_ACCESS, RiskLevel.LOW),
        ToolSpec("reply_notification", "Reply to a notification that has a reply button.",
            listOf(t("contact", "Name or app from the notification."),
                t("message", "Text of the reply.")),
            PERM_NOTIFICATION_ACCESS, RiskLevel.HIGH),
        ToolSpec("save_routine", "Save a routine the user made, with up to five steps.",
            listOf(t("name", "Short routine name, for example party mode."),
                t("steps", "The steps, for example silent and flashlight off.")),
            PERM_NONE, RiskLevel.MEDIUM),
        ToolSpec("run_routine", "Run a saved routine by name.",
            listOf(t("name", "Routine name.")), PERM_NONE, RiskLevel.MEDIUM),
        ToolSpec("list_routines", "List the saved routines.", emptyList(), PERM_NONE, RiskLevel.LOW),
        ToolSpec("delete_routine", "Delete a routine the user made.",
            listOf(t("name", "Routine name.")), PERM_NONE, RiskLevel.HIGH),
        ToolSpec("web_answer", "Look up a quick fact on the web and give the source.",
            listOf(t("query", "Words to look up.")), PERM_NONE, RiskLevel.LOW),
        ToolSpec("translate", "Translate a short text into a language.",
            listOf(t("text", "Text to translate."),
                t("language", "Target language, for example Hindi.")),
            PERM_NONE, RiskLevel.LOW),
    )

    private val byName: Map<String, ToolSpec> = all.associateBy { it.name }

    fun find(name: String): ToolSpec? = byName[name]

    fun names(): List<String> = all.map { it.name }

    /** Checks a model tool call. Unknown tools, missing values and bad types are rejected. */
    fun validate(name: String, rawArgs: Map<String, String>): ToolCheck {
        val spec = find(name) ?: return ToolCheck.Rejected("I do not have a tool called $name.")
        val clean = HashMap<String, String>()
        for ((key, value) in rawArgs) {
            if (spec.params.none { it.name == key }) {
                return ToolCheck.Rejected("Unexpected value $key for $name.")
            }
            val v = value.trim()
            if (v.length > 500 || v.any { it == '\n' || it == '\r' || it.code < 32 }) {
                return ToolCheck.Rejected("Bad value for $key.")
            }
            clean[key] = v
        }
        for (p in spec.params) {
            val v = clean[p.name]
            if (v.isNullOrBlank()) {
                if (p.required) return ToolCheck.Rejected("Missing ${p.name} for $name.")
                clean.remove(p.name)
                continue
            }
            when (p.type) {
                ParamType.NUMBER ->
                    if (v.toDoubleOrNull() == null) return ToolCheck.Rejected("${p.name} must be a number.")
                ParamType.BOOL -> {
                    val b = when (v.lowercase(Locale.US)) {
                        "true", "yes", "on" -> "true"
                        "false", "no", "off" -> "false"
                        else -> return ToolCheck.Rejected("${p.name} must be true or false.")
                    }
                    clean[p.name] = b
                }
                ParamType.ENUM -> {
                    val l = v.lowercase(Locale.US)
                    if (l !in p.choices) {
                        return ToolCheck.Rejected("${p.name} must be one of ${p.choices.joinToString(", ")}.")
                    }
                    clean[p.name] = l
                }
                ParamType.TEXT -> clean[p.name] = v
            }
        }
        return ToolCheck.Ok(ToolCall(name, clean))
    }

    /** OpenAI-compatible function schemas, sent with a model request. */
    fun jsonSchema(): String {
        val tools = all.joinToString(",") { spec ->
            val props = spec.params.joinToString(",") { p ->
                val type = when (p.type) {
                    ParamType.NUMBER -> "number"
                    ParamType.BOOL -> "boolean"
                    else -> "string"
                }
                val enum = if (p.choices.isEmpty()) ""
                else ",\"enum\":[" + p.choices.joinToString(",") { "\"${esc(it)}\"" } + "]"
                "\"${esc(p.name)}\":{\"type\":\"$type\"$enum,\"description\":\"${esc(p.description)}\"}"
            }
            val required = spec.params.filter { it.required }
                .joinToString(",") { "\"${esc(it.name)}\"" }
            "{\"type\":\"function\",\"function\":{\"name\":\"${esc(spec.name)}\"," +
                "\"description\":\"${esc(spec.description)}\"," +
                "\"parameters\":{\"type\":\"object\",\"properties\":{$props},\"required\":[$required]}}}"
        }
        return "[$tools]"
    }

    /** One short sentence that says what this call will do. */
    fun describe(call: ToolCall): String {
        val a = call.args
        return when (call.name) {
            "call_contact" -> "Call ${a["contact"].orEmpty()}."
            "message_whatsapp" -> {
                val text = a["message"].orEmpty()
                if (text.isBlank()) "Open WhatsApp chat with ${a["contact"].orEmpty()}."
                else "Send this WhatsApp message to ${a["contact"].orEmpty()}: $text."
            }
            "answer_call" -> "Answer the call."
            "end_call" -> "End the call."
            "block_number" -> "Block calls that start with ${a["number"].orEmpty()}."
            "unblock_number" -> "Unblock ${a["number"].orEmpty()}."
            "clear_blocked_numbers" -> "Unblock all numbers."
            "reject_unknown_callers" ->
                if (a["on"] == "true") "Reject calls from unknown numbers."
                else "Stop rejecting calls from unknown numbers."
            "set_ringer" ->
                if (a["mode"] == "silent") "Switch the phone to silent." else "Turn the ringer on."
            "delete_reminder" -> "Delete reminder ${a["index"].orEmpty()}."
            "delete_all_reminders" -> "Delete all reminders."
            "log_expense" -> {
                val item = a["item"].orEmpty().ifBlank { "expense" }
                "Log ${a["amount"].orEmpty()} rupees for $item."
            }
            "set_alarm" -> "Set an alarm for ${a["time"].orEmpty()}."
            "open_camera" -> when (a["mode"].orEmpty()) {
                "selfie" -> "Open the camera for a selfie."
                "video" -> "Open the video camera."
                else -> "Open the camera."
            }
            "add_calendar_event" ->
                "Add ${a["title"].orEmpty()} to the calendar at ${a["when"].orEmpty()}."
            "read_calendar" -> "Read your calendar for ${a["day"].orEmpty().ifBlank { "today" }}."
            "media_control" -> when (a["action"].orEmpty()) {
                "next" -> "Skip to the next track."
                "previous" -> "Go to the previous track."
                "stop" -> "Stop the music."
                else -> "Play or pause the music."
            }
            "send_sms" -> {
                val text = a["message"].orEmpty()
                if (text.isBlank()) "Open a text message to ${a["contact"].orEmpty()}."
                else "Open a text message to ${a["contact"].orEmpty()} with this text typed in: $text."
            }
            "set_brightness" -> "Change the screen brightness to ${a["level"].orEmpty()}."
            "read_notifications" -> "Read your notifications."
            "reply_notification" ->
                "Reply to ${a["contact"].orEmpty()}: ${a["message"].orEmpty()}."
            "save_routine" -> "Save the routine ${a["name"].orEmpty()}."
            "run_routine" -> "Run the routine ${a["name"].orEmpty()}."
            "list_routines" -> "List your routines."
            "delete_routine" -> "Delete the routine ${a["name"].orEmpty()}."
            "web_answer" -> "Look up ${a["query"].orEmpty()} on the web."
            "translate" -> "Translate ${a["text"].orEmpty()} into ${a["language"].orEmpty()}."
            else -> call.name.replace('_', ' ').replaceFirstChar { it.titlecase(Locale.US) } + "."
        }
    }

    /** The spoken and shown question for a yes or cancel. */
    fun confirmQuestion(calls: List<ToolCall>): String {
        if (calls.isEmpty()) return "Say yes or cancel."
        if (calls.size == 1) return describe(calls[0]) + " Say yes or cancel."
        return "I will do this: " + calls.joinToString(" ") { describe(it) } + " Say yes or cancel."
    }

    private fun esc(text: String): String = text
        .replace("\\", "\\\\")
        .replace("\"", "\\\"")
        .replace("\n", " ")
        .replace("\r", " ")
}
