package com.gooseco.thechancer.game

import kotlin.random.Random

/**
 * One round of the imposter game on a single phone. Players are numbered
 * 1..playerCount; the number is who they are (their name and role), and
 * [order] is where they sit, which is the order the phone goes round in.
 * Pure Kotlin, no Android imports, so it is unit-tested on the JVM.
 *
 * Flow: [Phase.REVEAL] (the phone goes round, each player holds to see their
 * card) -> [Phase.DISCUSS] -> [Phase.VOTE] (each player in turn taps who they
 * accuse) -> [Phase.RESULT].
 *
 * The seating can change at any time with [reorder] (people move about the
 * room). Roles stay with the players; whoever is next is simply the first
 * player in the new order who hasn't had their turn yet.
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
    order: List<Int> = (1..playerCount).toList(),
    /** Give the imposter a very vague hint on their card. */
    hints: Boolean = false,
) {
    init {
        require(playerCount in MIN_PLAYERS..MAX_PLAYERS) { "playerCount $playerCount" }
        requireSeating(order)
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

    /** The imposter's hint, or null when hints are off. */
    val hint: String? = if (hints) Hints.forCategory(category, random) else null

    /** Who opens the discussion. */
    val firstSpeaker: Int = starter?.let { ((it - 1).mod(playerCount)) + 1 }
        ?: random.nextInt(1, playerCount + 1)

    /** The seating order: the order the phone goes round in. */
    var order: List<Int> = order.toList()
        private set

    var phase: Phase = Phase.REVEAL
        private set

    /** Players who have held their card. */
    private val seen = mutableSetOf<Int>()

    /** Players who have seen their card and passed the phone on. */
    private val passedOn = mutableSetOf<Int>()

    /** Votes in the current ballot, voter -> accused, in the order cast. */
    private val ballot = linkedMapOf<Int, Int>()

    private fun hasHadTurn(player: Int) = when (phase) {
        Phase.REVEAL -> player in passedOn
        Phase.VOTE -> player in ballot
        else -> true
    }

    /** For the seating screen: has [player] already had their turn in this reveal or vote? */
    fun hadTurn(player: Int): Boolean =
        (phase == Phase.REVEAL || (phase == Phase.VOTE && !runoffPending)) && hasHadTurn(player)

    /** The player who holds the phone now (while revealing or voting). */
    val currentPlayer: Int
        get() = order.firstOrNull { !hasHadTurn(it) } ?: order.first()

    /** Who gets the phone after [currentPlayer] in this phase, or null if they are the last. */
    val nextPlayer: Int?
        get() {
            val current = currentPlayer
            return order.firstOrNull { it != current && !hasHadTurn(it) }
        }

    /** True once the current player has held the card. */
    val currentHasSeen: Boolean get() = currentPlayer in seen

    /** Players who can be voted for: everyone, or only the tied ones in a runoff. */
    var candidates: List<Int> = (1..playerCount).toList()
        private set

    var isRunoff: Boolean = false
        private set

    /** The tally of the last finished ballot, accused -> votes. */
    var tally: Map<Int, Int> = emptyMap()
        private set

    var outcome: Outcome? = null
        private set

    fun isImposter(player: Int) = player == imposter

    /** What [player] sees when they hold the card. */
    fun cardFor(player: Int): Card =
        if (isImposter(player)) Card.Imposter(hint) else Card.Topic(category, word)

    /** Changes the seating. Turns already taken stay taken. */
    fun reorder(newOrder: List<Int>) {
        requireSeating(newOrder)
        order = newOrder.toList()
    }

    fun markSeen() {
        check(phase == Phase.REVEAL)
        seen += currentPlayer
    }

    /** Hands the phone on; after the last player the discussion starts. */
    fun passOn() {
        check(phase == Phase.REVEAL && currentHasSeen)
        passedOn += currentPlayer
        if (passedOn.size == playerCount) phase = Phase.DISCUSS
    }

    fun startVoting() {
        check(phase == Phase.DISCUSS)
        phase = Phase.VOTE
        ballot.clear()
    }

    /** Players [voter] may pick: the candidates, minus themselves. */
    fun choicesFor(voter: Int): List<Int> = candidates.filter { it != voter }

    /** The current voter accuses [accused]. Moves on to the next voter or the result. */
    fun vote(accused: Int) {
        check(phase == Phase.VOTE)
        val voter = currentPlayer
        require(accused in choicesFor(voter)) { "Player $voter can't vote for $accused" }
        ballot[voter] = accused
        if (ballot.size == playerCount) finishBallot()
    }

    /** Takes back the last vote of the current ballot, so a mis-tap can be fixed. */
    fun undoVote(): Boolean {
        if (!canUndoVote) return false
        ballot.remove(ballot.keys.last())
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

    private fun requireSeating(seating: List<Int>) {
        require(seating.sorted() == (1..playerCount).toList()) { "Seating $seating" }
    }

    companion object {
        /**
         * The next round's opener: the player sitting after [previous] in
         * [order], wrapping round to the first seat.
         */
        fun nextStarter(previous: Int, order: List<Int>): Int {
            val i = order.indexOf(previous)
            return if (i < 0) order.first() else order[(i + 1) % order.size]
        }

        /**
         * Fits a saved seating to [playerCount] players: drops players who
         * left, keeps everyone else where they were and adds new ones at the end.
         */
        fun fitSeating(saved: List<Int>, playerCount: Int): List<Int> {
            val kept = saved.filter { it in 1..playerCount }.distinct()
            return kept + (1..playerCount).filter { it !in kept }
        }

        const val MIN_PLAYERS = 3
        const val MAX_PLAYERS = 20
    }
}

sealed interface Card {
    /** The imposter's card, with a vague hint when hints are on. */
    data class Imposter(val hint: String?) : Card
    data class Topic(val category: String, val word: String) : Card
}
