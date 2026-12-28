import SwiftUI

/** The most-voted player is shown as accused; tapping the card reveals the verdict and the real Chancer. */
struct ResultView: View {
    @EnvironmentObject private var c: GameController
    @State private var flip: Double = 0

    var body: some View {
        if let g = c.game, let outcome = g.outcome {
            let caught: Bool = { if case let .accused(_, _, isImposter) = outcome { return isImposter } else { return false } }()
            ScreenLayout {
                Text(title(outcome)).titleStyle(30)
                Button {
                    guard !c.revealed else { return }
                    flip = 90
                    c.revealChancer()
                    withAnimation(.easeOut(duration: 0.32)) { flip = 0 }
                } label: {
                    card(g, outcome, caught: caught)
                }
                .buttonStyle(.plain)
                .rotation3DEffect(.degrees(flip), axis: (x: 0, y: 1, z: 0), perspective: 0.6)
                .padding(.horizontal, 12)
                .padding(.top, 16)

                OtherVotes(game: g)
                    .padding(.top, 14)

                if c.revealed {
                    Text("The word was \(g.word) (\(g.category)).")
                        .bodyStyle()
                        .padding(.top, 18)
                }
            } buttons: {
                VStack(spacing: 4) {
                    Button("Play again") { c.newGame(fromMenu: false) }
                        .buttonStyle(BrassButtonStyle())
                    Button("Menu") { c.toMenu() }
                        .buttonStyle(QuietButtonStyle())
                }
                .opacity(c.revealed ? 1 : 0)
                .disabled(!c.revealed)
                .animation(.easeOut(duration: 0.25).delay(0.25), value: c.revealed)
            }
        }
    }

    private func title(_ outcome: Game.Outcome) -> String {
        if case .accused = outcome { return "The group accuses" }
        return "No agreement"
    }

    @ViewBuilder
    private func card(_ g: Game, _ outcome: Game.Outcome, caught: Bool) -> some View {
        let revealed = c.revealed
        let edge = revealed ? (caught ? Palette.caught : Palette.pipRed).opacity(0.7) : Palette.ivory.opacity(0.55)
        let fill = revealed ? (caught ? Palette.caughtCard : Palette.wrongCard) : Palette.cardFace
        ZStack {
            RoundedRectangle(cornerRadius: 12)
                .strokeBorder(Palette.ivory.opacity(0.25), lineWidth: 1)
                .padding(8)
            if revealed {
                CardPips(pip: caught ? "♠\u{FE0E}" : "♦\u{FE0E}", color: caught ? Palette.caught : Palette.pipRed)
            } else {
                CardPips(pip: "?", color: Palette.brass)
            }
            VStack(spacing: 0) {
                if revealed { verdict(g, outcome, caught: caught) } else { accused(outcome) }
            }
            .padding(.horizontal, 24)
            .padding(.vertical, 28)
        }
        .frame(maxWidth: .infinity)
        .background(RoundedRectangle(cornerRadius: 18).fill(fill))
        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(edge, lineWidth: 2))
        .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
        .contentShape(RoundedRectangle(cornerRadius: 18))
    }

    @ViewBuilder
    private func accused(_ outcome: Game.Outcome) -> some View {
        switch outcome {
        case let .accused(player, votes, _):
            ChipView(player: player, name: c.chipName(player), size: 72)
            Text(c.name(player)).font(Fonts.display(34)).foregroundStyle(Palette.ivory)
                .multilineTextAlignment(.center).padding(.top, 8)
            Text(Strings.votes(votes)).font(Fonts.body(16)).foregroundStyle(Palette.ivoryDim).padding(.top, 2)
            Text("Tap to see if they're the Chancer").font(Fonts.bold(15)).foregroundStyle(Palette.brass)
                .multilineTextAlignment(.center).padding(.top, 16)
        case .noAgreement:
            Text("?").font(Fonts.display(34)).foregroundStyle(Palette.ivory)
            Text("The vote tied twice, so nobody is accused. The Chancer gets away with it.")
                .font(Fonts.body(16)).foregroundStyle(Palette.ivoryDim)
                .multilineTextAlignment(.center).padding(.top, 2)
            Text("Tap to reveal the Chancer").font(Fonts.bold(15)).foregroundStyle(Palette.brass)
                .multilineTextAlignment(.center).padding(.top, 16)
        }
    }

    @ViewBuilder
    private func verdict(_ g: Game, _ outcome: Game.Outcome, caught: Bool) -> some View {
        let color = caught ? Palette.caught : Palette.pipRed
        let chancer = g.imposter
        let verdictText: String = {
            if caught { return "✓ Caught!" }
            if case .accused = outcome { return "✗ Wrong!" }
            return "✗ Got away!"
        }()
        Text(verdictText).font(Fonts.display(30)).foregroundStyle(color)
        if case let .accused(player, _, false) = outcome {
            HStack(spacing: 8) {
                ChipView(player: player, name: c.chipName(player), size: 22)
                Text("\(c.name(player)) was innocent").font(Fonts.body(15)).foregroundStyle(Palette.ivoryDim)
            }
            .padding(.top, 10)
        }
        // The real Chancer is the headline: label, big chip, big name.
        Text("The Chancer was").labelStyle(color).padding(.top, 14)
        ChipView(player: chancer, name: c.chipName(chancer), size: 96).padding(.top, 10)
        Text(c.name(chancer)).font(Fonts.display(46)).foregroundStyle(Palette.ivory)
            .multilineTextAlignment(.center).minimumScaleFactor(0.6).padding(.top, 8)
        if case let .accused(_, votes, true) = outcome {
            Text("Found with \(Strings.votes(votes))").font(Fonts.body(16)).foregroundStyle(Palette.ivoryDim).padding(.top, 2)
        }
        Text(caught ? "The group wins!" : "The Chancer wins!")
            .font(Fonts.bold(18)).foregroundStyle(Palette.ivory).padding(.top, 16)
    }
}

/** Everyone else who got votes, most first: a small extra under the card. */
private struct OtherVotes: View {
    @EnvironmentObject private var c: GameController
    let game: Game

    var body: some View {
        let accused: Int? = { if case let .accused(p, _, _) = game.outcome { return p } else { return nil } }()
        let others = game.tally.filter { $0.key != accused }.sorted {
            $0.value != $1.value ? $0.value > $1.value
                : (game.order.firstIndex(of: $0.key) ?? 0) < (game.order.firstIndex(of: $1.key) ?? 0)
        }
        if !others.isEmpty {
            VStack(alignment: .leading, spacing: 0) {
                Text("Other votes").font(Fonts.bold(11)).tracking(2).textCase(.uppercase)
                    .foregroundStyle(Palette.muted)
                    .padding(.bottom, 4)
                ForEach(others, id: \.key) { entry in
                    let player = entry.key, votes = entry.value
                    HStack(spacing: 10) {
                        ChipView(player: player, name: c.chipName(player), size: 22)
                        Text(c.name(player)).font(Fonts.body(14)).foregroundStyle(Palette.ivoryDim)
                            .frame(maxWidth: .infinity, alignment: .leading)
                        Text(Strings.votes(votes)).font(Fonts.body(13)).foregroundStyle(Palette.muted)
                            .padding(.leading, 16)
                    }
                    .padding(.vertical, 4)
                }
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 10)
            .frame(minWidth: 200)
            .fixedSize()
            .panel()
        }
    }
}
