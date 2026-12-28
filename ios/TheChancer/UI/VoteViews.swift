import SwiftUI

/** Everyone has seen their card: whoever got the phone first opens the discussion. */
struct DiscussView: View {
    @EnvironmentObject private var c: GameController

    var body: some View {
        if let g = c.game {
            let p = g.firstSpeaker
            ScreenLayout {
                ChipView(player: p, name: c.chipName(p), size: 88)
                Text("\(c.name(p)) goes first").titleStyle(34).padding(.top, 16)
                Text(Strings.discussBody).bodyStyle().padding(.top, 12)
            } buttons: {
                Button("Start voting") { c.startVoting() }
                    .buttonStyle(BrassButtonStyle())
            }
        }
    }
}

/** Each player in turn, in seating order, taps who they think the Chancer is. */
struct VoteView: View {
    @EnvironmentObject private var c: GameController
    @State private var picked: Int?

    private let columns = [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)]

    var body: some View {
        if let g = c.game {
            let voter = g.currentPlayer
            ScreenLayout {
                Text(g.isRunoff ? "\(c.name(voter)), vote again" : "\(c.name(voter)), who's the Chancer?")
                    .titleStyle(28)
                Text(g.nextPlayer.map { "Tap a player, then pass to \(c.name($0))." } ?? "Tap a player. You're the last to vote.")
                    .bodyStyle()
                    .padding(.top, 6)
                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(g.order.filter { !g.isRunoff || g.candidates.contains($0) }, id: \.self) { p in
                        let canPick = g.choices(for: voter).contains(p)
                        Button {
                            guard picked == nil else { return }
                            Haptics.light()
                            picked = p
                            // A moment of feedback before the next voter's screen.
                            DispatchQueue.main.asyncAfter(deadline: .now() + 0.16) {
                                picked = nil
                                c.vote(p)
                            }
                        } label: {
                            VStack(spacing: 8) {
                                ChipView(player: p, name: c.chipName(p), size: 52)
                                Text(c.name(p))
                                    .font(Fonts.body(16))
                                    .foregroundStyle(Palette.ivory)
                                    .lineLimit(1)
                            }
                            .frame(maxWidth: .infinity)
                            .padding(.horizontal, 8)
                            .padding(.vertical, 16)
                            .panel(selected: picked == p)
                            .contentShape(RoundedRectangle(cornerRadius: 14))
                        }
                        .buttonStyle(.plain)
                        .disabled(!canPick)
                        .opacity(canPick ? 1 : 0.35)
                    }
                }
                .padding(.top, 18)
            } buttons: {
                Button("↶  Undo last vote") { c.undoVote() }
                    .buttonStyle(QuietButtonStyle())
                    .opacity(g.canUndoVote ? 1 : 0)
                    .disabled(!g.canUndoVote)
            }
            // Same screen, new voter: a soft fade so the change is noticed.
            .id("\(voter)-\(g.isRunoff)")
            .transition(.opacity)
            .animation(.easeOut(duration: 0.18), value: voter)
        }
    }
}

/** The vote tied: talk it out, then one runoff between the tied players. */
struct TieView: View {
    @EnvironmentObject private var c: GameController

    var body: some View {
        if let g = c.game {
            ScreenLayout {
                Text("It's a tie").titleStyle(36)
                FlowRow(players: g.candidates)
                    .padding(.top, 20)
                Text("Talk it out, then vote again, only between them.").bodyStyle().padding(.top, 20)
            } buttons: {
                Button("Vote again") { c.startRunoff() }
                    .buttonStyle(BrassButtonStyle())
            }
        }
    }

    private struct FlowRow: View {
        @EnvironmentObject private var c: GameController
        let players: [Int]

        var body: some View {
            let columns = [GridItem(.adaptive(minimum: 84), spacing: 8)]
            LazyVGrid(columns: columns, spacing: 16) {
                ForEach(players, id: \.self) { p in
                    VStack(spacing: 6) {
                        ChipView(player: p, name: c.chipName(p), size: 64)
                        Text(c.name(p)).font(Fonts.body(15)).foregroundStyle(Palette.ivory).lineLimit(1)
                    }
                }
            }
            .frame(maxWidth: players.count <= 3 ? CGFloat(players.count) * 100 : .infinity)
        }
    }
}
