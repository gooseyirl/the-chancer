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
            g.nextPlayer()
        }
    }

    @Test
    fun exactlyOneImposterAndOthersSeeTheWord() {
        val g = game(6)
        val cards = (1..6).map { g.cardFor(it) }
        assertEquals(1, cards.count { it == Card.Imposter })
        assertEquals(5, cards.count { it == Card.Topic("Food", "Pizza") })
        assertEquals(Card.Imposter, g.cardFor(g.imposter))
    }

    @Test
    fun imposterIsRandomOverAllPlayers() {
        val seen = (0 until 400).map { Game(5, Random(it), topic).imposter }.toSet()
        assertEquals((1..5).toSet(), seen)
    }

    @Test(expected = IllegalStateException::class)
    fun cannotPassThePhoneBeforeSeeingTheCard() {
        game(4).nextPlayer()
    }

    @Test
    fun revealGoesThroughEveryPlayerThenDiscussion() {
        val g = game(4)
        for (p in 1..4) {
            assertEquals(Game.Phase.REVEAL, g.phase)
            assertEquals(p, g.currentPlayer)
            assertFalse(g.currentHasSeen)
            g.markSeen()
            g.nextPlayer()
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
    fun starterMovesOnByOneEachRound() {
        assertEquals(3, Game(5, Random(1), topic, starter = 3).firstSpeaker)
        assertEquals(4, Game.nextStarter(3, 5))
        assertEquals(1, Game.nextStarter(5, 5))
        assertEquals(2, Game(4, Random(1), topic, starter = 6).firstSpeaker)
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
