import SwiftUI

/** The phone goes round: each player types their name if they like, holds the card, then passes on. */
struct RevealView: View {
    @EnvironmentObject private var c: GameController
    @FocusState private var editingName: Bool

    var body: some View {
        if let g = c.game {
            let player = g.currentPlayer
            ScreenLayout {
                ChipView(player: player, name: c.chipName(player), size: 64)
                HStack(spacing: 6) {
                    TextField(
                        "",
                        text: Binding(get: { c.names[player] ?? "" }, set: { c.setName(player, $0) }),
                        prompt: Text("Player \(player)").foregroundStyle(Palette.muted)
                    )
                    .font(Fonts.display(30))
                    .foregroundStyle(Palette.ivory)
                    .multilineTextAlignment(.center)
                    .textInputAutocapitalization(.words)
                    .autocorrectionDisabled()
                    .submitLabel(.done)
                    .focused($editingName)
                    .fixedSize()
                    .frame(minWidth: 120)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 2)
                    .overlay(alignment: .bottom) {
                        DashedUnderline()
                    }
                    Image(systemName: "pencil")
                        .font(.system(size: 16, weight: .semibold))
                        .foregroundStyle(Palette.brass)
                }
                .padding(.top, 8)
                .onTapGesture { editingName = true }
                .accessibilityLabel("Your name")
                Text("Your turn. Tap your name to change it.").bodyStyle().padding(.top, 6)

                RevealCard(card: g.card(for: player), showing: c.showingCard) { down in
                    if down { editingName = false }
                    c.holdCard(down)
                }
                .padding(.horizontal, 12)
                .padding(.top, 24)

                Text(c.showingCard ? "Let go to hide" : "Hold the card to see it. Keep it to yourself.")
                    .font(Fonts.body(13))
                    .foregroundStyle(Palette.muted)
                    .multilineTextAlignment(.center)
                    .padding(.top, 12)
            } buttons: {
                Button(g.nextPlayer.map { "Pass to \(c.name($0))  →" } ?? "Everyone's seen it  →") {
                    editingName = false
                    c.passOn()
                }
                .buttonStyle(BrassButtonStyle())
                .disabled(!g.currentHasSeen)
            }
            .id(player)
            .transition(.opacity)
            .animation(.easeOut(duration: 0.2), value: player)
        }
    }
}

private struct DashedUnderline: View {
    var body: some View {
        Rectangle()
            .stroke(Palette.brass.opacity(0.6), style: StrokeStyle(lineWidth: 1.5, dash: [4, 3]))
            .frame(height: 1)
    }
}

/**
 * The card: hold to see it, let go to hide it. Both faces are the same dim
 * felt, so nobody across the table sees a flash of colour. Only the pips,
 * icon and words differ.
 */
struct RevealCard: View {
    let card: Card
    let showing: Bool
    let onHold: (Bool) -> Void

    @GestureState private var pressed = false

    var body: some View {
        ZStack {
            if showing { face } else { cover }
        }
        .frame(maxWidth: .infinity)
        .frame(height: 300)
        .background(RoundedRectangle(cornerRadius: 18).fill(Palette.cardFace))
        .overlay(RoundedRectangle(cornerRadius: 18).strokeBorder(Palette.ivory.opacity(0.55), lineWidth: 2))
        .shadow(color: .black.opacity(0.35), radius: 8, y: 4)
        .scaleEffect(pressed ? 0.97 : 1)
        .animation(.easeOut(duration: pressed ? 0.09 : 0.14), value: pressed)
        .contentShape(Rectangle())
        .gesture(
            DragGesture(minimumDistance: 0)
                .updating($pressed) { _, state, _ in state = true }
                .onChanged { _ in onHold(true) }
                .onEnded { _ in onHold(false) }
        )
        .onChange(of: pressed) { _, down in if !down { onHold(false) } }
        .accessibilityElement(children: .combine)
        .accessibilityLabel(showing ? accessibleFace : "Hold to reveal")
        .accessibilityAddTraits(.isButton)
    }

    private var accessibleFace: String {
        switch card {
        case let .imposter(hint): return "You're the Chancer. " + (hint.map { "Hint: \($0)" } ?? "No word for you. Bluff it.")
        case let .topic(category, word): return "The word is \(word). \(category)."
        }
    }

    private var cover: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 11)
                .strokeBorder(Palette.brass.opacity(0.5), lineWidth: 1.5)
                .padding(10)
            RoundedRectangle(cornerRadius: 8)
                .strokeBorder(Palette.brass.opacity(0.25), lineWidth: 1)
                .padding(16)
            VStack(spacing: 14) {
                Image(systemName: "touchid")
                    .font(.system(size: 56, weight: .light))
                    .foregroundStyle(Palette.brass)
                Text("Hold to reveal").font(Fonts.display(24)).foregroundStyle(Palette.ivory)
            }
        }
    }

    private var face: some View {
        ZStack {
            RoundedRectangle(cornerRadius: 12)
                .strokeBorder(Palette.ivory.opacity(0.25), lineWidth: 1)
                .padding(8)
            switch card {
            case let .imposter(hint):
                CardPips(pip: "♦\u{FE0E}", color: Palette.pipRed)
                VStack(spacing: 0) {
                    MaskShape()
                        .fill(Palette.pipRed, style: FillStyle(eoFill: true))
                        .frame(width: 56, height: 56)
                        .padding(.bottom, 6)
                    Text("Your role").labelStyle(Palette.pipRed)
                    Text("You're the\nChancer")
                        .font(Fonts.display(38))
                        .foregroundStyle(Palette.ivory)
                        .multilineTextAlignment(.center)
                        .padding(.top, 8)
                    Text(hint.map { "Hint: \($0)" } ?? "No word for you. Bluff it.")
                        .font(Fonts.body(14))
                        .foregroundStyle(Palette.ivoryDim)
                        .multilineTextAlignment(.center)
                        .padding(.top, 12)
                }
                .padding(28)
            case let .topic(category, word):
                CardPips(pip: "♠\u{FE0E}", color: Palette.brass)
                VStack(spacing: 0) {
                    Text("The word is").labelStyle()
                    Text(word)
                        .font(Fonts.display(word.count > 14 ? 34 : 44))
                        .foregroundStyle(Palette.ivory)
                        .multilineTextAlignment(.center)
                        .minimumScaleFactor(0.6)
                        .padding(.top, 8)
                    Text(category)
                        .font(Fonts.body(14))
                        .foregroundStyle(Palette.ivory)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 5)
                        .background(Capsule().fill(Palette.tint))
                        .padding(.top, 12)
                }
                .padding(28)
            }
        }
    }
}

/** A suit pip in the top left corner and an upside-down one bottom right. */
struct CardPips: View {
    let pip: String
    let color: Color

    var body: some View {
        ZStack {
            Text(pip).font(Fonts.display(22)).foregroundStyle(color)
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .topLeading)
                .padding(.leading, 16).padding(.top, 12)
            Text(pip).font(Fonts.display(22)).foregroundStyle(color)
                .rotationEffect(.degrees(180))
                .frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomTrailing)
                .padding(.trailing, 16).padding(.bottom, 12)
        }
        .accessibilityHidden(true)
    }
}
