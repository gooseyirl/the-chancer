#if DEBUG
import Foundation

/**
 * Debug builds only: launch with `-TCDemo <scene>` to jump straight to a
 * screen with a fixed round, for the screenshot check (ios-build.yml) and the
 * App Store screenshots. The same scenes as the Android `Demo`: menu, cover,
 * word, chancer, hint, discuss, vote, tie, accused, caught, wrong, table, list.
 */
@MainActor
enum Demo {
    static func show(_ c: GameController, scene: String) {
        c.demoSetHints(scene == "hint")
        c.players = scene == "tie" ? 4 : 6
        c.demoResetSeating()
        if scene == "menu" { return }
        c.newGame(fromMenu: true, random: Rand(seed: 7), topic: Topic(category: "Food", word: "Pizza"))
        guard let g = c.game else { return }
        for (i, n) in ["Paul", "Aoife", "Ciarán"].enumerated() { c.setName(i + 1, n) }

        switch scene {
        case "cover", "word":
            revealUntil(g) { $0 != g.imposter && $0 != 1 }
            if scene == "word" { c.demoShowCard() }
        case "chancer", "hint":
            revealUntil(g) { $0 == g.imposter }
            c.demoShowCard()
        case "table", "list":
            revealUntil(g) { $0 == 3 }
            c.tableView = scene == "table"
            c.seatingOpen = true
        default:
            revealUntil(g) { _ in false }
            if scene != "discuss" {
                try? g.startVoting()
                switch scene {
                case "vote":
                    try? g.vote(g.choices(for: g.currentPlayer)[0])
                case "tie":
                    let x = g.order[0], y = g.order[1]
                    while g.phase == .vote && !g.runoffPending {
                        let v = g.currentPlayer
                        let idx = g.order.firstIndex(of: v)!
                        let pick = v == x ? y : v == y ? x : (idx % 2 == 0 ? x : y)
                        try? g.vote(pick)
                    }
                case "accused", "caught":
                    // Most vote for the Chancer; a couple go elsewhere, for "Other votes".
                    voteAll(g) { v in
                        let others = g.choices(for: v).filter { $0 != g.imposter }
                        if v == g.imposter { return others.last! }
                        if g.order.firstIndex(of: v)! < 2 { return others[0] }
                        return g.imposter
                    }
                case "wrong":
                    let innocent = g.order.first { $0 != g.imposter }!
                    voteAll(g) { v in
                        v != innocent ? innocent : g.choices(for: v).first { $0 != g.imposter }!
                    }
                default:
                    break
                }
            }
            if scene == "caught" || scene == "wrong" { c.demoReveal() }
        }
        c.demoChanged()
    }

    /** Everyone sees their card and passes on, until `stop` says who should hold the phone. */
    private static func revealUntil(_ g: Game, _ stop: (Int) -> Bool) {
        while g.phase == .reveal && !stop(g.currentPlayer) {
            try? g.markSeen()
            try? g.passOn()
        }
    }

    private static func voteAll(_ g: Game, _ pick: (Int) -> Int) {
        while g.phase == .vote && !g.runoffPending { try? g.vote(pick(g.currentPlayer)) }
    }
}
#endif
