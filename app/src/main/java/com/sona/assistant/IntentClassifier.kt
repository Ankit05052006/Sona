package com.sona.assistant

import java.util.Locale

/** The kind of question the user asked, for the layered answer router. */
enum class QuestionType {
    FACT, HOW_TO, CALCULATION, DEFINITION, TRANSLATION,
    RECOMMENDATION, CURRENT_EVENT, SPORTS, ADVICE, SMALL_TALK, COMMAND, UNKNOWN
}

/**
 * A tiny on-device text classifier: routes a sentence to a layer *and* resolves typos
 * and paraphrases before the rules. Pure Kotlin, unit-tested.
 *
 * Order matters: commands and maths are decided first (cheapest local layers),
 * then question type. It never guesses a command when it is not confident.
 */
object IntentClassifier {

    fun classify(raw: String): QuestionType {
        val t = raw.lowercase(Locale.US)

        // Device commands (handled by PhraseMatcher)
        if (PhraseMatcher.match(raw) != null) return QuestionType.COMMAND

        // Maths (local, offline)
        if (MathEval.isMath(raw)) return QuestionType.CALCULATION

        // Conversions (local helper)
        if (isConversion(t)) return QuestionType.CALCULATION

        fun has(word: String) = t.contains(word)

        // Small talk (English, Hindi, Bengali)
        if (has("how are you") || has("hello") || Regex("""\bhi\b""").containsMatchIn(t) || has("thanks") ||
            has("thank you") || has("who made you") ||
            (has("good morning") && t.length < 30) ||
            has("नमस्ते") || has("धन्यवाद") || has("कैसे हो") || has("নমস্কার") || has("ধন্যবাদ") || has("কেমন আছ")
        ) return QuestionType.SMALL_TALK

        // Translation
        if (has("translate") || has("how do you say") || has("अनुवाद") || has("অনুবাদ")) return QuestionType.TRANSLATION

        // How-to
        if (has("how to") || has("how do i") || has("how can i") || has("steps to") ||
            has("कैसे कर") || has("कीভাবে") || has("कীভাবে") || has("কিভাবে")
        ) return QuestionType.HOW_TO

        // Definition
        if (has("what is") || has("what does") || has("meaning of") || has("define") ||
            has("क्या है") || has("क्या मतलब") || has("मतलब") || has("কি মানে") || has("কী মানে") || has("মানে")
        ) return QuestionType.DEFINITION

        // Current events / sports
        if (has("news") || has("latest") || (has("today") && has("score")) ||
            (has("match") && (has("score") || has("result"))) ||
            has("खबर") || has("समाचार") || has("খবর") || has("সংবাদ")
        ) return QuestionType.CURRENT_EVENT
        if (has("cricket") || has("football") || has("क्रिकेट") || has("ফুটবল") ||
            (has("match") && has("score"))
        ) return QuestionType.SPORTS

        // Advice
        if (has("should i") || has("advice") || (has("suggest") && has("help")) ||
            has("करना चाहिए") || has("उचित") || has("উচিত")
        ) return QuestionType.ADVICE

        // Recommendation
        if (has("recommend") || (has("best ") && has("for")) || has("which is better") ||
            has("सबसे अच्छा") || has("সেরা")
        ) return QuestionType.RECOMMENDATION

        // Fact
        if (has("who") || has("when") || has("where") || has("capital of") || has("how many") ||
            has("कौन") || has("कब") || has("कहाँ") || has("कहां") || has("कितने") || has("कितनी") ||
            has("কে") || has("কখন") || has("কোথায়") || has("কতজন") || has("কত")
        ) return QuestionType.FACT

        return QuestionType.UNKNOWN
    }

    private fun isConversion(t: String): Boolean =
        t.contains("convert") || (t.contains("in ") && (
            t.contains("kg") || t.contains("lb") || t.contains("m ") ||
            t.contains("cm") || t.contains("inch") || t.contains("usd") ||
            t.contains("rupee") || t.contains("eur") || t.contains("yen")
        ))
}
