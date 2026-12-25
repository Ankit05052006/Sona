package com.sona.assistant

import java.util.Locale

/** One screen brightness change. */
sealed class BrightnessCmd {
    object Up : BrightnessCmd()
    object Down : BrightnessCmd()
    object Max : BrightnessCmd()
    data class Set(val percent: Int) : BrightnessCmd()
}

/**
 * Reads "brightness up", "dim screen", "max brightness" and "set brightness to 60%".
 * Pure Kotlin, so it has unit tests. Percent is clamped to 0 to 100.
 */
object BrightnessWords {

    fun parse(raw: String): BrightnessCmd? {
        val t = raw.lowercase(Locale.US).trim().trimEnd('.', '!', '?').replace(Regex("\\s+"), " ")
        val mentions = t.contains("brightness") ||
            Regex("\\b(brighter|dimmer|dim the screen|dim screen)\\b").containsMatchIn(t)
        if (!mentions) return null
        Regex("(\\d{1,3})\\s*%?").find(t)?.let { m ->
            val n = m.groupValues[1].toIntOrNull()
            if (n != null && (t.contains("brightness") || t.contains("screen"))) {
                return BrightnessCmd.Set(n.coerceIn(0, 100))
            }
        }
        return when {
            Regex("\\b(max|maximum|full)\\b").containsMatchIn(t) -> BrightnessCmd.Max
            Regex("\\b(down|lower|less|dim|dimmer|decrease)\\b").containsMatchIn(t) -> BrightnessCmd.Down
            Regex("\\b(up|higher|more|increase|brighter)\\b").containsMatchIn(t) -> BrightnessCmd.Up
            else -> null
        }
    }

    /** The tool value: up, down, max or a number from 0 to 100. */
    fun key(cmd: BrightnessCmd): String = when (cmd) {
        BrightnessCmd.Up -> "up"
        BrightnessCmd.Down -> "down"
        BrightnessCmd.Max -> "max"
        is BrightnessCmd.Set -> cmd.percent.toString()
    }

    fun parseKey(level: String): BrightnessCmd? {
        val t = level.trim().lowercase(Locale.US)
        return when (t) {
            "up" -> BrightnessCmd.Up
            "down" -> BrightnessCmd.Down
            "max", "maximum", "full" -> BrightnessCmd.Max
            else -> t.toIntOrNull()?.let { BrightnessCmd.Set(it.coerceIn(0, 100)) }
        }
    }
}
