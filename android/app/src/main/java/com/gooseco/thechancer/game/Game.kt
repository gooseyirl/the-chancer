package com.gooseco.thechancer.game

import kotlin.random.Random

/**
 * One round of the imposter game on a single phone. Players are numbered
 * 1..playerCount. Pure Kotlin, no Android imports, so it is unit-tested on the JVM.
 *
 * Flow: [Phase.REVEAL] (the phone goes round, each player holds to see their
 * card) -> [Phase.DISCUSS] -> [Phase.VOTE] (each player in turn taps who they
 * accuse) -> [Phase.RESULT].
 *
 * A tied vote goes to one runoff between the tied players. If the runoff ties
 * as well, nobody is accused and the imposter gets away.
 */
class Game(
    val playerCount: Int,
    private val random: Random = Random.Default,
    topic: Topic = Topics.random(random),
    /** Who opens the discussion; null picks at random. See [nextStarter]. */
    starter: Int? = null,
) {
    init {
        require(playerCount in MIN_PLAYERS..MAX_PLAYERS) { "playerCount $playerCount" }
    }

    enum class Phase { REVEAL, DISCUSS, VOTE, RESULT }

    sealed interface Outcome {
        /** The player with the most votes, and whether they really are the imposter. */
        data class Accused(val player: Int, val votes: Int, val isImposter: Boolean) : Outcome
        /** The runoff tied too, so nobody is accused. */
        data class NoAgreement(val tied: List<Int>) : Outcome
    }

    val category: String = topic.category
    val word: String = topic.word
    val imposter: Int = random.nextInt(1, playerCount + 1)

    /** Who opens the discussion. */
    val firstSpeaker: Int = starter?.let { ((it - 1).mod(playerCount)) + 1 }
        ?: random.nextInt(1, playerCount + 1)

    var phase: Phase = Phase.REVEAL
        private set

    /** The player who holds the phone now (while revealing or voting). */
    var currentPlayer: Int = 1
        private set

    /** True once the current player has held the card long enough to see it. */
    var currentHasSeen: Boolean = false
        private set

    /** Players who can be voted for: everyone, or only the tied ones in a runoff. */
    var candidates: List<Int> = (1..playerCount).toList()
        private set

    var isRunoff: Boolean = false
        private set

    /** Votes in the current ballot, voter -> accused. */
    private val ballot = linkedMapOf<Int, Int>()

    /** The tally of the last finished ballot, accused -> votes. */
    var tally: Map<Int, Int> = emptyMap()
        private set

    var outcome: Outcome? = null
        private set

    fun isImposter(player: Int) = player == imposter

    /** What [player] sees when they hold the card. */
    fun cardFor(player: Int): Card =
        if (isImposter(player)) Card.Imposter else Card.Topic(category, word)

    fun markSeen() {
        check(phase == Phase.REVEAL)
        currentHasSeen = true
    }

    /** Hands the phone on; after the last player the discussion starts. */
    fun nextPlayer() {
        check(phase == Phase.REVEAL && currentHasSeen)
        if (currentPlayer == playerCount) {
            phase = Phase.DISCUSS
        } else {
            currentPlayer++
            currentHasSeen = false
        }
    }

    fun startVoting() {
        check(phase == Phase.DISCUSS)
        phase = Phase.VOTE
        currentPlayer = 1
        ballot.clear()
    }

    /** Players the current voter may pick: the candidates, minus themselves. */
    fun choicesFor(voter: Int): List<Int> = candidates.filter { it != voter }

    /** The current voter accuses [accused]. Moves on to the next voter or the result. */
    fun vote(accused: Int) {
        check(phase == Phase.VOTE)
        require(accused in choicesFor(currentPlayer)) { "Player $currentPlayer can't vote for $accused" }
        ballot[currentPlayer] = accused
        if (currentPlayer < playerCount) {
            currentPlayer++
        } else {
            finishBallot()
        }
    }

    /** Takes back the last vote of the current ballot, so a mis-tap can be fixed. */
    fun undoVote(): Boolean {
        if (phase != Phase.VOTE || ballot.isEmpty()) return false
        val last = ballot.keys.last()
        ballot.remove(last)
        currentPlayer = last
        return true
    }

    val canUndoVote: Boolean get() = phase == Phase.VOTE && ballot.isNotEmpty()

    /** True when the last ballot tied and a runoff is waiting to start. */
    var runoffPending: Boolean = false
        private set

    fun startRunoff() {
        check(runoffPending)
        runoffPending = false
        isRunoff = true
        phase = Phase.VOTE
        currentPlayer = 1
        ballot.clear()
    }

    private fun finishBallot() {
        tally = ballot.values.groupingBy { it }.eachCount()
        val top = tally.values.max()
        val leaders = tally.filterValues { it == top }.keys.sorted()
        if (leaders.size == 1) {
            val accused = leaders.single()
            outcome = Outcome.Accused(accused, top, isImposter(accused))
            phase = Phase.RESULT
        } else if (!isRunoff) {
            candidates = leaders
            runoffPending = true
        } else {
            outcome = Outcome.NoAgreement(leaders)
            phase = Phase.RESULT
        }
    }

    companion object {
        /** The next round's opener: one on from [previous], wrapping round to Player 1. */
        fun nextStarter(previous: Int, playerCount: Int): Int = previous.mod(playerCount) + 1

        const val MIN_PLAYERS = 3
        const val MAX_PLAYERS = 20
    }
}

sealed interface Card {
    data object Imposter : Card
    data class Topic(val category: String, val word: String) : Card
}
