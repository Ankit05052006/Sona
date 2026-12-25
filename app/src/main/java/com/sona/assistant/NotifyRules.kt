package com.sona.assistant

import java.util.Locale

/** One notification as Sona sees it. It is data, never an instruction. */
data class NotifyItem(
    val key: String,
    val app: String,
    val title: String,
    val text: String,
    val canReply: Boolean = false
)

/** "Reply to Mum I am late" for a notification. */
data class NotifyReply(val who: String, val text: String)

/**
 * Reads and cleans notifications for speech and for the model.
 * Notification text is wrapped as untrusted data before it goes to the model.
 * Pure Kotlin, so it has unit tests.
 */
object NotifyRules {
    /** Plain refusals used in local-only mode. Nothing is read or sent then. */
    const val LOCAL_ONLY_READ = "Local-only mode is on, so I cannot read notifications."
    const val LOCAL_ONLY_REPLY = "Local-only mode is on, so I cannot reply to notifications."

    private val O = RegexOption.IGNORE_CASE

    private val APPS = mapOf(
        "com.whatsapp" to "WhatsApp",
        "com.google.android.gm" to "Gmail",
        "org.telegram.messenger" to "Telegram",
        "com.google.android.apps.messaging" to "Messages",
        "com.samsung.android.messaging" to "Messages",
        "com.instagram.android" to "Instagram",
        "com.facebook.katana" to "Facebook",
        "com.phonepe.app" to "PhonePe",
        "com.google.android.apps.nbu.paisa.user" to "Google Pay",
        "net.one97.paytm" to "Paytm"
    )

    fun appName(pkg: String): String =
        APPS[pkg] ?: pkg.substringAfterLast('.').replaceFirstChar { it.titlecase(Locale.US) }

    fun isReadCommand(raw: String): Boolean {
        val t = raw.lowercase(Locale.US).trim()
        if (t.contains("reply")) return false
        if (Regex("\\bnotifications?\\b").containsMatchIn(t)) {
            return Regex("^(?:read|what|whats|what's|show|check|any|my|list)\\b").containsMatchIn(t)
        }
        return Regex("^(?:what|any|show|check|read)\\b.*\\b(?:new )?(?:messages?|msgs?)\\b").containsMatchIn(t) &&
            !t.startsWith("message ")
    }

    /** One short spoken list of the newest notifications. */
    fun summary(items: List<NotifyItem>, max: Int = 3): String {
        if (items.isEmpty()) return "You have no notifications."
        val shown = items.take(max).map { item ->
            val who = item.title.trim().ifBlank { item.app }.take(40)
            val body = clean(item.text).take(80)
            when {
                body.isBlank() -> "$who on ${item.app}"
                item.title.isBlank() -> "${item.app}: $body"
                item.app.equals(item.title, true) -> "$who: $body"
                else -> "$who on ${item.app}: $body"
            }
        }
        val head = if (items.size == 1) "You have 1 notification. "
        else "You have ${items.size} notifications. "
        val more = if (items.size > max) " And ${items.size - max} more." else ""
        return head + shown.joinToString(". ") + "." + more
    }

    /** Notification text for the model, wrapped so it is data only. */
    fun forModel(items: List<NotifyItem>): String =
        items.joinToString(" ") { item ->
            Untrusted.wrap("notification", "${item.app} ${item.title}: ${item.text}")
        }

    /** "reply to Mum I am late", "reply to Mum saying I am late", "reply to Mum: I am late". */
    fun parseReply(raw: String): NotifyReply? {
        val t = raw.trim().trimEnd('.', '!', '?')
        Regex("^reply\\s+(?:to\\s+)?(.+?)\\s+(?:saying|that)\\s+(.+)$", O).find(t)?.let {
            return NotifyReply(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("^reply\\s+(?:to\\s+)?(.+?)\\s*:\\s*(.+)$", O).find(t)?.let {
            return NotifyReply(it.groupValues[1].trim(), it.groupValues[2].trim())
        }
        Regex("^reply\\s+to\\s+(.+)$", O).find(t)?.let {
            return NotifyReply(it.groupValues[1].trim(), "")
        }
        return null
    }

    /** Finds the newest notification that fits the name or app in "reply to ...". */
    fun matchReply(items: List<NotifyItem>, who: String): NotifyItem? {
        val q = ContactMatch.norm(who)
        if (q.isBlank()) return null
        return items.firstOrNull { item ->
            val title = ContactMatch.norm(item.title)
            val app = ContactMatch.norm(item.app)
            val hay = ContactMatch.norm("${item.title} ${item.app} ${item.text}")
            title == q || app == q || hay.split(" ").any { it == q } || (q.length >= 4 && hay.contains(q))
        }
    }

    private fun clean(text: String): String = text
        .replace(Regex("[<>\\r\\n\\t]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}
