package com.sona.assistant

/** Short clean jokes that work with no model key and no internet. */
object Jokes {
    private val list = listOf(
        "Why did the phone go to school? To improve its smartness.",
        "Why do bees have sticky hair? Because they use honeycombs.",
        "What do you call a fake noodle? An impasta.",
        "Why did the scarecrow win a prize? He was outstanding in his field.",
        "What did the ocean say to the beach? Nothing, it just waved.",
        "Why can't your nose be twelve inches long? Because then it would be a foot.",
        "What do you call a bear with no teeth? A gummy bear.",
        "Why did the math book look sad? It had too many problems.",
        "What did one wall say to the other wall? I will meet you at the corner.",
        "Why did the coffee call the police? It got mugged.",
        "What do you call cheese that is not yours? Nacho cheese.",
        "Why did the bicycle fall over? It was two tired.",
        "What has keys but cannot open a door? A piano.",
        "Why did the student eat his homework? The teacher said it was a piece of cake.",
        "What do you call a sleeping dinosaur? A dino-snore."
    )

    /** A joke in the chosen language. Falls back to English when the language is not covered. */
    fun random(lang: String = "en-US"): String {
        val local = LocalJokes.forLanguage(lang)
        if (!local.isNullOrEmpty()) return local.random()
        return list.random()
    }
}
