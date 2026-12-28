import SwiftUI
import UIKit

/** The card table palette (Android `res/values/colors.xml`): dark green felt, ivory text, brass accents. */
enum Palette {
    static let feltLight = Color(hex: 0x1F5A45)
    static let felt = Color(hex: 0x123A2D)
    static let feltDark = Color(hex: 0x0A2219)
    static let cardFace = Color(hex: 0x143D30)
    static let panel = Color.black.opacity(0x38 / 255.0)
    static let panelStroke = Color(hex: 0xF1E9D6, alpha: 0x29 / 255.0)
    static let ivory = Color(hex: 0xF1E9D6)
    static let ivoryDim = Color(hex: 0xB8C4B8)
    static let muted = Color(hex: 0x8EA392)
    static let brass = Color(hex: 0xD4B06A)
    static let brassDark = Color(hex: 0xB08D4A)
    static let onBrass = Color(hex: 0x1A1408)
    static let pipRed = Color(hex: 0xD9534F)
    static let caught = Color(hex: 0x7FD3A0)
    static let caughtCard = Color(hex: 0x1B5A3E)
    static let wrongCard = Color(hex: 0x4A2024)
    static let tint = Color(hex: 0xF1E9D6, alpha: 0x24 / 255.0)
}

/** Playfair Display for headings, DM Sans for everything else (bundled, OFL). */
enum Fonts {
    static func display(_ size: CGFloat) -> Font { .custom("PlayfairDisplay-Bold", fixedSize: size) }
    static func body(_ size: CGFloat) -> Font { .custom("DMSans-Regular", fixedSize: size) }
    static func bold(_ size: CGFloat) -> Font { .custom("DMSans-Bold", fixedSize: size) }

    static func uiDisplay(_ size: CGFloat) -> UIFont { UIFont(name: "PlayfairDisplay-Bold", size: size) ?? .boldSystemFont(ofSize: size) }
    static func uiBody(_ size: CGFloat) -> UIFont { UIFont(name: "DMSans-Regular", size: size) ?? .systemFont(ofSize: size) }
    static func uiBold(_ size: CGFloat) -> UIFont { UIFont(name: "DMSans-Bold", size: size) ?? .boldSystemFont(ofSize: size) }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1) {
        self.init(
            .sRGB,
            red: Double((hex >> 16) & 0xFF) / 255,
            green: Double((hex >> 8) & 0xFF) / 255,
            blue: Double(hex & 0xFF) / 255,
            opacity: alpha
        )
    }
}

/** Green felt: a soft pool of light above the middle of the table. */
struct FeltBackground: View {
    var body: some View {
        GeometryReader { geo in
            RadialGradient(
                stops: [
                    .init(color: Palette.feltLight, location: 0),
                    .init(color: Palette.felt, location: 0.5),
                    .init(color: Palette.feltDark, location: 1),
                ],
                center: UnitPoint(x: 0.5, y: 0.38),
                startRadius: 0,
                endRadius: max(geo.size.height * 0.75, 520)
            )
        }
        .ignoresSafeArea()
    }
}

// Text styles from the Android theme.

extension View {
    func titleStyle(_ size: CGFloat = 30) -> some View {
        font(Fonts.display(size)).foregroundStyle(Palette.ivory).multilineTextAlignment(.center)
    }

    func bodyStyle(_ size: CGFloat = 15) -> some View {
        font(Fonts.body(size)).foregroundStyle(Palette.ivoryDim).multilineTextAlignment(.center).lineSpacing(3)
    }

    func labelStyle(_ color: Color = Palette.brass) -> some View {
        font(Fonts.bold(12)).tracking(2.2).textCase(.uppercase).foregroundStyle(color)
    }

    /** A dark translucent panel with a fine ivory edge, as on the menu. */
    func panel(selected: Bool = false) -> some View {
        background(
            RoundedRectangle(cornerRadius: 14)
                .fill(selected ? Palette.brass.opacity(0.15) : Palette.panel)
        )
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .strokeBorder(selected ? Palette.brass : Palette.panelStroke, lineWidth: selected ? 1.5 : 1)
        )
    }
}

/** The big brass button pinned to the bottom of most screens. */
struct BrassButtonStyle: ButtonStyle {
    @Environment(\.isEnabled) private var isEnabled

    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(Fonts.bold(18))
            .foregroundStyle(isEnabled ? Palette.onBrass : Palette.ivory.opacity(0.35))
            .frame(maxWidth: .infinity, minHeight: 60)
            .background(
                RoundedRectangle(cornerRadius: 14)
                    .fill(isEnabled ? (configuration.isPressed ? Palette.brassDark : Palette.brass) : Palette.ivory.opacity(0.1))
            )
            .contentShape(Rectangle())
    }
}

/** A quiet text button (How to play, Menu, Undo). */
struct QuietButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(Fonts.body(15))
            .foregroundStyle(Palette.ivoryDim)
            .padding(.horizontal, 16)
            .frame(minHeight: 44)
            .opacity(configuration.isPressed ? 0.5 : 1)
            .contentShape(Rectangle())
    }
}

/** A small rounded pill (the Seats button). */
struct PillButtonStyle: ButtonStyle {
    func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .font(Fonts.body(13))
            .foregroundStyle(Palette.ivory)
            .padding(.horizontal, 14)
            .frame(minHeight: 36)
            .background(Capsule().fill(Palette.tint))
            .opacity(configuration.isPressed ? 0.6 : 1)
            .contentShape(Capsule())
    }
}

enum Haptics {
    static func heavy() { UIImpactFeedbackGenerator(style: .heavy).impactOccurred() }
    static func light() { UIImpactFeedbackGenerator(style: .light).impactOccurred() }
    static func tick() { UISelectionFeedbackGenerator().selectionChanged() }
}
