import SwiftUI

/** The opening screen: players, seating, hints, Start game. */
struct MenuView: View {
    @EnvironmentObject private var c: GameController

    var body: some View {
        ScreenLayout {
            MaskShape()
                .fill(Palette.brass, style: FillStyle(eoFill: true))
                .frame(width: 84, height: 84)
                .padding(.top, 12)
            Text("The Chancer").titleStyle(44)
            Text(Strings.tagline).bodyStyle().padding(.top, 4)

            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Players").labelStyle()
                    Text("3 to 20").font(Fonts.body(13)).foregroundStyle(Palette.ivoryDim)
                }
                Spacer()
                StepperButton(symbol: "minus", label: "Fewer players", enabled: c.players > Game.minPlayers) {
                    c.players -= 1
                }
                Text("\(c.players)")
                    .font(Fonts.display(36))
                    .foregroundStyle(Palette.brass)
                    .frame(width: 60)
                    .contentTransition(.numericText())
                    .animation(.snappy, value: c.players)
                StepperButton(symbol: "plus", label: "More players", enabled: c.players < Game.maxPlayers) {
                    c.players += 1
                }
            }
            .padding(16)
            .panel()
            .padding(.top, 32)

            Button {
                c.seatingOpen = true
            } label: {
                MenuRow(title: "Seating order", detail: "Who sits where, round the table") {
                    Image(systemName: "arrow.up.arrow.down")
                        .font(.system(size: 18, weight: .medium))
                        .foregroundStyle(Palette.ivory)
                }
            }
            .buttonStyle(.plain)
            .padding(.top, 12)

            MenuRow(title: "Chancer hints", detail: Strings.hintsBody) {
                Toggle("Chancer hints", isOn: $c.hintsOn)
                    .labelsHidden()
                    .tint(Palette.brass)
            }
            .contentShape(Rectangle())
            .onTapGesture { c.hintsOn.toggle() }
            .padding(.top, 12)
        } buttons: {
            Button("Start game") { c.newGame(fromMenu: true) }
                .buttonStyle(BrassButtonStyle())
            Button("How to play") { c.howToOpen = true }
                .buttonStyle(QuietButtonStyle())
        }
    }
}

private struct MenuRow<Trailing: View>: View {
    let title: String
    let detail: String
    @ViewBuilder var trailing: () -> Trailing

    var body: some View {
        HStack(spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(Fonts.bold(17)).foregroundStyle(Palette.ivory)
                Text(detail).font(Fonts.body(13)).foregroundStyle(Palette.ivoryDim)
                    .fixedSize(horizontal: false, vertical: true)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            trailing()
        }
        .padding(16)
        .panel()
    }
}

private struct StepperButton: View {
    let symbol: String
    let label: String
    let enabled: Bool
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            Image(systemName: symbol)
                .font(.system(size: 17, weight: .semibold))
                .foregroundStyle(Palette.ivory)
                .frame(width: 44, height: 44)
                .background(Circle().fill(Palette.tint))
        }
        .disabled(!enabled)
        .opacity(enabled ? 1 : 0.35)
        .accessibilityLabel(label)
    }
}

/** The Chancer's mask (the Android `ic_logo` path, a 24 x 24 viewport). Fill with even-odd for the eye holes. */
struct MaskShape: Shape {
    func path(in rect: CGRect) -> Path {
        let s = min(rect.width, rect.height) / 24
        let ox = rect.midX - 12 * s
        let oy = rect.midY - 12 * s
        func p(_ x: CGFloat, _ y: CGFloat) -> CGPoint { CGPoint(x: ox + x * s, y: oy + y * s) }
        var path = Path()
        path.move(to: p(2, 9))
        path.addCurve(to: p(8, 6.5), control1: p(2, 6.5), control2: p(5, 6))
        path.addCurve(to: p(12, 8), control1: p(10, 7), control2: p(11, 8))
        path.addCurve(to: p(16, 6.5), control1: p(13, 8), control2: p(14, 7))
        path.addCurve(to: p(22, 9), control1: p(19, 6), control2: p(22, 6.5))
        path.addCurve(to: p(17, 16), control1: p(22, 13), control2: p(20, 16))
        path.addCurve(to: p(12, 14), control1: p(14.5, 16), control2: p(13.5, 14))
        path.addCurve(to: p(7, 16), control1: p(10.5, 14), control2: p(9.5, 16))
        path.addCurve(to: p(2, 9), control1: p(4, 16), control2: p(2, 13))
        path.closeSubpath()
        for cx in [7.5, 16.5] as [CGFloat] {
            path.addEllipse(in: CGRect(x: ox + (cx - 2.3) * s, y: oy + (10.6 - 1.5) * s, width: 4.6 * s, height: 3 * s))
        }
        return path
    }
}
