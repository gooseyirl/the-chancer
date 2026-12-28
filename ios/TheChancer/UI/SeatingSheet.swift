import SwiftUI

/**
 * Put players in the order they are sitting in, as a poker table or a list,
 * switchable at the top (the Android `SeatingDialog`). Done applies the new
 * order (player numbers, first seat first). Roles don't move with it: a
 * player keeps their number, name and card wherever they sit.
 */
struct SeatingSheet: View {
    @EnvironmentObject private var c: GameController
    @Environment(\.dismiss) private var dismiss
    @State private var seats: [Int] = []

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack {
                Button("Cancel") { dismiss() }
                    .font(Fonts.body(16))
                    .foregroundStyle(Palette.ivoryDim)
                Spacer()
                Button("Done") {
                    c.applySeating(seats)
                    dismiss()
                }
                .font(Fonts.bold(16))
                .foregroundStyle(Palette.brass)
            }
            .padding(.top, 16)

            Text("Seating order").font(Fonts.display(26)).foregroundStyle(Palette.ivory).padding(.top, 12)
            Text(Strings.seatingBody).font(Fonts.body(14)).foregroundStyle(Palette.ivoryDim)
                .fixedSize(horizontal: false, vertical: true)
                .padding(.top, 6)

            Picker("View", selection: $c.tableView) {
                Text("Table").tag(true)
                Text("List").tag(false)
            }
            .pickerStyle(.segmented)
            .frame(maxWidth: 220)
            .frame(maxWidth: .infinity)
            .padding(.vertical, 14)

            if c.tableView {
                TableSeating(seats: $seats)
            } else {
                ListSeating(seats: $seats)
            }
        }
        .padding(.horizontal, 20)
        .frame(maxHeight: .infinity, alignment: .top)
        .background(Palette.felt.ignoresSafeArea())
        .presentationDetents([.large])
        .presentationDragIndicator(.visible)
        .onAppear { seats = c.seatingOrder }
    }
}

private struct ListSeating: View {
    @EnvironmentObject private var c: GameController
    @Binding var seats: [Int]

    var body: some View {
        List {
            ForEach(Array(seats.enumerated()), id: \.element) { item in
                let index = item.offset, player = item.element
                HStack(spacing: 12) {
                    Text("\(index + 1)").font(Fonts.display(18)).foregroundStyle(Palette.brass).frame(width: 26)
                    ChipView(player: player, name: c.chipName(player), size: 36)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(c.name(player)).font(Fonts.bold(16)).foregroundStyle(Palette.ivory)
                        let notes = [
                            index == 0 ? "First" : nil,
                            index == seats.count - 1 ? "Last" : nil,
                            c.hadTurn(player) ? "Had their turn" : nil,
                        ].compactMap { $0 }
                        if !notes.isEmpty {
                            Text(notes.joined(separator: " · ")).font(Fonts.body(12)).foregroundStyle(Palette.muted)
                        }
                    }
                }
                .opacity(c.hadTurn(player) ? 0.6 : 1)
                .listRowBackground(Palette.panel)
                .listRowSeparatorTint(Palette.panelStroke)
            }
            .onMove { from, to in seats.move(fromOffsets: from, toOffset: to) }
        }
        .listStyle(.plain)
        .scrollContentBackground(.hidden)
        .environment(\.editMode, .constant(.active))
        .clipShape(RoundedRectangle(cornerRadius: 14))
    }
}

/**
 * The seating as a poker table: a long felt table with rounded ends, the
 * players' chips spaced evenly round it, clockwise from the top. Drag a chip
 * to another seat and the others slide round to make room. The first seat
 * (first to get the phone) and the last are marked.
 */
private struct TableSeating: View {
    @EnvironmentObject private var c: GameController
    @Binding var seats: [Int]
    @State private var dragging: Int?
    @State private var dragAt: CGPoint = .zero
    @State private var lastSeat: Int?

    var body: some View {
        GeometryReader { geo in
            let layout = TableLayout(size: geo.size, count: seats.count)
            let order = displayOrder(layout)
            ZStack {
                table(layout)
                ForEach(Array(order.enumerated()), id: \.element) { item in
                    let i = item.offset, player = item.element
                    let seat = layout.seat(i)
                    let lifted = player == dragging
                    SeatChip(
                        player: player,
                        name: c.name(player),
                        chipName: c.chipName(player),
                        radius: layout.chipR * (lifted ? 1.18 : 1),
                        badge: lifted ? nil : (i == 0 ? .first : i == order.count - 1 ? .last : nil),
                        nameAbove: seat.normal.dy < -0.6,
                        done: c.hadTurn(player) && !lifted
                    )
                    .position(lifted ? dragAt : seat.point)
                    .zIndex(lifted ? 1 : 0)
                    .animation(lifted ? nil : .spring(response: 0.3, dampingFraction: 0.85), value: order)
                }
            }
            .contentShape(Rectangle())
            .gesture(
                DragGesture(minimumDistance: 0, coordinateSpace: .local)
                    .onChanged { v in
                        if dragging == nil {
                            guard let hit = hitTest(v.startLocation, layout) else { return }
                            Haptics.heavy()
                            dragging = hit
                        }
                        dragAt = v.location
                        let seat = layout.nearestSeat(v.location)
                        if seat != lastSeat { if lastSeat != nil { Haptics.tick() }; lastSeat = seat }
                    }
                    .onEnded { _ in
                        guard dragging != nil else { return }
                        let newOrder = displayOrder(layout)
                        withAnimation(.spring(response: 0.3, dampingFraction: 0.85)) {
                            seats = newOrder
                            dragging = nil
                        }
                        lastSeat = nil
                    }
            )
        }
        .frame(minHeight: 380, maxHeight: 520)
    }

    /** The seats as they look now: while dragging, the dragged chip is inserted at the seat nearest the finger. */
    private func displayOrder(_ layout: TableLayout) -> [Int] {
        guard let drag = dragging else { return seats }
        var rest = seats.filter { $0 != drag }
        rest.insert(drag, at: min(layout.nearestSeat(dragAt), rest.count))
        return rest
    }

    private func hitTest(_ at: CGPoint, _ layout: TableLayout) -> Int? {
        for (i, p) in seats.enumerated() {
            let s = layout.seat(i).point
            if hypot(s.x - at.x, s.y - at.y) < layout.chipR * 1.6 { return p }
        }
        return nil
    }

    private func table(_ layout: TableLayout) -> some View {
        let r = layout.table
        return ZStack {
            Capsule()
                .fill(RadialGradient(colors: [Color(hex: 0x23664E), Palette.felt], center: .center, startRadius: 0, endRadius: r.height * 0.55))
            Capsule()
                .strokeBorder(LinearGradient(colors: [Color(hex: 0x7A5534), Color(hex: 0x4A301B)], startPoint: .topLeading, endPoint: .bottomTrailing), lineWidth: 9)
            Capsule()
                .strokeBorder(Palette.brass.opacity(0.4), lineWidth: 1.2)
                .padding(12)
            VStack(spacing: 0) {
                Image(systemName: "arrow.clockwise")
                    .font(.system(size: 18, weight: .medium))
                    .foregroundStyle(Palette.brass.opacity(0.35))
                    .padding(.bottom, 14)
                Text("The\nChancer").font(Fonts.display(20)).foregroundStyle(Palette.brass.opacity(0.8))
                    .multilineTextAlignment(.center)
                Text("Phone goes\nround clockwise").font(Fonts.body(11)).foregroundStyle(Palette.ivory.opacity(0.6))
                    .multilineTextAlignment(.center)
                    .padding(.top, 8)
            }
        }
        .frame(width: r.width, height: r.height)
        .position(x: r.midX, y: r.midY)
        .allowsHitTesting(false)
    }
}

/** Where the table and the seats go, the same geometry as the Android `TableSeatingView`. */
private struct TableLayout {
    let table: CGRect
    let path: CGRect
    let count: Int
    let chipR: CGFloat

    init(size: CGSize, count: Int) {
        let w = size.width, h = size.height
        let tableW = min(w * 0.34, 130)
        // Room above the top seat for its chip and "First" badge, and below the bottom one for its name.
        let top: CGFloat = 92
        table = CGRect(x: (w - tableW) / 2, y: top, width: tableW, height: max(h - 2 * top, tableW))
        path = table.insetBy(dx: -30, dy: -30)
        self.count = count
        chipR = min(22, TableLayout.perimeter(path) / CGFloat(max(count, 1)) / 2.6)
    }

    static func perimeter(_ r: CGRect) -> CGFloat {
        2 * (r.height - r.width) + .pi * r.width
    }

    /** Seat `i` of `count` round the stadium, clockwise from the top middle, with its outward normal. */
    func seat(_ i: Int) -> (point: CGPoint, normal: CGVector) {
        let r = path
        let rad = r.width / 2
        let straight = r.height - r.width
        var s = CGFloat(i) / CGFloat(count) * TableLayout.perimeter(r)
        let cx = r.midX, topC = r.minY + rad, botC = r.maxY - rad
        let quarter = .pi * rad / 2
        func arc(_ c: CGFloat, _ angle: CGFloat) -> (CGPoint, CGVector) {
            (CGPoint(x: cx + rad * cos(angle), y: c + rad * sin(angle)), CGVector(dx: cos(angle), dy: sin(angle)))
        }
        if s < quarter { return arc(topC, -.pi / 2 + s / rad) }
        s -= quarter
        if s < straight { return (CGPoint(x: r.maxX, y: topC + s), CGVector(dx: 1, dy: 0)) }
        s -= straight
        if s < 2 * quarter { return arc(botC, s / rad) }
        s -= 2 * quarter
        if s < straight { return (CGPoint(x: r.minX, y: botC - s), CGVector(dx: -1, dy: 0)) }
        s -= straight
        return arc(topC, .pi + s / rad)
    }

    func nearestSeat(_ at: CGPoint) -> Int {
        var best = 0
        var bestD = CGFloat.greatestFiniteMagnitude
        for i in 0..<count {
            let p = seat(i).point
            let d = hypot(p.x - at.x, p.y - at.y)
            if d < bestD { bestD = d; best = i }
        }
        return best
    }
}

private struct SeatChip: View {
    enum Badge { case first, last }

    let player: Int
    let name: String
    let chipName: String?
    let radius: CGFloat
    let badge: Badge?
    let nameAbove: Bool
    let done: Bool

    var body: some View {
        let label = Text(name.count > 10 ? String(name.prefix(9)) + "…" : name)
            .font(Fonts.body(12))
            .foregroundStyle(Palette.ivory)
            .lineLimit(1)
            .fixedSize()
        ZStack {
            ChipView(player: player, name: chipName, size: radius * 2)
                .shadow(color: .black.opacity(0.35), radius: 2, y: 2)
            if let badge {
                let color = badge == .first ? Palette.brass : Palette.ivory
                Circle().stroke(color, lineWidth: 2.5).frame(width: radius * 2 + 8, height: radius * 2 + 8)
                Text(badge == .first ? "FIRST" : "LAST")
                    .font(Fonts.bold(10)).tracking(1)
                    .foregroundStyle(Color(hex: 0x14201A))
                    .padding(.horizontal, 5)
                    .padding(.vertical, 1)
                    .background(RoundedRectangle(cornerRadius: 7).fill(color))
                    .offset(y: -radius - 5)
            }
            label.offset(y: nameAbove ? -radius - (badge != nil ? 24 : 12) : radius + 12)
        }
        .frame(width: radius * 2, height: radius * 2)
        .opacity(done ? 0.6 : 1)
    }
}
