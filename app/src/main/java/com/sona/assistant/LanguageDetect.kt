package com.sona.assistant

import android.content.Context

/**
 * Finds the language of a question from its script. Pure Kotlin, so it has unit tests.
 * Returns null when the script is not one of the 23 languages, or when the text is mixed
 * without a clear winner. A null result means "not sure: use English".
 */
object LanguageDetect {

    private val devanagariGroup = setOf(
        "hi-IN", "mr-IN", "ne-IN", "sa-IN", "kok-IN", "doi-IN", "mai-IN", "brx-IN"
    )
    private val bengaliGroup = setOf("bn-IN", "as-IN", "mni-IN")
    private val arabicGroup = setOf("ur-IN", "ks-IN", "sd-IN")

    private fun scriptOf(codePoint: Int): String? = when (codePoint) {
        in 0x0900..0x097F, in 0xA8E0..0xA8FF -> "devanagari"
        in 0x0980..0x09FF -> "bengali"
        in 0x0A00..0x0A7F -> "gurmukhi"
        in 0x0A80..0x0AFF -> "gujarati"
        in 0x0B00..0x0B7F -> "oriya"
        in 0x0B80..0x0BFF -> "tamil"
        in 0x0C00..0x0C7F -> "telugu"
        in 0x0C80..0x0CFF -> "kannada"
        in 0x0D00..0x0D7F -> "malayalam"
        in 0x0600..0x06FF, in 0x0750..0x077F, in 0x08A0..0x08FF,
        in 0xFB50..0xFDFF, in 0xFE70..0xFEFF -> "arabic"
        in 0x1C50..0x1C7F -> "olchiki"
        in 0xABC0..0xABFF -> "meetei"
        in 0x0041..0x005A, in 0x0061..0x007A, in 0x00C0..0x024F -> "latin"
        else -> null
    }

    /**
     * The language to answer in, or null when unsure.
     * [settingsLanguage] resolves scripts that are shared by more than one language.
     */
    fun detect(text: String, settingsLanguage: String): String? {
        val counts = HashMap<String, Int>()
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            i += Character.charCount(cp)
            if (!Character.isLetter(cp)) continue
            val script = scriptOf(cp) ?: continue
            counts[script] = (counts[script] ?: 0) + 1
        }
        if (counts.isEmpty()) return null
        val top = counts.maxByOrNull { it.value } ?: return null
        // Two scripts with the same count: not sure.
        if (counts.values.count { it == top.value } > 1) return null
        return when (top.key) {
            "latin" -> "en-US"
            "gurmukhi" -> "pa-IN"
            "gujarati" -> "gu-IN"
            "oriya" -> "or-IN"
            "tamil" -> "ta-IN"
            "telugu" -> "te-IN"
            "kannada" -> "kn-IN"
            "malayalam" -> "ml-IN"
            "olchiki" -> "sat-IN"
            "meetei" -> "mni-IN"
            "devanagari" -> if (settingsLanguage in devanagariGroup) settingsLanguage else "hi-IN"
            "bengali" -> if (settingsLanguage in bengaliGroup) settingsLanguage else "bn-IN"
            "arabic" -> if (settingsLanguage in arabicGroup) settingsLanguage else "ur-IN"
            else -> null
        }
    }
}

/** Picks the language for one answer. Settings stays the default for listening and voice. */
object AnswerLanguage {

    /**
     * Same language as the question when the script is sure and the phone has that voice.
     * Latin script, mixed text, and unsure text use the language from Settings.
     * English when the phone has no voice for the language.
     */
    fun forQuestion(c: Context, question: String): String {
        val chosen = Prefs.language(c)
        val detected = LanguageDetect.detect(question, chosen)
        // Latin script and unsure text use the language from Settings.
        val want = if (detected == null || detected == "en-US") chosen else detected
        if (want.startsWith("en")) return "en-US"
        // The voice engine may still be loading. Keep the language; the engine falls back to English.
        if (!SpeechOut.isReady()) return want
        if (SpeechOut.hasVoice(want)) return want
        if (chosen != want && !chosen.startsWith("en") && SpeechOut.hasVoice(chosen)) return chosen
        return "en-US"
    }
}
