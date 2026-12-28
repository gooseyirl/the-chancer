import SwiftUI

/**
 * Poker-chip avatars: a coloured disc with a dashed edge, showing the first
 * letter of the player's name, or their number while they have no name.
 * Same colours as the Android `Chips`.
 */
enum Chips {
    static let colors: [UInt32] = [
        0xD4B06A, // brass
        0x5FA8D3, // blue
        0xB07CC6, // purple
        0xE3DDC8, // ivory
        0xD9534F, // red
        0x4FB3A9, // teal
        0xE08A4B, // orange
        0xD88BB0, // pink
    ]

    static func rgb(_ player: Int) -> UInt32 {
        let n = colors.count
        return colors[((player - 1) % n + n) % n]
    }

    static func color(_ player: Int) -> Color { Color(hex: rgb(player)) }

    /** Dark text on light chips, white on the darker ones. */
    static func textColor(_ player: Int) -> Color {
        let c = rgb(player)
        let lum = 0.299 * Double((c >> 16) & 0xFF) + 0.587 * Double((c >> 8) & 0xFF) + 0.114 * Double(c & 0xFF)
        return lum > 150 ? Color(hex: 0x14201A) : .white
    }

    static func label(_ player: Int, name: String?) -> String {
        let n = (name ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        guard let first = n.first else { return String(player) }
        return String(first).uppercased()
    }
}

struct ChipView: View {
    let player: Int
    /** The player's own name, or nil to show their number. */
    let name: String?
    var size: CGFloat = 48

    var body: some View {
        let w = max(size / 18, 2)
        ZStack {
            Circle().fill(Chips.color(player))
            Circle()
                .inset(by: w / 2)
                .stroke(Color.white.opacity(0.8), style: StrokeStyle(lineWidth: w, dash: [w * 1.6, w * 1.1]))
            Text(Chips.label(player, name: name))
                .font(Fonts.bold(size * 0.42))
                .foregroundStyle(Chips.textColor(player))
                .minimumScaleFactor(0.5)
        }
        .frame(width: size, height: size)
        .accessibilityHidden(true)
    }
}
