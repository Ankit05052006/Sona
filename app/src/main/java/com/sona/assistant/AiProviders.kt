package com.sona.assistant

/** One AI chat service. */
data class AiProvider(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val note: String
)

/** The AI services Sona can use. Basic phone commands do not need any of them. */
object AiProviders {
    /** A fresh install uses Gemini, because its free tier needs no payment. */
    const val DEFAULT_PROVIDER = "gemini"

    val all: List<AiProvider> = listOf(
        AiProvider(
            id = "gemini",
            label = "Google Gemini (free tier)",
            baseUrl = "https://generativelanguage.googleapis.com/v1beta/openai",
            defaultModel = "gemini-3.5-flash-lite",
            note = "Free key from Google AI Studio. Free-tier questions may be used to improve Google products. " +
                "Phone commands work with no key."
        ),
        AiProvider(
            id = "byteplus",
            label = "BytePlus ModelArk",
            baseUrl = "https://ark.ap-southeast.bytepluses.com/api/v3",
            defaultModel = BuildConfig.ARK_MODEL,
            note = "Needs a paid key. Only for questions. Phone commands work with no key."
        )
    )

    fun byId(id: String): AiProvider = all.firstOrNull { it.id == id } ?: all.first()

    /**
     * Saved choice when it is a known service. A key saved before the picker existed
     * stays on BytePlus, where it was made. A fresh install gets the free service.
     */
    fun resolveProvider(saved: String?, hasKey: Boolean): String {
        if (all.any { it.id == saved }) return saved!!
        if (hasKey) return "byteplus"
        return DEFAULT_PROVIDER
    }

    fun modelFor(id: String, saved: String): String =
        saved.trim().ifBlank { byId(id).defaultModel }

    /** Models to try for one provider, starting with the saved model if any. */
    fun modelsFor(id: String, saved: String): List<String> {
        val provider = byId(id)
        val primary = saved.trim().ifBlank { provider.defaultModel }
        return listOf(primary) + fallbackModels(provider)
    }

    /** Fallback models for a provider, tried when the user's model name is not open. */
    private fun fallbackModels(provider: AiProvider): List<String> = when (provider.id) {
        "gemini" -> listOf(
            "gemini-3.6-flash",
            "gemini-3.1-flash-lite",
            "gemini-flash-lite-latest",
            "gemini-3.8-flash",
            "gemini-flash-latest"
        )
        "byteplus" -> listOf(
            "seed-2-0-lite-260428",
            "seed-2-0-mini-260428"
        )
        else -> emptyList()
    }
}
