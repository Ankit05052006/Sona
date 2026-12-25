package com.sona.assistant

import java.util.Locale

/** One simple screen action for the direct-build screen agent. */
sealed class ScreenCmd {
    data class Tap(val label: String) : ScreenCmd()
    object ScrollDown : ScreenCmd()
    object ScrollUp : ScreenCmd()
    object Back : ScreenCmd()
    object Home : ScreenCmd()
}

/**
 * Reads "tap Send", "scroll down", "go back" and "go home".
 * Pure Kotlin, so it has unit tests.
 */
object ScreenText {

    fun parse(raw: String): ScreenCmd? {
        val t = raw.trim().trimEnd('.', '!', '?')
        Regex("^(?:tap|click|press)\\s+(?:on\\s+)?(?:the\\s+)?(.+?)(?:\\s+button)?$", RegexOption.IGNORE_CASE)
            .find(t)?.let { m ->
                val label = m.groupValues[1].trim().trim('"', '\'')
                if (label.isNotBlank()) return ScreenCmd.Tap(label)
            }
        return when (t.lowercase(Locale.US)) {
            "scroll down", "scroll", "page down" -> ScreenCmd.ScrollDown
            "scroll up", "page up" -> ScreenCmd.ScrollUp
            "go back", "back" -> ScreenCmd.Back
            "go home", "home screen" -> ScreenCmd.Home
            else -> null
        }
    }

    fun describe(cmd: ScreenCmd): String = when (cmd) {
        is ScreenCmd.Tap -> "Tap ${cmd.label}."
        ScreenCmd.ScrollDown -> "Scroll down."
        ScreenCmd.ScrollUp -> "Scroll up."
        ScreenCmd.Back -> "Go back."
        ScreenCmd.Home -> "Go to the home screen."
    }

    fun confirmQuestion(cmd: ScreenCmd): String = describe(cmd) + " Say yes or cancel."
}
