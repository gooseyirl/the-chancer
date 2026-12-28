package com.gooseco.thechancer

import com.gooseco.thechancer.game.Game
import com.gooseco.thechancer.game.Topic
import kotlin.random.Random

/**
 * Debug builds only: `adb shell am start ... --es demo <scene>` jumps straight
 * to a screen with a fixed round, for the screenshot check workflow
 * (.github/workflows/screens.yml). Scenes: menu, cover, word, chancer, hint,
 * discuss, vote, tie, accused, caught, wrong, table, list.
 */
object Demo {

    fun show(a: MainActivity, scene: String) {
        a.setHints(scene == "hint")
        a.setPlayers(if (scene == "tie") 4 else 6)
        a.resetSeating()
        if (scene == "menu") return
        a.newGame(fromMenu = true, random = Random(7), topic = Topic("Food", "Pizza"))
        val g = a.currentGame!!
        listOf("Niamh", "Aoife", "Ciarán").forEachIndexed { i, n -> a.setName(i + 1, n) }

        when (scene) {
            "cover", "word" -> {
                revealUntil(g) { it != g.imposter && it != 1 }
                a.render()
                if (scene == "word") a.showCard(true)
            }
            "chancer", "hint" -> {
                revealUntil(g) { it == g.imposter }
                a.render()
                a.showCard(true)
            }
            "table", "list" -> {
                revealUntil(g) { it == 3 }
                a.render()
                a.openSeating(table = scene == "table")
            }
            else -> {
                revealUntil(g) { false }
                if (scene != "discuss") {
                    g.startVoting()
                    when (scene) {
                        "vote" -> g.vote(g.choicesFor(g.currentPlayer).first())
                        "tie" -> {
                            val (x, y) = g.order.take(2)
                            while (g.phase == Game.Phase.VOTE && !g.runoffPending) {
                                val v = g.currentPlayer
                                val idx = g.order.indexOf(v)
                                val pick = when (v) { x -> y; y -> x; else -> if (idx % 2 == 0) x else y }
                                g.vote(pick)
                            }
                        }
                        // Most vote for the Chancer; a couple go elsewhere, for "Other votes".
                        "accused", "caught" -> voteAll(g) { v ->
                            val others = g.choicesFor(v).filter { it != g.imposter }
                            when {
                                v == g.imposter -> others.last()
                                g.order.indexOf(v) < 2 -> others.first()
                                else -> g.imposter
                            }
                        }
                        "wrong" -> {
                            val innocent = g.order.first { it != g.imposter }
                            voteAll(g) { v ->
                                if (v != innocent) innocent else g.choicesFor(v).first { it != g.imposter }
                            }
                        }
                    }
                }
                a.render()
                if (scene == "caught" || scene == "wrong") a.revealChancer()
            }
        }
    }

    /** Everyone sees their card and passes on, until [stop] says who should hold the phone. */
    private fun revealUntil(g: Game, stop: (Int) -> Boolean) {
        while (g.phase == Game.Phase.REVEAL && !stop(g.currentPlayer)) {
            g.markSeen()
            g.passOn()
        }
    }

    private fun voteAll(g: Game, pick: (Int) -> Int) {
        while (g.phase == Game.Phase.VOTE && !g.runoffPending) g.vote(pick(g.currentPlayer))
    }
}
