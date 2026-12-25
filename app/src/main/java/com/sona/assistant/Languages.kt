package com.sona.assistant

/** One language for speaking and listening. */
data class SonaLanguage(val code: String, val name: String, val native: String)

/** The 22 scheduled languages of India plus English. */
object Languages {
    val all: List<SonaLanguage> = listOf(
        SonaLanguage("en-US", "English", "English"),
        SonaLanguage("as-IN", "Assamese", "অসমীয়া"),
        SonaLanguage("bn-IN", "Bengali", "বাংলা"),
        SonaLanguage("brx-IN", "Bodo", "बड़ो"),
        SonaLanguage("doi-IN", "Dogri", "डोगरी"),
        SonaLanguage("gu-IN", "Gujarati", "ગુજરાતી"),
        SonaLanguage("hi-IN", "Hindi", "हिन्दी"),
        SonaLanguage("kn-IN", "Kannada", "ಕನ್ನಡ"),
        SonaLanguage("ks-IN", "Kashmiri", "کٲشُر"),
        SonaLanguage("kok-IN", "Konkani", "कोंकणी"),
        SonaLanguage("mai-IN", "Maithili", "मैथिली"),
        SonaLanguage("ml-IN", "Malayalam", "മലയാളം"),
        SonaLanguage("mni-IN", "Manipuri", "মৈতৈলোন্"),
        SonaLanguage("mr-IN", "Marathi", "मराठी"),
        SonaLanguage("ne-IN", "Nepali", "नेपाली"),
        SonaLanguage("or-IN", "Odia", "ଓଡ଼ିଆ"),
        SonaLanguage("pa-IN", "Punjabi", "ਪੰਜਾਬੀ"),
        SonaLanguage("sa-IN", "Sanskrit", "संस्कृतम्"),
        SonaLanguage("sat-IN", "Santali", "ᱥᱟᱱᱛᱟᱲᱤ"),
        SonaLanguage("sd-IN", "Sindhi", "سنڌي"),
        SonaLanguage("ta-IN", "Tamil", "தமிழ்"),
        SonaLanguage("te-IN", "Telugu", "తెలుగు"),
        SonaLanguage("ur-IN", "Urdu", "اردو")
    )

    fun nameFor(code: String): String =
        all.firstOrNull { it.code == code }?.name ?: "English"

    fun labelFor(code: String): String {
        val l = all.firstOrNull { it.code == code } ?: all[0]
        return if (l.native == l.name) l.name else "${l.name} (${l.native})"
    }
}
