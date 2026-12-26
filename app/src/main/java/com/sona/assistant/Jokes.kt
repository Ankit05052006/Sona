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
        "What do you call a sleeping dinosaur? A dino-snore.",
        "Why did the smartphone need glasses? It lost its contacts.",
        "What do you call an alligator in a vest? An investigator.",
        "Why did the clock get in trouble at school? It tocked too much.",
        "How do you organize a space party? You planet.",
        "Why did the tomato blush? It saw the salad dressing.",
        "What did the zero say to the eight? Nice belt.",
        "Why did the golfer bring two pairs of pants? In case he got a hole in one.",
        "What do you call a fish without eyes? A fsh.",
        "Why did the man run around his bed? He was trying to catch up on sleep.",
        "What has one eye but cannot see? A needle.",
        "Why did the boy throw a clock out the window? He wanted to see time fly.",
        "What do you call a dog that does magic tricks? A labracadabrador.",
        "Why was the computer cold? It left its Windows open.",
        "What did the grape say when it got stepped on? Nothing, it just let out a little wine.",
        "Why did the lamp go to school? It wanted to be brighter."
    )

    /** A joke in the chosen language. Falls back to English when the language is not covered. */
    fun random(lang: String = "en-US"): String {
        val local = LocalJokes.forLanguage(lang)
        if (!local.isNullOrEmpty()) return local.random()
        return list.random()
    }
}
