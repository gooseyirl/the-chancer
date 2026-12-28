import Foundation

/** Longer texts, the same as the Android `strings.xml`. */
enum Strings {
    static let tagline = "One word. One bluffer. Find them."
    static let howToPlay = """
        Pass the phone round. Everyone holds the card to see the secret word, except one player, the Chancer, who doesn't know it.

        Take turns saying one word linked to the secret. The Chancer has to bluff. Then everyone votes for who they think the Chancer is.
        """
    static let hintsBody = "Give the Chancer a very vague clue, like \"You might find it in a kitchen\"."
    static let discussBody = "Go round the table, each saying one word linked to the secret. Don't make it too obvious: the Chancer is listening."
    static let seatingBody = "Drag players to where they're sitting. The phone goes round in this order. Everyone keeps their role."

    static func votes(_ n: Int) -> String { n == 1 ? "1 vote" : "\(n) votes" }
}
