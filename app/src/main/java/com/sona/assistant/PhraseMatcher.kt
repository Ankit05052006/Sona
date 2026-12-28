package com.sona.assistant

import java.util.Locale

/** What the words mean. The router decides how to run it. */
enum class CommandKind {
    ROUTINE, STOP, FIND_PHONE,
    BLOCK, BLOCK_UNKNOWN, BLOCK_LIST, UNBLOCK, UNBLOCK_ALL,
    CALL, ANSWER_CALL, END_CALL,
    CAMERA, LOCATION, TORCH_ON, TORCH_OFF,
    VOLUME_UP, VOLUME_DOWN, SILENT, RINGER_ON,
    ALARM, TIMER, TIME, DATE, BATTERY,
    WEATHER, JOKE, MATH,
    PANEL, SEARCH, NAVIGATE, PLAY, PLAY_ON, YOUTUBE_SEARCH,
    WHATSAPP, WHATSAPP_CHAT, WHATSAPP_CALL, OPEN_APP,
    GREETING, HELP
}

data class Command(val kind: CommandKind, val arg: String = "")

/**
 * Turns a sentence into a command. Pure Kotlin: no Android, no network, no device.
 * This is the part that breaks when words change, so it has unit tests.
 */
object PhraseMatcher {

    fun match(raw: String): Command? {
        val plain = raw.lowercase(Locale.US).trim()
        val t = normalize(raw)

        fun has(vararg words: String) = words.any { t.contains(it) }

        // routines first: one sentence, many actions
        Routines.find(t)?.let { return Command(CommandKind.ROUTINE, it.name) }

        if (t == "stop" || t == "stop talking" || t == "quiet" || t == "cancel" || t == "shut up") {
            return Command(CommandKind.STOP)
        }

        // --- find my phone ---
        if (Regex("\\b(where (are|r) (you|u)|find my (phone|mobile)|where('s| is) my (phone|mobile))\\b")
                .containsMatchIn(t)
        ) return Command(CommandKind.FIND_PHONE)

        // --- blocked numbers ---
        if (has("blocked numbers", "block list", "blocked list")) return Command(CommandKind.BLOCK_LIST)
        if (has("unblock") && has("all", "everything")) return Command(CommandKind.UNBLOCK_ALL)
        if (has("unblock")) {
            return Command(CommandKind.UNBLOCK, firstNumber(t) ?: "")
        }
        if (has("block") && has("unknown", "private")) return Command(CommandKind.BLOCK_UNKNOWN)
        if (has("block")) return Command(CommandKind.BLOCK, firstNumber(t) ?: "")

        // --- calls ---
        if (has("reject", "decline", "hang up", "cut the call", "cut call", "disconnect", "end the call", "end call")) {
            return Command(CommandKind.END_CALL)
        }
        if (has("answer", "pick up") && has("call", "phone")) return Command(CommandKind.ANSWER_CALL)
        Regex("^(?:call|dial|phone)\\s+(.+?)\\s+(?:on|via|using)\\s+whatsapp$").find(t)?.let {
            return Command(CommandKind.WHATSAPP_CALL, it.groupValues[1].trim())
        }
        Regex("^(?:whatsapp|wa)\\s+call\\s+(.+)$").find(t)?.let {
            return Command(CommandKind.WHATSAPP_CALL, it.groupValues[1].trim())
        }
        Regex("^(?:call|dial|phone)\\s+(.+)$").find(t)?.let {
            return Command(CommandKind.CALL, it.groupValues[1].trim())
        }

        // --- camera ---
        if (!AppMatch.isGallery(t) && has("photo", "picture", "selfie", "camera"))
            return Command(CommandKind.CAMERA)

        // --- location ---
        if (has("where am i", "my location", "current location", "gps location") || t == "location")
            return Command(CommandKind.LOCATION)

        // --- flashlight ---
        if (has("flashlight", "torch")) {
            val on = !has("off", "close", "stop")
            return Command(if (on) CommandKind.TORCH_ON else CommandKind.TORCH_OFF)
        }

        // --- sound ---
        if (has("volume") || has("louder") || has("quieter")) {
            val up = !has("down", "lower", "quieter", "less")
            return Command(if (up) CommandKind.VOLUME_UP else CommandKind.VOLUME_DOWN)
        }
        if (has("silent", "mute", "do not disturb")) return Command(CommandKind.SILENT)
        if (has("ringer on", "sound on", "loud mode")) return Command(CommandKind.RINGER_ON)

        // --- alarm ---
        if (has("alarm")) {
            val m = Regex("(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").find(t)
                ?: return Command(CommandKind.ALARM)
            var hour = m.groupValues[1].toIntOrNull() ?: return Command(CommandKind.ALARM)
            val minute = m.groupValues[2].toIntOrNull() ?: 0
            val suffix = m.groupValues[3]
            if (suffix == "pm" && hour < 12) hour += 12
            if (suffix == "am" && hour == 12) hour = 0
            if (hour > 23 || minute > 59) return Command(CommandKind.ALARM)
            return Command(CommandKind.ALARM, "$hour:$minute")
        }

        // --- timer ---
        if (has("timer", "countdown")) {
            val m = Regex("(\\d+)\\s*(hour|hr|minute|min|second|sec)").find(t)
                ?: return Command(CommandKind.TIMER)
            val n = m.groupValues[1].toIntOrNull() ?: 1
            val seconds = when {
                m.groupValues[2].startsWith("h") -> n * 3600
                m.groupValues[2].startsWith("m") -> n * 60
                else -> n
            }
            return Command(CommandKind.TIMER, seconds.toString())
        }

        // --- weather, jokes, sums (no model key needed) ---
        if (has("weather", "forecast", "temperature outside", "how hot", "how cold")) {
            return Command(CommandKind.WEATHER, weatherPlace(t))
        }
        if (has("joke", "make me laugh", "something funny")) return Command(CommandKind.JOKE)
        if (MathEval.isMath(t)) return Command(CommandKind.MATH, t)

        // --- simple info ---
        if (has("what time", "the time")) return Command(CommandKind.TIME)
        if (has("what date", "what day", "today's date", "todays date", "today date", "current date", "what's the date", "whats the date", "what is the date") ||
            t == "date" || t == "the date" || t == "date today"
        ) return Command(CommandKind.DATE)
        if (has("battery")) return Command(CommandKind.BATTERY)

        // --- panels ---
        if (has("wifi", "wi-fi")) return Command(CommandKind.PANEL, "wifi")
        if (has("bluetooth")) return Command(CommandKind.PANEL, "bluetooth")
        if (has("airplane mode", "flight mode")) return Command(CommandKind.PANEL, "airplane")
        if (has("internet")) return Command(CommandKind.PANEL, "internet")
        if (t == "settings" || t == "open settings") return Command(CommandKind.PANEL, "settings")

        // --- intent style commands ---
        // YouTube search: "open the latest episode of Shinchan in YouTube", "play X on YouTube".
        Regex("^(?:open|play|search|find|show)\\s+(.+?)\\s+(?:on|in)\\s+(?:the\\s+)?youtube(?:\\s+app)?$").find(t)?.let {
            val q = it.groupValues[1].trim().removePrefix("for ").trim()
            return Command(CommandKind.YOUTUBE_SEARCH, q)
        }
        Regex("^search\\s+(?:on\\s+)?youtube\\s+(?:for\\s+)?(.+)$").find(t)?.let {
            return Command(CommandKind.YOUTUBE_SEARCH, it.groupValues[1].trim())
        }
        Regex("^youtube\\s+search\\s+(?:for\\s+)?(.+)$").find(t)?.let {
            return Command(CommandKind.YOUTUBE_SEARCH, it.groupValues[1].trim())
        }
        Regex("^(?:open|play)\\s+youtube\\s+(?:and\\s+)?search\\s+(?:for\\s+)?(.+)$").find(t)?.let {
            return Command(CommandKind.YOUTUBE_SEARCH, it.groupValues[1].trim())
        }
        Regex("^(?:search|google)\\s+(?:for\\s+)?(.+)$").find(t)?.let {
            return Command(CommandKind.SEARCH, it.groupValues[1].trim())
        }
        Regex("^(?:navigate|directions|take me)\\s+(?:to\\s+)?(.+)$").find(t)?.let {
            return Command(CommandKind.NAVIGATE, it.groupValues[1].trim())
        }
        Regex("^(?:play|listen to)\\s+(.+?)\\s+(?:on|in)\\s+(.+)$").find(t)?.let {
            val song = it.groupValues[1].trim()
            val app = it.groupValues[2].trim().removePrefix("the ").trim()
            return Command(CommandKind.PLAY_ON, song + "|||" + app)
        }
        Regex("^play\\s+(.+)$").find(t)?.let {
            return Command(CommandKind.PLAY, it.groupValues[1].trim())
        }

        // --- open app (before the WhatsApp hint, so "open WhatsApp" opens it) ---
        Regex("^(?:open|launch|start)\\s+(.+)$").find(t)?.let {
            return Command(CommandKind.OPEN_APP, it.groupValues[1].trim())
        }
        Regex("^(?:whatsapp|wa)\\s+(.+)$").find(t)?.let {
            return Command(CommandKind.WHATSAPP_CHAT, it.groupValues[1].trim())
        }
        Regex("^(?:message|text|msg)\\s+(.+?)\\s+(?:on|via)\\s+whatsapp$").find(t)?.let {
            return Command(CommandKind.WHATSAPP_CHAT, it.groupValues[1].trim())
        }
        Regex("^(?:message|text|msg)\\s+(.+)$").find(t)?.let {
            return Command(CommandKind.WHATSAPP_CHAT, it.groupValues[1].trim())
        }
        if (has("whatsapp", "message")) return Command(CommandKind.WHATSAPP)

        // --- small talk that should not cost a model call ---
        if (t.startsWith("hello") || t.startsWith("hi ") || t == "hi" || t.startsWith("hey")) {
            return Command(CommandKind.GREETING)
        }
        if (plain.contains("what can you do") || has("your commands", "help")) {
            return Command(CommandKind.HELP)
        }

        return null
    }

    /** Drops filler words so "hey sona, could you please open the camera" still works. */
    fun normalize(raw: String): String {
        var s = raw.lowercase(Locale.US).trim().trim('.', '!', '?', ',')
        val fillers = listOf(
            "hey sona", "ok sona", "okay sona", "sona", "please",
            "could you", "can you", "would you", "will you", "for me"
        )
        fillers.forEach { s = s.replace(it, " ") }
        // A comma left after "Hey Sona," must not block commands that start with a word.
        return s.replace(',', ' ').replace(Regex("\\s+"), " ").trim()
    }

    private fun firstNumber(text: String): String? =
        Regex("\\+?\\d[\\d\\s-]{2,}").find(text)?.value?.trim()

    /** Pulls the city out of "weather in Delhi today" or "Delhi weather". */
    private fun weatherPlace(t: String): String {
        val tail = Regex("""(?:weather|forecast|temperature|how hot is it|how cold is it|how hot|how cold)\s+(?:in|at|for|of)\s+(.+)$""")
            .find(t)?.groupValues?.get(1).orEmpty()
        val place = if (tail.isNotBlank()) tail else {
            Regex("""^(.+?)\s+(?:weather|forecast)$""").find(t)?.groupValues?.get(1).orEmpty()
                .replace(
                    Regex("""^(?:what is the|what is|what's the|what's|whats the|whats|how is the|how is|how's the|how's|tell me the|tell me)(?:\s+|$)"""),
                    ""
                )
                .let { if (it == "the") "" else it }
        }
        return place
            .replace(Regex("""\b(today|now|right now|currently|please)\b"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }
}
