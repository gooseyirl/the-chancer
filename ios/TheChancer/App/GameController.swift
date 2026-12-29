import SwiftUI

/**
 * What `MainActivity` does on Android: the menu settings, the round in play,
 * players' names and the result reveal. The screens (`RootView`) read it and
 * call it; every change to the `Game` goes through here so the screens redraw.
 *
 * Names: each player can type their name on their own reveal turn (it
 * defaults to "Player N"). Names last while the group keeps playing and are
 * cleared when a new game starts from the menu.
 */
@MainActor
final class GameController: ObservableObject {
    @Published private(set) var game: Game?
    /** Bumped after every change inside `game`, which is not observable itself. */
    @Published private(set) var revision = 0
    /** On the result screen: has the real Chancer been revealed yet? */
    @Published private(set) var revealed = false
    /** On the reveal screen: is the card being held? */
    @Published private(set) var showingCard = false
    @Published private(set) var names: [Int: String] = [:]
    @Published var seatingOpen = false
    @Published var quitAsked = false
    @Published var howToOpen = false

    private let defaults = UserDefaults.standard

    @Published var players: Int {
        didSet {
            let clamped = min(max(players, Game.minPlayers), Game.maxPlayers)
            // Setting a property in its own didSet doesn't call didSet again.
            if clamped != players { players = clamped }
            defaults.set(players, forKey: "players")
        }
    }

    @Published var hintsOn: Bool {
        didSet { defaults.set(hintsOn, forKey: "hints") }
    }

    @Published var tableView: Bool {
        didSet { defaults.set(tableView, forKey: "seating_table") }
    }

    init() {
        let saved = defaults.integer(forKey: "players")
        players = saved == 0 ? 4 : min(max(saved, Game.minPlayers), Game.maxPlayers)
        hintsOn = defaults.bool(forKey: "hints")
        tableView = defaults.object(forKey: "seating_table") as? Bool ?? true
    }

    /** Where everyone sits, first seat first (player numbers), fitted to the player count. */
    var savedSeating: [Int] {
        get {
            let raw = defaults.string(forKey: "order") ?? ""
            let list = raw.split(separator: ",").compactMap { Int($0.trimmingCharacters(in: .whitespaces)) }
            return Game.fitSeating(list, playerCount: players)
        }
        set {
            defaults.set(newValue.map(String.init).joined(separator: ","), forKey: "order")
        }
    }

    func hasName(_ player: Int) -> Bool {
        !(names[player] ?? "").trimmingCharacters(in: .whitespaces).isEmpty
    }

    /** The player's name, or "Player N". */
    func name(_ player: Int) -> String {
        let n = (names[player] ?? "").trimmingCharacters(in: .whitespaces)
        return n.isEmpty ? "Player \(player)" : n
    }

    /** The name for a chip: nil while they have none, so the chip shows the number. */
    func chipName(_ player: Int) -> String? { hasName(player) ? name(player) : nil }

    func setName(_ player: Int, _ value: String) {
        names[player] = String(value.prefix(16))
    }

    private func changed() { revision &+= 1 }

    // Menu

    func newGame(fromMenu: Bool, random: Rand? = nil, topic: Topic? = nil) {
        var random = random ?? Rand()
        var topic = topic
        #if DEBUG
        // Debug builds only: the review demo (ReviewDemoUITests) sets the
        // `TCSeed` default so its round always deals the same cards.
        let seed = defaults.integer(forKey: "TCSeed")
        if seed != 0, topic == nil {
            random = Rand(seed: UInt64(seed))
            topic = Topic(category: "Food", word: "Pizza")
        }
        #endif
        if fromMenu { names.removeAll() }
        // Play again: the phone starts one seat on (the reveal and the vote
        // both go round from there). From the menu: the seating as saved.
        let seating = fromMenu ? savedSeating : Game.nextRound(savedSeating)
        savedSeating = seating
        game = Game(playerCount: players, random: random, topic: topic, order: seating, hints: hintsOn)
        revealed = false
        showingCard = false
        changed()
    }

    func toMenu() {
        game = nil
        revealed = false
        showingCard = false
        seatingOpen = false
        changed()
    }

    /** Back to the menu mid-round asks first; after the result it doesn't. */
    func askToQuit() {
        if let g = game, g.phase != .result { quitAsked = true } else { toMenu() }
    }

    /** The seating sheet's order: the round's, or the saved one on the menu. */
    var seatingOrder: [Int] { game?.order ?? savedSeating }

    func hadTurn(_ player: Int) -> Bool { game?.hadTurn(player) ?? false }

    func applySeating(_ order: [Int]) {
        savedSeating = order
        try? game?.reorder(order)
        changed()
    }

    // Reveal

    func holdCard(_ down: Bool) {
        guard let g = game, g.phase == .reveal else { return }
        if down == showingCard { return }
        showingCard = down
        if down {
            Haptics.heavy()
            if !g.currentHasSeen { try? g.markSeen() }
        }
        changed()
    }

    func passOn() {
        guard let g = game else { return }
        showingCard = false
        try? g.passOn()
        changed()
    }

    // Vote

    func startVoting() { try? game?.startVoting(); changed() }

    func vote(_ player: Int) {
        guard let g = game, g.phase == .vote, !g.runoffPending else { return }
        try? g.vote(player)
        revealed = false
        changed()
    }

    func undoVote() { if game?.undoVote() == true { changed() } }

    func startRunoff() { try? game?.startRunoff(); changed() }

    // Result

    func revealChancer() {
        guard let g = game, g.phase == .result, !revealed else { return }
        Haptics.heavy()
        revealed = true
        changed()
    }

    #if DEBUG
    /** Debug builds only: `-TCDemo <scene>` opens straight on a screen, for the screenshot check. */
    func runDemo(_ scene: String) {
        Demo.show(self, scene: scene)
    }

    func demoSetHints(_ on: Bool) { hintsOn = on }
    func demoResetSeating() { savedSeating = Array(1...players) }
    func demoShowCard() { try? game?.markSeen(); showingCard = true; changed() }
    func demoReveal() { revealed = true; changed() }
    func demoChanged() { changed() }
    #endif
}
