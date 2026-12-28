import Foundation

/**
 * Very vague hints for the imposter, when hints are on (menu switch, off by
 * default). Deliberately broad: enough to bluff with, never enough to guess
 * the word. One is picked at random from the word's category. A port of the
 * Android `game/Hints.kt`.
 */
enum Hints {
    static let byCategory: [String: [String]] = [
        "Place": [
            "Somewhere you could go",
            "People spend time there",
            "You might find it on a map",
        ],
        "Food": [
            "You might find it in a kitchen",
            "Some people love it, some don't",
            "It's often shared",
        ],
        "Animal": [
            "It's alive",
            "You'd find it in nature",
            "It might be on a nature documentary",
        ],
        "Famous person": [
            "Someone most people have heard of",
            "They're in the history books",
            "A real person",
        ],
        "Job": [
            "Something people do",
            "It might be in a children's book",
            "Some people get paid for it",
        ],
        "Sport": [
            "Something you might watch",
            "It can get competitive",
            "People do it for fun",
        ],
        "Object": [
            "You could hold it, or touch it",
            "You might have one at home",
            "Something made by people",
        ],
        "Fictional character": [
            "From a story",
            "Kids might know it",
            "Not quite real",
        ],
        "Country": [
            "Somewhere far from here, or maybe not",
            "It has a flag",
            "People live there",
        ],
    ]

    static func forCategory(_ category: String, random: Rand) -> String {
        guard let hints = byCategory[category], !hints.isEmpty else { return "Listen closely and blend in" }
        return random.pick(hints)
    }
}
