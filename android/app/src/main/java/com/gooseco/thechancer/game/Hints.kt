package com.gooseco.thechancer.game

import kotlin.random.Random

/**
 * Very vague hints for the imposter, when hints are on (Settings, off by
 * default). Deliberately broad: enough to bluff with, never enough to guess
 * the word. One is picked at random from the word's category.
 */
object Hints {
    val byCategory: Map<String, List<String>> = mapOf(
        "Place" to listOf(
            "Somewhere you could go",
            "People spend time there",
            "You might find it on a map",
        ),
        "Food" to listOf(
            "You might find it in a kitchen",
            "Some people love it, some don't",
            "It's often shared",
        ),
        "Animal" to listOf(
            "It's alive",
            "You'd find it in nature",
            "It might be on a nature documentary",
        ),
        "Famous person" to listOf(
            "Someone most people have heard of",
            "They're in the history books",
            "A real person",
        ),
        "Job" to listOf(
            "Something people do",
            "It might be in a children's book",
            "Some people get paid for it",
        ),
        "Sport" to listOf(
            "Something you might watch",
            "It can get competitive",
            "People do it for fun",
        ),
        "Object" to listOf(
            "You could hold it, or touch it",
            "You might have one at home",
            "Something made by people",
        ),
        "Fictional character" to listOf(
            "From a story",
            "Kids might know it",
            "Not quite real",
        ),
        "Country" to listOf(
            "Somewhere far from here, or maybe not",
            "It has a flag",
            "People live there",
        ),
    )

    fun forCategory(category: String, random: Random = Random.Default): String =
        byCategory[category]?.random(random) ?: "Listen closely and blend in"
}
