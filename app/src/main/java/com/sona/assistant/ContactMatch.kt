package com.sona.assistant

import java.util.Locale

/** One phone entry from the contacts list. */
data class ContactEntry(val name: String, val number: String)

/** One choice that Sona can call. */
data class ContactOption(val name: String, val number: String)

/** The answer of a contact search. */
sealed class ContactPick {
    data class One(val name: String, val number: String) : ContactPick()

    /** More than one fit, or one close sound match. Sona must ask before calling. */
    data class Options(val options: List<ContactOption>, val fuzzy: Boolean) : ContactPick()

    object None : ContactPick()
}

/**
 * Finds the contact the user asked for. Pure Kotlin so it has unit tests.
 * When two contacts fit, or the name is only a close sound match, it returns a list
 * of choices instead of picking one on its own.
 */
object ContactMatch {

    private const val FUZZY_AT = 0.55
    /** A single close sound match at or above this score can dial without a choice. */
    private const val DIRECT_FUZZY_AT = 0.88
    /** A direct sound match also needs this much plain spelling closeness. */
    private const val DIRECT_RAW_AT = 0.85
    /** Two choices closer than this to each other are treated as ambiguous. */
    private const val MARGIN = 0.10

    fun norm(s: String): String =
        // NFKD plus a letters-only filter also handles accents and non-Latin scripts.
        java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKD)
            .lowercase(Locale.US)
            .map { ch -> if (ch.isLetterOrDigit()) ch else ' ' }
            .joinToString("")
            .replace(Regex("\\s+"), " ")
            .trim()

    /**
     * Normalises a name the way speech engines spell it. Long vowels, breathy letters,
     * and doubled letters are made the same. For example "Reetam", "Ritham", and "Ritam"
     * all become "ritam", and "Ankeet" becomes "ankit".
     */
    fun spokenNorm(s: String): String =
        norm(s).split(" ").joinToString(" ") { raw ->
            val replaced = raw
                .replace("chh", "ch")
                .replace("ph", "f")
                .replace("th", "t")
                .replace("dh", "d")
                .replace("bh", "b")
                .replace("gh", "g")
                .replace("kh", "k")
                .replace("jh", "j")
                .replace("sh", "s")
                .replace("aa", "a")
                .replace("ee", "i")
                .replace("ii", "i")
                .replace("oo", "u")
                .replace("uu", "u")
                .replace("ou", "u")
                .replace("au", "u")
            val out = StringBuilder()
            for (ch in replaced) if (out.isEmpty() || out.last() != ch) out.append(ch)
            out.toString()
        }

    /** Lower is better. Null means this contact does not fit strongly. */
    private fun strongScore(query: String, name: String): Int? {
        val full = spokenNorm(name)
        if (full.isEmpty()) return null
        val words = full.split(" ")
        return when {
            full == query -> 0
            words.any { it == query } -> 1
            full.startsWith(query) -> 2
            words.any { it.startsWith(query) } -> 3
            full.contains(query) -> 4
            else -> null
        }
    }

    private fun distance(a: String, b: String): Int {
        if (a == b) return 0
        var prev = IntArray(b.length + 1) { it }
        for (i in 1..a.length) {
            val cur = IntArray(b.length + 1)
            cur[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                cur[j] = minOf(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + cost)
            }
            prev = cur
        }
        return prev[b.length]
    }

    /**
     * A rough sound pattern: drop vowels, collapse doubled letters, and treat
     * letters that sound alike as the same (w/v, b/p, d/t, g/k, s/z).
     */
    private fun soundPattern(text: String): String {
        val out = StringBuilder()
        for (ch in spokenNorm(text).replace(" ", "")) {
            val c = when (ch) {
                'w' -> 'v'
                'b' -> 'p'
                'd' -> 't'
                'g' -> 'k'
                'z' -> 's'
                'f' -> 'p'
                'q' -> 'k'
                'x' -> 's'
                'c' -> 'k'
                else -> ch
            }
            if (c == 'a' || c == 'e' || c == 'i' || c == 'o' || c == 'u' || c == 'y') continue
            if (out.isEmpty() || out.last() != c) out.append(c)
        }
        return out.toString()
    }

    /** Plain spelling closeness between two spoken-normalized names. 1.0 is the same word. */
    private fun rawSimilarity(query: String, full: String): Double {
        if (full.isEmpty()) return 0.0
        var best = 0.0
        for (part in listOf(full) + full.split(" ")) {
            if (part.length < 2) continue
            val maxLen = maxOf(query.length, part.length)
            val sim = 1.0 - distance(query, part).toDouble() / maxLen
            if (sim > best) best = sim
        }
        return best
    }

    /** 1.0 is the same word, 0.0 is not close. Uses the spoken spelling of both names. */
    private fun similarity(rawQuery: String, name: String): Double {
        val query = spokenNorm(rawQuery)
        val full = spokenNorm(name)
        if (full.isEmpty()) return 0.0
        val best = rawSimilarity(query, full)
        // Long names can be heard with different sounds: compare sound patterns too.
        if (query.length >= 5) {
            val qs = soundPattern(query)
            if (qs.length >= 2) {
                for (part in listOf(full) + full.split(" ")) {
                    if (part.length < 5) continue
                    val ps = soundPattern(part)
                    if (ps.length < 2) continue
                    val maxLen = maxOf(qs.length, ps.length)
                    val sim = (1.0 - distance(qs, ps).toDouble() / maxLen) * 0.95
                    if (sim > best) return sim
                }
            }
        }
        return best
    }

    private fun digitsOf(number: String): String = number.filter { it.isDigit() }

    fun pick(rawQuery: String, contacts: List<ContactEntry>): ContactPick {
        val query = spokenNorm(rawQuery)
        if (query.isEmpty()) return ContactPick.None
        if (query.all { it.isDigit() }) return ContactPick.None

        // Strong matches: exact name, first name, or name starting with the words.
        val strong = ArrayList<Pair<ContactEntry, Int>>()
        for (entry in contacts) {
            val s = strongScore(query, entry.name) ?: continue
            strong.add(entry to s)
        }
        if (strong.isNotEmpty()) {
            val sorted = strong.sortedWith(
                compareBy({ it.second }, { norm(it.first.name) }, { digitsOf(it.first.number) })
            )
            val options = sorted
                .map { ContactOption(it.first.name, it.first.number) to it.second }
                .distinctBy { norm(it.first.name) to digitsOf(it.first.number) }
                .take(5)
            // Call without asking only when one person has an exact name or first-name match.
            // An exact full name also wins over a different contact that only shares the first name.
            // Prefix fits, substring fits, and two numbers for the same name always ask first.
            if (options.size == 1 && options[0].second <= 1) {
                return ContactPick.One(options[0].first.name, options[0].first.number)
            }
            val exact = options.filter { it.second == 0 }
            if (exact.size == 1) {
                return ContactPick.One(exact[0].first.name, exact[0].first.number)
            }
            return ContactPick.Options(options.map { it.first }, fuzzy = false)
        }

        // No strong match. Try close sound matches (for example "Sonnodip" for "Shournodip").
        if (query.length < 3) return ContactPick.None
        val fuzzy = contacts.map { entry -> ContactOption(entry.name, entry.number) to similarity(query, entry.name) }
            .filter { it.second >= FUZZY_AT }
            .sortedByDescending { it.second }
            .distinctBy { norm(it.first.name) to digitsOf(it.first.number) }
        if (fuzzy.isEmpty()) return ContactPick.None
        val top = fuzzy[0]
        val second = fuzzy.getOrNull(1)?.second ?: 0.0
        // One clear sound match can dial at once. Two close matches stay a choice.
        // The plain spelling must also be close, so short names like Kiran and Karan stay a choice.
        if (top.second >= DIRECT_FUZZY_AT &&
            rawSimilarity(query, spokenNorm(top.first.name)) >= DIRECT_RAW_AT &&
            top.second - second >= MARGIN
        ) {
            return ContactPick.One(top.first.name, top.first.number)
        }
        return ContactPick.Options(fuzzy.take(5).map { it.first }, fuzzy = true)
    }
}

enum class PendingKind { CALL, WHATSAPP_CHAT, WHATSAPP_CALL, SMS }

data class PendingChoice(
    val kind: PendingKind,
    val options: List<ContactOption>,
    val text: String = "",
    val lang: String? = null,
    /** Steps already planned before this contact choice. */
    val before: List<PlannedStep> = emptyList(),
    /** Tool calls still to plan after this contact choice. */
    val after: List<ToolCall> = emptyList(),
    /** The name the user spoke, so a chosen contact becomes a saved correction. */
    val query: String = ""
)

/** Remembers the contact choices and what to do with the chosen contact. */
object PendingCall {
    @Volatile
    private var choice: PendingChoice? = null
    private val _choice = kotlinx.coroutines.flow.MutableStateFlow<PendingChoice?>(null)
    /** Lets the screen show tappable choice cards. */
    val choiceFlow: kotlinx.coroutines.flow.StateFlow<PendingChoice?> = _choice

    fun set(
        list: List<ContactOption>,
        kind: PendingKind = PendingKind.CALL,
        text: String = "",
        lang: String? = null,
        before: List<PlannedStep> = emptyList(),
        after: List<ToolCall> = emptyList(),
        query: String = ""
    ) {
        val next = PendingChoice(kind, list, text, lang, before, after, query)
        choice = next
        _choice.value = next
    }

    fun get(): PendingChoice? = choice
    fun clear() {
        choice = null
        _choice.value = null
    }
}

/** Reads the answer to "which one?": first, second, 1, 2, or cancel. */
object CallChoice {

    private val first = setOf(
        "first", "the first", "first one", "the first one", "first option", "option one", "option 1",
        "number one", "number 1", "one", "1", "1st",
        "pehla", "pahla", "pehle", "pahle", "पहला", "पहले", "पहली"
    )
    private val second = setOf(
        "second", "the second", "second one", "the second one", "second option", "option two", "option 2",
        "number two", "number 2", "two", "2", "2nd",
        "doosra", "dusra", "doosre", "dusre", "दूसरा", "दूसरे", "दूसरी"
    )
    private val third = setOf(
        "third", "the third", "third one", "the third one", "third option", "option three", "option 3",
        "number three", "number 3", "three", "3", "3rd",
        "teesra", "tisra", "तीसरा", "तीसरे", "तीसरी"
    )
    private val fourth = setOf("fourth", "four", "4", "4th", "option four", "option 4", "number four", "number 4")
    private val fifth = setOf("fifth", "five", "5", "5th", "option five", "option 5", "number five", "number 5")

    private val cancel = setOf(
        "no", "cancel", "stop", "never mind", "nevermind", "leave it", "forget it", "none",
        "nahi", "nahin", "mat karo", "cancel karo", "रद्द", "नहीं", "रहने दो"
    )

    private val yes = setOf(
        "yes", "yeah", "yep", "ya", "haan", "han", "ha", "ji", "haan ji",
        "ok", "okay", "confirm", "sure", "call", "do it"
    )

    private fun clean(raw: String): String =
        raw.lowercase(Locale.US).trim().trim('.', '!', '?', ',').replace(Regex("\\s+"), " ")

    /** Returns the zero-based option number, or null when the words are not a choice. */
    fun parse(raw: String, count: Int): Int? {
        val t = clean(raw)
        val index = when {
            t in first -> 0
            t in second -> 1
            t in third -> 2
            t in fourth -> 3
            t in fifth -> 4
            else -> return null
        }
        return if (index < count) index else null
    }

    fun isCancel(raw: String): Boolean = clean(raw) in cancel

    /** Dial the option the user chose, or cancel. Null means the words are not a choice. */
    fun decide(raw: String, options: List<ContactOption>): CallDecision? {
        if (options.isEmpty()) return null
        val index = parse(raw, options.size)
        if (index != null) return CallDecision.Dial(options[index])
        if (isCancel(raw)) return CallDecision.Cancel
        val t = clean(raw)
        // When Sona reads one name back to confirm, "yes" accepts it.
        if (options.size == 1 && t in yes) return CallDecision.Dial(options[0])
        // Saying the full contact name again chooses that option, including a spoken variant.
        val nameQuery = ContactMatch.spokenNorm(raw)
        if (nameQuery.isNotEmpty()) {
            val byName = options.filter { ContactMatch.spokenNorm(it.name) == nameQuery }
            if (byName.size == 1) return CallDecision.Dial(byName[0])
        }
        return null
    }
}

sealed class CallDecision {
    data class Dial(val option: ContactOption) : CallDecision()
    object Cancel : CallDecision()
}
