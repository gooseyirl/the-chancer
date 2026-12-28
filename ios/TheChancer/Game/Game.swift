import Foundation

/**
 * One round of the imposter game on a single phone. Players are numbered
 * 1...playerCount; the number is who they are (their name and role), and
 * `order` is where they sit, which is the order the phone goes round in.
 * Plain Swift, no UIKit, a port of the Android `game/Game.kt`.
 *
 * Flow: `.reveal` (the phone goes round, each player holds to see their
 * card) -> `.discuss` -> `.vote` (each player in turn taps who they accuse)
 * -> `.result`.
 *
 * The seating can change at any time with `reorder` (people move about the
 * room). Roles stay with the players; whoever is next is simply the first
 * player in the new order who hasn't had their turn yet.
 *
 * A tied vote goes to one runoff between the tied players. If the runoff ties
 * as well, nobody is accused and the imposter gets away.
 */
final class Game {
    static let minPlayers = 3
    static let maxPlayers = 20

    enum Phase { case reveal, discuss, vote, result }

    enum Outcome: Equatable {
        /** The player with the most votes, and whether they really are the imposter. */
        case accused(player: Int, votes: Int, isImposter: Bool)
        /** The runoff tied too, so nobody is accused. */
        case noAgreement(tied: [Int])
    }

    enum GameError: Error, Equatable {
        case wrongPhase
        case notSeenYet
        case invalidVote(voter: Int, accused: Int)
        case invalidSeating([Int])
    }

    let playerCount: Int
    let category: String
    let word: String
    let imposter: Int

    /** The imposter's hint, or nil when hints are off. */
    let hint: String?

    /** Who opens the discussion: whoever got the phone first this round. */
    let firstSpeaker: Int

    /** The seating order: the order the phone goes round in. */
    private(set) var order: [Int]

    private(set) var phase: Phase = .reveal

    /** Players who have held their card. */
    private var seen = Set<Int>()

    /** Players who have seen their card and passed the phone on. */
    private var passedOn = Set<Int>()

    /** Votes in the current ballot, in the order cast. */
    private var ballot: [(voter: Int, accused: Int)] = []

    /** Players who can be voted for: everyone, or only the tied ones in a runoff. */
    private(set) var candidates: [Int]

    private(set) var isRunoff = false

    /** True when the last ballot tied and a runoff is waiting to start. */
    private(set) var runoffPending = false

    /** The tally of the last finished ballot, accused -> votes. */
    private(set) var tally: [Int: Int] = [:]

    private(set) var outcome: Outcome?

    init(
        playerCount: Int,
        random: Rand = Rand(),
        topic: Topic? = nil,
        order: [Int]? = nil,
        hints: Bool = false
    ) {
        precondition((Game.minPlayers...Game.maxPlayers).contains(playerCount), "playerCount \(playerCount)")
        let seating = order ?? Array(1...playerCount)
        precondition(seating.sorted() == Array(1...playerCount), "Seating \(seating)")
        let topic = topic ?? Topics.random(random)
        self.playerCount = playerCount
        self.category = topic.category
        self.word = topic.word
        self.imposter = random.nextInt(playerCount) + 1
        self.hint = hints ? Hints.forCategory(topic.category, random: random) : nil
        self.order = seating
        self.firstSpeaker = seating[0]
        self.candidates = Array(1...playerCount)
    }

    private func hasVoted(_ player: Int) -> Bool { ballot.contains { $0.voter == player } }

    private func hasHadTurn(_ player: Int) -> Bool {
        switch phase {
        case .reveal: return passedOn.contains(player)
        case .vote: return hasVoted(player)
        default: return true
        }
    }

    /** For the seating screen: has `player` already had their turn in this reveal or vote? */
    func hadTurn(_ player: Int) -> Bool {
        (phase == .reveal || (phase == .vote && !runoffPending)) && hasHadTurn(player)
    }

    /** The player who holds the phone now (while revealing or voting). */
    var currentPlayer: Int {
        order.first { !hasHadTurn($0) } ?? order[0]
    }

    /** Who gets the phone after `currentPlayer` in this phase, or nil if they are the last. */
    var nextPlayer: Int? {
        let current = currentPlayer
        return order.first { $0 != current && !hasHadTurn($0) }
    }

    /** True once the current player has held the card. */
    var currentHasSeen: Bool { seen.contains(currentPlayer) }

    func isImposter(_ player: Int) -> Bool { player == imposter }

    /** What `player` sees when they hold the card. */
    func card(for player: Int) -> Card {
        isImposter(player) ? .imposter(hint: hint) : .topic(category: category, word: word)
    }

    /** Changes the seating. Turns already taken stay taken. */
    func reorder(_ newOrder: [Int]) throws {
        guard newOrder.sorted() == Array(1...playerCount) else { throw GameError.invalidSeating(newOrder) }
        order = newOrder
    }

    func markSeen() throws {
        guard phase == .reveal else { throw GameError.wrongPhase }
        seen.insert(currentPlayer)
    }

    /** Hands the phone on; after the last player the discussion starts. */
    func passOn() throws {
        guard phase == .reveal else { throw GameError.wrongPhase }
        guard currentHasSeen else { throw GameError.notSeenYet }
        passedOn.insert(currentPlayer)
        if passedOn.count == playerCount { phase = .discuss }
    }

    func startVoting() throws {
        guard phase == .discuss else { throw GameError.wrongPhase }
        phase = .vote
        ballot.removeAll()
    }

    /** Players `voter` may pick: the candidates, minus themselves. */
    func choices(for voter: Int) -> [Int] { candidates.filter { $0 != voter } }

    /** The current voter accuses `accused`. Moves on to the next voter or the result. */
    func vote(_ accused: Int) throws {
        guard phase == .vote, !runoffPending else { throw GameError.wrongPhase }
        let voter = currentPlayer
        guard choices(for: voter).contains(accused) else {
            throw GameError.invalidVote(voter: voter, accused: accused)
        }
        ballot.append((voter, accused))
        if ballot.count == playerCount { finishBallot() }
    }

    var canUndoVote: Bool { phase == .vote && !runoffPending && !ballot.isEmpty }

    /** Takes back the last vote of the current ballot, so a mis-tap can be fixed. */
    @discardableResult
    func undoVote() -> Bool {
        guard canUndoVote else { return false }
        ballot.removeLast()
        return true
    }

    func startRunoff() throws {
        guard runoffPending else { throw GameError.wrongPhase }
        runoffPending = false
        isRunoff = true
        phase = .vote
        ballot.removeAll()
    }

    private func finishBallot() {
        var counts: [Int: Int] = [:]
        for b in ballot { counts[b.accused, default: 0] += 1 }
        tally = counts
        let top = counts.values.max() ?? 0
        let leaders = counts.filter { $0.value == top }.keys.sorted()
        if leaders.count == 1 {
            let accused = leaders[0]
            outcome = .accused(player: accused, votes: top, isImposter: isImposter(accused))
            phase = .result
        } else if !isRunoff {
            candidates = leaders
            runoffPending = true
        } else {
            outcome = .noAgreement(tied: leaders)
            phase = .result
        }
    }

    /**
     * The next round's seating: the same circle, starting one seat on,
     * so the player after this round's first player gets the phone first.
     */
    static func nextRound(_ order: [Int]) -> [Int] {
        guard let first = order.first else { return order }
        return Array(order.dropFirst()) + [first]
    }

    /**
     * Fits a saved seating to `playerCount` players: drops players who
     * left, keeps everyone else where they were and adds new ones at the end.
     */
    static func fitSeating(_ saved: [Int], playerCount: Int) -> [Int] {
        var kept: [Int] = []
        for p in saved where (1...playerCount).contains(p) && !kept.contains(p) { kept.append(p) }
        return kept + (1...playerCount).filter { !kept.contains($0) }
    }
}

enum Card: Equatable {
    /** The imposter's card, with a vague hint when hints are on. */
    case imposter(hint: String?)
    case topic(category: String, word: String)
}
