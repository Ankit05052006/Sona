package com.sona.assistant

/** One sentence that runs several actions, like "good night". */
data class Routine(val name: String, val keys: List<String>, val reply: String, val commands: List<String>)

object Routines {

    val all = listOf(
        Routine(
            name = "Good night",
            keys = listOf("good night", "goodnight", "night mode", "time to sleep"),
            reply = "Good night.",
            commands = listOf("silent", "flashlight off", "set an alarm for 7", "volume down")
        ),
        Routine(
            name = "Good morning",
            keys = listOf("good morning", "morning mode", "wake up mode"),
            reply = "Good morning.",
            commands = listOf("ringer on", "flashlight off", "battery")
        ),
        Routine(
            name = "Driving",
            keys = listOf("driving mode", "i am driving", "im driving", "i'm driving"),
            reply = "Driving mode.",
            commands = listOf("volume up", "flashlight off", "bluetooth")
        ),
        Routine(
            name = "Movie mode",
            keys = listOf("movie mode", "movie time", "cinema mode"),
            reply = "Movie mode.",
            commands = listOf("silent", "flashlight off", "volume up")
        ),
    )

    fun names(): List<String> = all.map { it.name }

    fun byName(name: String): Routine? = all.firstOrNull { it.name == name }

    /** Null when the sentence is not a routine. */
    fun find(text: String): Routine? =
        all.firstOrNull { routine -> routine.keys.any { key -> text.contains(key) } }
}
