package com.sona.assistant

import java.util.Locale

/** One app that can be opened on this phone. */
data class AppEntry(val label: String, val packageName: String)

/** Different spoken names for common apps. */
object AppAliases {
    val map: Map<String, String> = mapOf(
        "wa" to "whatsapp", "wp" to "whatsapp", "watsapp" to "whatsapp",
        "व्हाट्सएप" to "whatsapp", "वट्सएप" to "whatsapp",
        "yt" to "youtube", "यूट्यूब" to "youtube", "yt music" to "youtube music",
        "insta" to "instagram", "इंस्टा" to "instagram", "इंस्टाग्राम" to "instagram",
        "fb" to "facebook", "फेसबुक" to "facebook",
        "जीमेल" to "gmail", "मैप्स" to "maps", "नक्शा" to "maps",
        "प्ले स्टोर" to "play store", "गैलरी" to "photos", "कैलकुलेटर" to "calculator",
        "घड़ी" to "clock", "कैमरा" to "camera"
    )
}

/** Finds an installed app by the name the phone shows, or by its package name. Pure Kotlin. */
object AppMatch {
    private val junk = Regex("[^\\p{L}\\p{N}]+")

    /** Lowercase words only. */
    fun norm(s: String): String =
        s.lowercase(Locale.US).replace(junk, " ").trim().replace(Regex("\\s+"), " ")

    /** Lowercase letters and digits only, so "Free Fire MAX" and "freefire max" match. */
    fun squash(s: String): String = norm(s).replace(" ", "")

    private fun cleanQuery(raw: String): String {
        var q = norm(raw)
        if (q.startsWith("the ")) q = q.removePrefix("the ").trim()
        q = q.removeSuffix(" application").removeSuffix(" app").trim()
        if (q.isBlank()) return ""
        return AppAliases.map[q] ?: q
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

    private fun similarity(a: String, b: String): Double {
        if (a.isEmpty() || b.isEmpty()) return 0.0
        if (a == b) return 1.0
        return 1.0 - distance(a, b).toDouble() / maxOf(a.length, b.length)
    }

    /** Lower is better. Null means this app does not fit the spoken name. */
    private fun score(q: String, qSquash: String, app: AppEntry): Int? {
        val label = norm(app.label)
        if (label.isEmpty()) return null
        val labelSquash = squash(app.label)
        val pkg = app.packageName.lowercase(Locale.US)
        val pkgSquash = squash(pkg)
        val pkgTail = if (pkg.contains('.')) squash(pkg.substringAfterLast('.')) else pkgSquash
        if (label == q || pkg == q || labelSquash == qSquash || pkgSquash == qSquash || pkgTail == qSquash) {
            return 0
        }
        if (qSquash.length >= 2 && (label.startsWith(q) || labelSquash.startsWith(qSquash))) return 1
        val qWords = q.split(" ")
        val labelWords = label.split(" ")
        if (qWords.all { word -> labelWords.any { it.startsWith(word) } }) return 2
        if (qSquash.length >= 3 && labelSquash.contains(qSquash)) return 3
        if (label.length >= 3 && q.contains(label)) return 4
        // Small spelling mistakes in a longer app name.
        if (qSquash.length < 4) return null
        var best = 0.0
        for (part in listOf(labelSquash) + labelWords.map { squash(it) }) {
            if (part.length < 3) continue
            best = maxOf(best, similarity(qSquash, part))
        }
        return if (best >= 0.80) 5 else null
    }

    /** The best installed app for the spoken name, or null when nothing is close. */
    fun pick(raw: String, apps: List<AppEntry>): AppEntry? {
        val q = cleanQuery(raw)
        if (q.isBlank()) return null
        val qSquash = squash(q)
        return apps
            .mapNotNull { app -> score(q, qSquash, app)?.let { app to it } }
            .sortedWith(
                compareBy(
                    { it.second },
                    { norm(it.first.label).length },
                    { norm(it.first.label) },
                    { it.first.packageName }
                )
            )
            .firstOrNull()
            ?.first
    }

    /** True when the app is likely a music or audio player. */
    fun isMusicApp(app: AppEntry): Boolean {
        val t = norm(app.label + " " + app.packageName)
        return listOf(
            "music", "spotify", "saavn", "gaana", "wynk", "soundcloud", "deezer",
            "amazon mp3", "vlc", "player", "song", "audio", "beat", "musicolet", "spotube"
        ).any { t.contains(it) }
    }
}
