import XCTest
@testable import TheChancer

/** The same rules as the Android `GameTest`. */
final class GameTests: XCTestCase {
    private let topic = Topic(category: "Food", word: "Pizza")

    private func game(_ players: Int, seed: UInt64 = 1, order: [Int]? = nil, hints: Bool = false) -> Game {
        Game(playerCount: players, random: Rand(seed: seed), topic: topic, order: order, hints: hints)
    }

    private func revealAll(_ g: Game) throws {
        for _ in 0..<g.playerCount {
            try g.markSeen()
            try g.passOn()
        }
    }

    private func votes(_ g: Game, _ picks: [Int]) throws {
        for p in picks { try g.vote(p) }
    }

    func testExactlyOneImposterAndOthersSeeTheWord() {
        let g = game(6)
        let cards = (1...6).map { g.card(for: $0) }
        XCTAssertEqual(cards.filter { if case .imposter = $0 { return true } else { return false } }.count, 1)
        XCTAssertEqual(cards.filter { $0 == .topic(category: "Food", word: "Pizza") }.count, 5)
        XCTAssertEqual(g.card(for: g.imposter), .imposter(hint: nil))
    }

    func testImposterIsRandomOverAllPlayers() {
        let seen = Set((0..<400).map { game(5, seed: UInt64($0)).imposter })
        XCTAssertEqual(seen, Set(1...5))
    }

    func testCannotPassThePhoneBeforeSeeingTheCard() {
        XCTAssertThrowsError(try game(4).passOn()) { XCTAssertEqual($0 as? Game.GameError, .notSeenYet) }
    }

    func testRevealGoesThroughEveryPlayerThenDiscussion() throws {
        let g = game(4)
        for p in 1...4 {
            XCTAssertEqual(g.phase, .reveal)
            XCTAssertEqual(g.currentPlayer, p)
            XCTAssertFalse(g.currentHasSeen)
            try g.markSeen()
            try g.passOn()
        }
        XCTAssertEqual(g.phase, .discuss)
    }

    func testClearMajorityAccusesThatPlayer() throws {
        let g = game(4)
        try revealAll(g)
        try g.startVoting()
        let target = g.imposter
        let other = (1...4).first { $0 != target }!
        for voter in 1...4 { try g.vote(voter == target ? other : target) }
        XCTAssertEqual(g.phase, .result)
        XCTAssertEqual(g.outcome, .accused(player: target, votes: 3, isImposter: true))
    }

    func testCannotVoteForYourself() throws {
        let g = game(3)
        try revealAll(g)
        try g.startVoting()
        XCTAssertThrowsError(try g.vote(1))
    }

    func testTieGoesToRunoffBetweenTiedPlayers() throws {
        let g = game(4)
        try revealAll(g)
        try g.startVoting()
        // 1->2, 2->1, 3->1, 4->2: players 1 and 2 tie on 2 votes.
        try votes(g, [2, 1, 1, 2])
        XCTAssertTrue(g.runoffPending)
        XCTAssertEqual(g.candidates, [1, 2])
        XCTAssertThrowsError(try g.vote(1))
        try g.startRunoff()
        XCTAssertTrue(g.isRunoff)
        XCTAssertEqual(g.choices(for: 1), [2])
        XCTAssertEqual(g.choices(for: 3), [1, 2])
        // 1->2, 2->1, 3->2, 4->2: player 2 is accused.
        try votes(g, [2, 1, 2, 2])
        XCTAssertEqual(g.phase, .result)
        XCTAssertEqual(g.outcome, .accused(player: 2, votes: 3, isImposter: g.imposter == 2))
    }

    func testUndoTakesBackTheLastVote() throws {
        let g = game(4)
        try revealAll(g)
        try g.startVoting()
        XCTAssertFalse(g.canUndoVote)
        try g.vote(2)
        try g.vote(3)
        XCTAssertEqual(g.currentPlayer, 3)
        XCTAssertTrue(g.undoVote())
        XCTAssertEqual(g.currentPlayer, 2)
        try votes(g, [1, 1, 1])
        XCTAssertEqual(g.outcome, .accused(player: 1, votes: 3, isImposter: g.imposter == 1))
    }

    func testSecondTieMeansNoAgreement() throws {
        let g = game(4)
        try revealAll(g)
        try g.startVoting()
        try votes(g, [2, 1, 1, 2])
        try g.startRunoff()
        try votes(g, [2, 1, 1, 2])
        XCTAssertEqual(g.phase, .result)
        XCTAssertEqual(g.outcome, .noAgreement(tied: [1, 2]))
    }

    func testRandomVotingAlwaysEnds() throws {
        for seed in 0..<500 {
            let r = Rand(seed: UInt64(seed))
            let g = Game(playerCount: Game.minPlayers + r.nextInt(Game.maxPlayers - Game.minPlayers + 1), random: r)
            try revealAll(g)
            try g.startVoting()
            var count = 0
            while g.phase != .result {
                if g.runoffPending { try g.startRunoff() }
                try g.vote(r.pick(g.choices(for: g.currentPlayer)))
                count += 1
                XCTAssertLessThanOrEqual(count, 2 * g.playerCount)
            }
        }
    }

    func testPhoneStartsOneSeatOnEachRound() throws {
        let first = game(5)
        XCTAssertEqual(first.currentPlayer, 1)
        XCTAssertEqual(first.firstSpeaker, 1)
        let second = game(5, order: Game.nextRound(first.order))
        XCTAssertEqual(second.order, [2, 3, 4, 5, 1])
        XCTAssertEqual(second.currentPlayer, 2)
        XCTAssertEqual(second.firstSpeaker, 2)
        XCTAssertEqual(Game.nextRound([3, 4, 2, 1]), [4, 2, 1, 3])
        // Voting goes round in the same order as the phone did.
        try revealAll(second)
        try second.startVoting()
        XCTAssertEqual(second.currentPlayer, 2)
        try second.vote(second.choices(for: 2)[0])
        XCTAssertEqual(second.currentPlayer, 3)
    }

    func testRevealFollowsSeatingAndSurvivesReorder() throws {
        let g = game(5, seed: 2, order: [3, 1, 5, 2, 4])
        XCTAssertEqual(g.currentPlayer, 3)
        XCTAssertEqual(g.nextPlayer, 1)
        try g.markSeen(); try g.passOn()
        XCTAssertEqual(g.currentPlayer, 1)
        // People swap seats: 4 is now next to 3, and 1 moves to the end.
        try g.reorder([3, 4, 5, 2, 1])
        XCTAssertEqual(g.currentPlayer, 4)
        XCTAssertFalse(g.currentHasSeen)
        let roles = (1...5).map { g.card(for: $0) }
        for p in [4, 5, 2, 1] {
            XCTAssertEqual(g.currentPlayer, p)
            try g.markSeen(); try g.passOn()
        }
        XCTAssertEqual(g.phase, .discuss)
        XCTAssertEqual(roles, (1...5).map { g.card(for: $0) })
    }

    func testSeenButNotPassedStaysCurrentAfterReorder() throws {
        let g = game(4)
        try g.markSeen()
        try g.reorder([2, 1, 3, 4])
        // Player 2 hasn't had a turn, so they come first now; 1 waits.
        XCTAssertEqual(g.currentPlayer, 2)
        XCTAssertFalse(g.currentHasSeen)
        try g.markSeen(); try g.passOn()
        XCTAssertEqual(g.currentPlayer, 1)
        XCTAssertTrue(g.currentHasSeen)
    }

    func testVotingFollowsSeatingAndReorder() throws {
        let g = game(4, seed: 3, order: [4, 3, 2, 1])
        try revealAll(g)
        try g.startVoting()
        XCTAssertEqual(g.currentPlayer, 4)
        try g.vote(1)
        try g.reorder([4, 1, 2, 3])
        XCTAssertEqual(g.currentPlayer, 1)
        try votes(g, [4, 1, 1])
        XCTAssertEqual(g.outcome, .accused(player: 1, votes: 3, isImposter: g.imposter == 1))
    }

    func testReorderMustKeepEveryone() {
        XCTAssertThrowsError(try game(4).reorder([1, 2, 3]))
    }

    func testFitSeatingKeepsOrderAndAddsNewPlayers() {
        XCTAssertEqual(Game.fitSeating([3, 1, 2], playerCount: 4), [3, 1, 2, 4])
        XCTAssertEqual(Game.fitSeating([5, 3, 1, 4, 2], playerCount: 3), [3, 1, 2])
        XCTAssertEqual(Game.fitSeating([], playerCount: 3), [1, 2, 3])
    }

    func testHintsOnlyWhenTurnedOn() {
        let off = game(4)
        XCTAssertEqual(off.card(for: off.imposter), .imposter(hint: nil))
        let on = game(4, hints: true)
        guard case let .imposter(hint?) = on.card(for: on.imposter) else { return XCTFail("no hint") }
        XCTAssertTrue(Hints.byCategory["Food"]!.contains(hint))
        for (category, words) in Topics.categories {
            let hints = Hints.byCategory[category] ?? []
            XCTAssertGreaterThanOrEqual(hints.count, 3, category)
            for h in hints {
                for w in words {
                    XCTAssertFalse(h.lowercased().contains(w.lowercased()), "\(h) gives away \(w)")
                }
            }
        }
    }

    func testTopicsAreNonEmptyAndUnique() {
        XCTAssertGreaterThanOrEqual(Topics.categories.count, 5)
        for (category, words) in Topics.categories {
            XCTAssertGreaterThanOrEqual(words.count, 20, category)
            XCTAssertEqual(Set(words).count, words.count, category)
        }
    }

    func testSameTopicsAndHintsAsAndroid() {
        // Spot checks that the port kept the lists in step.
        XCTAssertEqual(Topics.categories.map(\.name), [
            "Place", "Food", "Animal", "Famous person", "Job", "Sport", "Object", "Fictional character", "Country",
        ])
        XCTAssertEqual(Topics.categories.map(\.words.count), Array(repeating: 30, count: 9))
        XCTAssertEqual(Set(Hints.byCategory.keys), Set(Topics.categories.map(\.name)))
    }
}
