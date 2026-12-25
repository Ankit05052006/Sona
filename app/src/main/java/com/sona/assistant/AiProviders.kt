package com.sona.assistant

/** One AI chat service. Sona uses one service only. */
data class AiProvider(
    val id: String,
    val label: String,
    val baseUrl: String,
    val defaultModel: String,
    val note: String
)

/** The one AI service. Basic phone commands do not need it. */
object AiProviders {
    val all: List<AiProvider> = listOf(
        AiProvider(
            id = "byteplus",
            label = "BytePlus ModelArk",
            baseUrl = "https://ark.ap-southeast.bytepluses.com/api/v3",
            defaultModel = BuildConfig.ARK_MODEL,
            note = "Only for questions. Phone commands work with no key."
        )
    )

    fun byId(id: String): AiProvider = all.firstOrNull { it.id == id } ?: all[0]

    /** Always BytePlus. Old saved choices fall back to BytePlus. */
    fun resolveProvider(saved: String?, hasKey: Boolean): String = "byteplus"

    fun modelFor(id: String, saved: String): String =
        saved.trim().ifBlank { byId(id).defaultModel }
}
