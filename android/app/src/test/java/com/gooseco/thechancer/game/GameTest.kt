package com.gooseco.thechancer.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class GameTest {

    private val topic = Topic("Food", "Pizza")

    private fun game(players: Int, seed: Int = 1) = Game(players, Random(seed), topic)

    private fun revealAll(g: Game) {
        repeat(g.playerCount) {
            g.markSeen()
            g.passOn()
        }
    }

    @Test
    fun exactlyOneImposterAndOthersSeeTheWord() {
        val g = game(6)
        val cards = (1..6).map { g.cardFor(it) }
        assertEquals(1, cards.count { it is Card.Imposter })
        assertEquals(5, cards.count { it == Card.Topic("Food", "Pizza") })
        assertEquals(Card.Imposter(null), g.cardFor(g.imposter))
    }

    @Test
    fun imposterIsRandomOverAllPlayers() {
        val seen = (0 until 400).map { Game(5, Random(it), topic).imposter }.toSet()
        assertEquals((1..5).toSet(), seen)
    }

    @Test(expected = IllegalStateException::class)
    fun cannotPassThePhoneBeforeSeeingTheCard() {
        game(4).passOn()
    }

    @Test
    fun revealGoesThroughEveryPlayerThenDiscussion() {
        val g = game(4)
        for (p in 1..4) {
            assertEquals(Game.Phase.REVEAL, g.phase)
            assertEquals(p, g.currentPlayer)
            assertFalse(g.currentHasSeen)
            g.markSeen()
            g.passOn()
        }
        assertEquals(Game.Phase.DISCUSS, g.phase)
    }

    @Test
    fun clearMajorityAccusesThatPlayer() {
        val g = game(4)
        revealAll(g)
        g.startVoting()
        val target = g.imposter
        val other = (1..4).first { it != target }
        for (voter in 1..4) {
            g.vote(if (voter == target) other else target)
        }
        assertEquals(Game.Phase.RESULT, g.phase)
        assertEquals(Game.Outcome.Accused(target, 3, true), g.outcome)
    }

    @Test(expected = IllegalArgumentException::class)
    fun cannotVoteForYourself() {
        val g = game(3)
        revealAll(g)
        g.startVoting()
        g.vote(1)
    }

    @Test
    fun tieGoesToRunoffBetweenTiedPlayers() {
        val g = game(4)
        revealAll(g)
        g.startVoting()
        // 1->2, 2->1, 3->1, 4->2: players 1 and 2 tie on 2 votes.
        listOf(2, 1, 1, 2).forEach(g::vote)
        assertTrue(g.runoffPending)
        assertEquals(listOf(1, 2), g.candidates)
        g.startRunoff()
        assertTrue(g.isRunoff)
        assertEquals(listOf(2), g.choicesFor(1))
        assertEquals(listOf(1, 2), g.choicesFor(3))
        // 1->2, 2->1, 3->2, 4->2: player 2 is accused.
        listOf(2, 1, 2, 2).forEach(g::vote)
        assertEquals(Game.Phase.RESULT, g.phase)
        val outcome = g.outcome as Game.Outcome.Accused
        assertEquals(2, outcome.player)
        assertEquals(3, outcome.votes)
        assertEquals(g.imposter == 2, outcome.isImposter)
    }

    @Test
    fun undoTakesBackTheLastVote() {
        val g = game(4)
        revealAll(g)
        g.startVoting()
        assertFalse(g.canUndoVote)
        g.vote(2)
        g.vote(3)
        assertEquals(3, g.currentPlayer)
        assertTrue(g.undoVote())
        assertEquals(2, g.currentPlayer)
        g.vote(1)
        g.vote(1)
        g.vote(1)
        assertEquals(Game.Outcome.Accused(1, 3, g.imposter == 1), g.outcome)
    }

    @Test
    fun secondTieMeansNoAgreement() {
        val g = game(4)
        revealAll(g)
        g.startVoting()
        listOf(2, 1, 1, 2).forEach(g::vote)
        g.startRunoff()
        listOf(2, 1, 1, 2).forEach(g::vote)
        assertEquals(Game.Phase.RESULT, g.phase)
        assertEquals(Game.Outcome.NoAgreement(listOf(1, 2)), g.outcome)
    }

    @Test
    fun randomVotingAlwaysEnds() {
        for (seed in 0 until 500) {
            val r = Random(seed)
            val g = Game(r.nextInt(Game.MIN_PLAYERS, Game.MAX_PLAYERS + 1), r)
            revealAll(g)
            g.startVoting()
            var votes = 0
            while (g.phase != Game.Phase.RESULT) {
                if (g.runoffPending) g.startRunoff()
                g.vote(g.choicesFor(g.currentPlayer).random(r))
                votes++
                assertTrue(votes <= 2 * g.playerCount)
            }
        }
    }

    @Test
    fun phoneStartsOneSeatOnEachRound() {
        val first = Game(5, Random(1), topic)
        assertEquals(1, first.currentPlayer)
        assertEquals(1, first.firstSpeaker)
        val second = Game(5, Random(1), topic, order = Game.nextRound(first.order))
        assertEquals(listOf(2, 3, 4, 5, 1), second.order)
        assertEquals(2, second.currentPlayer)
        assertEquals(2, second.firstSpeaker)
        assertEquals(listOf(4, 2, 1, 3), Game.nextRound(listOf(3, 4, 2, 1)))
        // Voting goes round in the same order as the phone did.
        second.order.forEach { second.markSeen(); second.passOn() }
        second.startVoting()
        assertEquals(2, second.currentPlayer)
        second.vote(second.choicesFor(2).first())
        assertEquals(3, second.currentPlayer)
    }

    @Test
    fun revealFollowsSeatingAndSurvivesReorder() {
        val g = Game(5, Random(2), topic, order = listOf(3, 1, 5, 2, 4))
        assertEquals(3, g.currentPlayer)
        assertEquals(1, g.nextPlayer)
        g.markSeen(); g.passOn()
        assertEquals(1, g.currentPlayer)
        // People swap seats: 4 is now next to 3, and 1 moves to the end.
        g.reorder(listOf(3, 4, 5, 2, 1))
        assertEquals(4, g.currentPlayer)
        assertFalse(g.currentHasSeen)
        val roles = (1..5).associateWith { g.cardFor(it) }
        for (p in listOf(4, 5, 2, 1)) {
            assertEquals(p, g.currentPlayer)
            g.markSeen(); g.passOn()
        }
        assertEquals(Game.Phase.DISCUSS, g.phase)
        assertEquals(roles, (1..5).associateWith { g.cardFor(it) })
    }

    @Test
    fun seenButNotPassedStaysCurrentAfterReorder() {
        val g = game(4)
        g.markSeen()
        g.reorder(listOf(2, 1, 3, 4))
        // Player 2 hasn't had a turn, so they come first now; 1 waits.
        assertEquals(2, g.currentPlayer)
        assertFalse(g.currentHasSeen)
        g.markSeen(); g.passOn()
        assertEquals(1, g.currentPlayer)
        assertTrue(g.currentHasSeen)
    }

    @Test
    fun votingFollowsSeatingAndReorder() {
        val g = Game(4, Random(3), topic, order = listOf(4, 3, 2, 1))
        revealAll(g)
        g.startVoting()
        assertEquals(4, g.currentPlayer)
        g.vote(1)
        g.reorder(listOf(4, 1, 2, 3))
        assertEquals(1, g.currentPlayer)
        g.vote(4); g.vote(1); g.vote(1)
        assertEquals(Game.Outcome.Accused(1, 3, g.imposter == 1), g.outcome)
    }

    @Test(expected = IllegalArgumentException::class)
    fun reorderMustKeepEveryone() {
        game(4).reorder(listOf(1, 2, 3))
    }

    @Test
    fun fitSeatingKeepsOrderAndAddsNewPlayers() {
        assertEquals(listOf(3, 1, 2, 4), Game.fitSeating(listOf(3, 1, 2), 4))
        assertEquals(listOf(3, 1, 2), Game.fitSeating(listOf(5, 3, 1, 4, 2), 3))
        assertEquals(listOf(1, 2, 3), Game.fitSeating(emptyList(), 3))
    }

    @Test
    fun hintsOnlyWhenTurnedOn() {
        val off = Game(4, Random(1), topic)
        assertEquals(Card.Imposter(null), off.cardFor(off.imposter))
        val on = Game(4, Random(1), topic, hints = true)
        val hint = (on.cardFor(on.imposter) as Card.Imposter).hint
        assertTrue(hint in Hints.byCategory.getValue("Food"))
        for (category in Topics.categories.keys) {
            assertTrue(category, Hints.byCategory[category].orEmpty().size >= 3)
            for (h in Hints.byCategory.getValue(category)) {
                for (w in Topics.categories.getValue(category)) {
                    assertFalse("$h gives away $w", h.contains(w, ignoreCase = true))
                }
            }
        }
    }

    @Test
    fun topicsAreNonEmptyAndUnique() {
        assertTrue(Topics.categories.size >= 5)
        for ((category, words) in Topics.categories) {
            assertTrue(category, words.size >= 20)
            assertEquals(category, words.size, words.toSet().size)
        }
    }
}
