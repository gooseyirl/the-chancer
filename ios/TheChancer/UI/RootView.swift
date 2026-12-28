import SwiftUI

/** One screen at a time, like the Android activity: the menu, then each phase of the round. */
struct RootView: View {
    @EnvironmentObject private var c: GameController

    private enum Screen: Hashable { case menu, reveal, discuss, tie, vote, result }

    private var screen: Screen {
        guard let g = c.game else { return .menu }
        switch g.phase {
        case .reveal: return .reveal
        case .discuss: return .discuss
        case .vote: return g.runoffPending ? .tie : .vote
        case .result: return g.runoffPending ? .tie : .result
        }
    }

    var body: some View {
        ZStack {
            FeltBackground()
            VStack(spacing: 0) {
                if c.game != nil { TopBar() }
                Group {
                    switch screen {
                    case .menu: MenuView()
                    case .reveal: RevealView()
                    case .discuss: DiscussView()
                    case .tie: TieView()
                    case .vote: VoteView()
                    case .result: ResultView()
                    }
                }
                .id(screen)
                .transition(.asymmetric(
                    insertion: .opacity.combined(with: .offset(y: 18)),
                    removal: .opacity
                ))
            }
            .animation(.easeOut(duration: 0.22), value: screen)
        }
        .tint(Palette.brass)
        .sheet(isPresented: $c.seatingOpen) {
            SeatingSheet()
                .environmentObject(c)
        }
        .alert("End this game?", isPresented: $c.quitAsked) {
            Button("Keep playing", role: .cancel) {}
            Button("End game", role: .destructive) { c.toMenu() }
        } message: {
            Text("The round will be lost and you'll go back to the menu.")
        }
        .alert("How to play", isPresented: $c.howToOpen) {
            Button("OK", role: .cancel) {}
        } message: {
            Text(Strings.howToPlay)
        }
    }
}

/** During a round: a way back to the menu, progress, and the seating. */
struct TopBar: View {
    @EnvironmentObject private var c: GameController

    var body: some View {
        HStack(spacing: 12) {
            Button {
                c.askToQuit()
            } label: {
                Image(systemName: "xmark")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(Palette.ivoryDim)
                    .frame(width: 36, height: 36)
                    .background(Circle().fill(Palette.tint))
            }
            .accessibilityLabel("End game")
            if let g = c.game { Progress(game: g) }
            Spacer()
            Button {
                c.seatingOpen = true
            } label: {
                Label("Seats", systemImage: "arrow.up.arrow.down")
                    .labelStyle(.titleAndIcon)
            }
            .buttonStyle(PillButtonStyle())
        }
        .padding(.horizontal, 20)
        .frame(height: 52)
    }

    /** Dots for the reveal (one per player, the current one long), "Vote n of m" while voting. */
    private struct Progress: View {
        let game: Game

        var body: some View {
            let turn = game.order.filter { game.hadTurn($0) }.count
            switch game.phase {
            case .reveal where game.playerCount <= 10:
                HStack(spacing: 6) {
                    ForEach(0..<game.playerCount, id: \.self) { i in
                        Capsule()
                            .fill(i == turn ? Palette.brass : i < turn ? Palette.brass.opacity(0.5) : Palette.ivory.opacity(0.18))
                            .frame(width: i == turn ? 22 : 8, height: 8)
                    }
                }
                .accessibilityElement()
                .accessibilityLabel("Card \(turn + 1) of \(game.playerCount)")
            case .reveal:
                Text("Card \(turn + 1) of \(game.playerCount)").font(Fonts.body(13)).foregroundStyle(Palette.ivoryDim)
            case .vote where !game.runoffPending:
                Text("Vote \(turn + 1) of \(game.playerCount)").font(Fonts.body(13)).foregroundStyle(Palette.ivoryDim)
            default:
                EmptyView()
            }
        }
    }
}

/** A screen: content that scrolls when it must, and its buttons pinned to the bottom. */
struct ScreenLayout<Content: View, Buttons: View>: View {
    var scrolls = true
    @ViewBuilder var content: () -> Content
    @ViewBuilder var buttons: () -> Buttons

    var body: some View {
        VStack(spacing: 0) {
            if scrolls {
                GeometryReader { geo in
                    ScrollView {
                        VStack(spacing: 0) { content() }
                            .padding(.horizontal, 24)
                            .padding(.vertical, 16)
                            .frame(maxWidth: 560)
                            .frame(maxWidth: .infinity, minHeight: geo.size.height)
                    }
                    .scrollBounceBehavior(.basedOnSize)
                }
            } else {
                VStack(spacing: 0) { content() }
                    .padding(.horizontal, 24)
                    .padding(.vertical, 16)
                    .frame(maxWidth: 560)
                    .frame(maxWidth: .infinity, maxHeight: .infinity)
            }
            VStack(spacing: 4) { buttons() }
                .padding(.horizontal, 24)
                .padding(.top, 8)
                .padding(.bottom, 12)
                .frame(maxWidth: 560)
        }
    }
}
