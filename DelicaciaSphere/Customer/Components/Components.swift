//
//  Components.swift
//  DelicaciaSphere
//
//  The pieces every customer screen is built from.
//

import SwiftUI

/// The heading of a tab.
struct ScreenTitle: View {
    let text: String
    init(_ text: String) { self.text = text }
    var body: some View {
        Text(text).font(Theme.title(28)).foregroundStyle(Theme.ink).frame(maxWidth: .infinity, alignment: .leading).accessibilityAddTraits(.isHeader)
    }
}

struct Heading: View {
    let text: String
    var note: String?
    init(_ text: String, note: String? = nil) { self.text = text; self.note = note }
    var body: some View {
        VStack(alignment: .leading, spacing: 1) {
            Text(text).font(Theme.font(16, .semibold)).foregroundStyle(Theme.ink).accessibilityAddTraits(.isHeader)
            if let note { Text(note).font(Theme.font(.caption)).foregroundStyle(Theme.muted) }
        }
        .frame(maxWidth: .infinity, alignment: .leading)
    }
}

/// The wide main button, with the design's large lower corners.
struct PrimaryButton: View {
    let title: String
    var icon: String?
    var isBusy = false
    let action: () -> Void
    @Environment(\.isEnabled) private var isEnabled
    var body: some View {
        Button(action: action) {
            PrimaryLabel(title: title, icon: icon, isBusy: isBusy)
        }
        .buttonStyle(PressableStyle()).disabled(isBusy).opacity(isEnabled ? 1 : 0.45)
    }
}

/// How the main button looks, also for the links that cannot be a `PrimaryButton`.
struct PrimaryLabel: View {
    let title: String
    var icon: String?
    var isBusy = false
    var body: some View {
        HStack(spacing: 8) {
            if isBusy { ProgressView().tint(.white) } else if let icon { Image(systemName: icon) }
            Text(title).lineLimit(1).minimumScaleFactor(0.8)
        }
        .font(Theme.font(16, .medium)).foregroundStyle(.white)
        .frame(maxWidth: .infinity, minHeight: 54)
        .background(.tint, in: .rect(cornerRadii: .init(topLeading: 14, bottomLeading: 26, bottomTrailing: 26, topTrailing: 14), style: .continuous))
    }
}

/// The pale button for second choices; red for the ones that take something away.
struct SoftButton: View {
    let title: String
    var icon: String?
    var isRed = false
    var action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 8) { if let icon { Image(systemName: icon) }; Text(title).lineLimit(1).minimumScaleFactor(0.8) }
                .font(Theme.font(15, .medium))
                .foregroundStyle(isRed ? AnyShapeStyle(Theme.danger) : AnyShapeStyle(.tint))
                .frame(maxWidth: .infinity, minHeight: 50)
                .background(isRed ? AnyShapeStyle(Theme.danger.opacity(0.09)) : AnyShapeStyle(.tint.opacity(0.10)), in: .rect(cornerRadius: 14))
        }
        .buttonStyle(PressableStyle())
    }
}

struct CircleButton: View {
    let label: String
    let icon: String
    var isSolid = false
    var size: CGFloat = 42
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: size * 0.4, weight: .semibold))
                .foregroundStyle(isSolid ? AnyShapeStyle(.white) : AnyShapeStyle(Theme.ink))
                .frame(width: size, height: size)
                .background(isSolid ? AnyShapeStyle(.tint) : AnyShapeStyle(.white), in: .circle)
                .overlay { if !isSolid { Circle().stroke(Theme.line, lineWidth: 0.8) } }
                .shadow(color: .black.opacity(0.07), radius: 6, y: 2).contentShape(.circle)
        }
        .buttonStyle(PressableStyle(scale: 0.92)).accessibilityLabel(label)
    }
}

/// The small rounded button used in rows.
struct ChipButton: View {
    let title: String
    var icon: String?
    var isSoft = false
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 4) { if let icon { Image(systemName: icon).font(.system(size: 12, weight: .bold)) }; Text(title).lineLimit(1) }
                .font(Theme.font(13, .medium)).foregroundStyle(isSoft ? AnyShapeStyle(.tint) : AnyShapeStyle(.white))
                .padding(.horizontal, 14).frame(minHeight: 36)
                .background(isSoft ? AnyShapeStyle(.tint.opacity(0.10)) : AnyShapeStyle(.tint), in: .capsule).contentShape(.capsule)
        }
        .buttonStyle(PressableStyle()).fixedSize()
    }
}

/// The grey track with a white pill on the chosen option.
struct PillPicker<Value: Hashable>: View {
    let options: [(value: Value, label: String)]
    @Binding var selection: Value
    @Namespace private var pill
    var body: some View {
        HStack(spacing: 0) {
            ForEach(options, id: \.value) { option in
                let isOn = selection == option.value
                Button { withAnimation(.snappy(duration: 0.25)) { selection = option.value } } label: {
                    Text(option.label).font(Theme.font(13, isOn ? .semibold : .regular)).foregroundStyle(isOn ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.muted))
                        .lineLimit(1).minimumScaleFactor(0.7).padding(.horizontal, 4)
                        .frame(maxWidth: .infinity, minHeight: 40)
                        .background { if isOn { Capsule().fill(.white).shadow(color: .black.opacity(0.12), radius: 3, y: 1).matchedGeometryEffect(id: "pill", in: pill) } }
                        .contentShape(.capsule)
                }
                .buttonStyle(.plain).accessibilityAddTraits(isOn ? .isSelected : [])
            }
        }
        .padding(3).background(Theme.field, in: .capsule)
        .sensoryFeedback(.selection, trigger: selection)
    }
}

struct MoneyText: View {
    let amount: String
    var size: CGFloat = 15
    var body: some View { Text(Show.money(amount)).font(Theme.font(size, .semibold)).monospacedDigit().lineLimit(1).fixedSize() }
}

struct QuantityStepper: View {
    let quantity: Int
    var isBusy = false
    var minimum = 1
    let change: (Int) -> Void
    var body: some View {
        HStack(spacing: 2) {
            button("minus", "Less") { change(quantity - 1) }.disabled(quantity <= minimum).opacity(quantity <= minimum ? 0.35 : 1)
            Text("\(quantity)").font(Theme.font(15, .semibold)).monospacedDigit().contentTransition(.numericText()).frame(minWidth: 24)
                .accessibilityLabel("Quantity \(quantity)")
            button("plus", "More") { change(quantity + 1) }.disabled(quantity >= 50)
        }
        .padding(3).background(.tint.opacity(0.09), in: .capsule)
        .disabled(isBusy).opacity(isBusy ? 0.5 : 1)
    }
    private func button(_ icon: String, _ label: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: icon).font(.system(size: 13, weight: .bold)).foregroundStyle(.tint).frame(width: 32, height: 32).background(.white, in: .circle).contentShape(.circle)
        }
        .buttonStyle(PressableStyle(scale: 0.88)).accessibilityLabel(label)
    }
}

/// A labelled text field.
struct FormField: View {
    let title: String
    var prompt = ""
    var icon: String?
    var prefix: String?
    var isSecret = false
    var lines = 1
    @Binding var text: String
    @State private var isVisible = false
    @FocusState private var isFocused: Bool
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(title).font(Theme.font(13, .medium)).foregroundStyle(Theme.ink)
            HStack(spacing: 10) {
                if let icon { Image(systemName: icon).font(.system(size: 15)).foregroundStyle(isFocused ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.muted)).frame(width: 20) }
                if let prefix { Text(prefix).foregroundStyle(Theme.muted); Rectangle().fill(Theme.line).frame(width: 1, height: 22) }
                Group {
                    if isSecret, !isVisible { SecureField(prompt, text: $text) }
                    else if lines > 1 { TextField(prompt, text: $text, axis: .vertical).lineLimit(2...lines) }
                    else { TextField(prompt, text: $text) }
                }
                .focused($isFocused).accessibilityLabel(title)
                if isSecret {
                    Button { isVisible.toggle() } label: { Image(systemName: isVisible ? "eye" : "eye.slash").frame(width: 32, height: 40).contentShape(.rect) }
                        .foregroundStyle(Theme.muted).accessibilityLabel(isVisible ? "Hide password" : "Show password")
                }
            }
            .font(Theme.font(15)).padding(.horizontal, 14).padding(.vertical, lines > 1 ? 12 : 0).frame(minHeight: 52)
            .background(.white, in: .rect(cornerRadius: 12))
            .overlay { RoundedRectangle(cornerRadius: 12).stroke(isFocused ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.line), lineWidth: isFocused ? 1.5 : 1) }
            .contentShape(.rect).onTapGesture { isFocused = true }
        }
    }
}

struct FormProblem: View {
    let text: String?
    var body: some View {
        if let text {
            Label(text, systemImage: "exclamationmark.circle.fill").font(Theme.font(.footnote)).foregroundStyle(Theme.danger).frame(maxWidth: .infinity, alignment: .leading)
        }
    }
}

struct DoodleBackground: View {
    var body: some View {
        Theme.canvas.overlay { Image("doodle").resizable().scaledToFill() }.clipped().ignoresSafeArea().accessibilityHidden(true)
    }
}

/// An icon with a word or two: time, distance, delivery.
struct Fact: View {
    let icon: String
    let text: String
    var color: Color = Theme.muted
    var body: some View {
        HStack(spacing: 4) { Image(systemName: icon).foregroundStyle(color).font(.system(size: 12, weight: .semibold)); Text(text).lineLimit(1) }
            .font(Theme.font(12.5, .medium)).foregroundStyle(Theme.muted)
    }
}

struct Tag: View {
    let text: String
    let color: Color
    var body: some View {
        Text(text).font(Theme.font(11, .semibold)).foregroundStyle(color).lineLimit(1).fixedSize().padding(.horizontal, 9).padding(.vertical, 4).background(color.opacity(0.11), in: .capsule)
    }
}

struct OpenTag: View {
    let isOpen: Bool
    var body: some View {
        HStack(spacing: 5) { Circle().fill(isOpen ? Theme.success : Theme.danger).frame(width: 6, height: 6); Text(isOpen ? "Open now" : "Closed") }
            .font(Theme.font(11, .semibold)).foregroundStyle(isOpen ? Theme.success : Theme.danger).padding(.horizontal, 10).padding(.vertical, 5).background(.white, in: .capsule)
    }
}

/// The stars of a shop. A shop nobody rated yet says so instead of showing a star.
struct RatingLabel: View {
    let rating: String?
    let count: Int
    var body: some View {
        if let rating, count > 0 {
            HStack(spacing: 3) {
                Image(systemName: "star.fill").foregroundStyle(Theme.star).font(.system(size: 12))
                Text(rating).foregroundStyle(Theme.ink)
                Text("(\(count))").foregroundStyle(Theme.muted)
            }
            .font(Theme.font(12.5, .semibold)).fixedSize().accessibilityElement(children: .combine).accessibilityLabel("\(rating) stars, \(count) reviews")
        } else { Tag(text: "New", color: Theme.teal) }
    }
}

struct Stars: View {
    let rating: Double
    var size: CGFloat = 12
    var body: some View {
        HStack(spacing: 2) {
            ForEach(1...5, id: \.self) { n in Image(systemName: rating >= Double(n) ? "star.fill" : rating >= Double(n) - 0.5 ? "star.leadinghalf.filled" : "star") }
        }
        .font(.system(size: size)).foregroundStyle(Theme.star).accessibilityElement().accessibilityLabel("\(rating.formatted()) of 5 stars")
    }
}

struct ShopCardView: View {
    let shop: ShopCard
    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            RemoteImage(url: shop.coverUrl, width: 800, name: shop.name).frame(height: 128).grayscale(shop.isOpen ? 0 : 0.9)
                .overlay(alignment: .topLeading) { OpenTag(isOpen: shop.isOpen).padding(10) }
            VStack(alignment: .leading, spacing: 4) {
                HStack(spacing: 8) {
                    Text(shop.name).font(Theme.font(.headline)).foregroundStyle(Theme.ink).lineLimit(1)
                    Spacer(minLength: 0)
                    RatingLabel(rating: shop.rating, count: shop.reviewCount)
                }
                Text(shop.address ?? " ").font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(1)
                if shop.distanceKm != nil || shop.isTooFar || shop.fromPrice != nil {
                    HStack(spacing: 8) {
                        if let d = Show.distance(shop.distanceKm) { Fact(icon: "location.fill", text: d) }
                        if shop.isTooFar { Tag(text: shop.takesPickup ? "Pickup only" : "Too far", color: Theme.amber) }
                        if let from = shop.fromPrice { Fact(icon: "tag.fill", text: "From \(Show.money(from))") }
                    }
                }
            }
            .padding(.horizontal, 14).padding(.top, 30).padding(.bottom, 14)
            .overlay(alignment: .topLeading) {
                RemoteImage(url: shop.logoUrl, name: shop.name).frame(width: 48, height: 48).clipShape(.rect(cornerRadius: 12))
                    .overlay { RoundedRectangle(cornerRadius: 12).stroke(.white, lineWidth: 3) }.offset(x: 14, y: -24)
            }
        }
        .clipShape(.rect(cornerRadius: 16)).cardBackground().contentShape(.rect)
    }
}

/// The design's dish card: a round photo rising out of a box. The heart has the corner beside the photo to itself.
struct DishCardView: View {
    let dish: DishCard
    var body: some View {
        VStack(spacing: 3) {
            Text(dish.title).font(Theme.font(14.5, .semibold)).foregroundStyle(Theme.ink).lineLimit(2).multilineTextAlignment(.center)
                .frame(maxWidth: .infinity, minHeight: 42)
            Text(dish.shop.name).font(Theme.font(.caption)).foregroundStyle(Theme.muted).lineLimit(1)
            HStack(spacing: 6) {
                VStack(alignment: .leading, spacing: 0) {
                    if dish.hasSizes { Text("From").font(Theme.font(10)).foregroundStyle(Theme.muted) }
                    MoneyText(amount: dish.price, size: 14.5)
                }
                Spacer(minLength: 0)
                if let mins = dish.preparationTimeMins { Fact(icon: "clock", text: "\(mins) min").fixedSize() }
            }
            .frame(minHeight: 36, alignment: .bottom)
        }
        .padding(.top, 62).padding(.horizontal, 12).padding(.bottom, 12)
        .cardBackground()
        .overlay(alignment: .top) { DishPhoto(url: dish.imageUrl, name: dish.title, size: 104).offset(y: -46) }
        .padding(.top, 46)
        .contentShape(.rect).accessibilityElement(children: .combine)
    }
}

struct HeartButton: View {
    @Environment(AppSession.self) private var session
    let dishId: Int
    var size: CGFloat = 34
    var body: some View {
        let isFavorite = session.favoriteIds.contains(dishId)
        Button { Task { await session.toggleFavorite(dishId) } } label: {
            Image(systemName: isFavorite ? "heart.fill" : "heart").font(.system(size: size * 0.44, weight: .semibold))
                .foregroundStyle(isFavorite ? Theme.danger : Theme.muted).symbolEffect(.bounce, value: isFavorite)
                .frame(width: size, height: size).background(.white, in: .circle).overlay { Circle().stroke(Theme.line, lineWidth: 0.8) }
                .contentShape(Circle().inset(by: -5))
        }
        .buttonStyle(PressableStyle(scale: 0.88)).accessibilityLabel(isFavorite ? "Remove from favorites" : "Add to favorites")
        .sensoryFeedback(.impact(weight: .light), trigger: isFavorite)
    }
}

/// Soft rings around a symbol or drawing, a line on what is missing, and what to do about it.
struct EmptyState: View {
    let icon: String
    let title: String
    let text: String
    var button: String?
    var action: () -> Void = {}
    var body: some View {
        VStack(spacing: 6) {
            ZStack {
                Circle().fill(.tint.opacity(0.06)).frame(width: 116, height: 116)
                Circle().fill(.tint.opacity(0.10)).frame(width: 82, height: 82)
                if let drawing = Motion.symbol(icon) { Motion(name: drawing).frame(width: 104, height: 104) }
                else { Image(systemName: icon).font(.system(size: 28, weight: .medium)).foregroundStyle(.tint) }
            }
            .padding(.bottom, 8).accessibilityHidden(true)
            Text(title).font(Theme.font(.title3)).foregroundStyle(Theme.ink)
            Text(text).font(Theme.font(.subheadline)).foregroundStyle(Theme.muted)
            if let button { ChipButton(title: button, action: action).padding(.top, 10) }
        }
        .multilineTextAlignment(.center).padding(.vertical, 36).padding(.horizontal, 20).frame(maxWidth: 360).frame(maxWidth: .infinity)
    }
}

/// Loads something, and shows grey shapes, the problem with a retry, or the content.
/// With a name the answer is kept, so the page opens with it next time. It is asked for again, without
/// grey shapes, when the key changed, when it is no longer fresh, or always for what changes by itself.
struct Loader<Value, Content: View>: View {
    @Environment(AppSession.self) private var session
    let key: AnyHashable
    var name: String?
    var alwaysAsks = false
    /// Whether a kept answer still holds.
    var holds: (Value) -> Bool = { _ in true }
    @Binding var value: Value?
    let load: () async throws -> Value
    @ViewBuilder let content: (Value) -> Content
    @State private var problem: String?
    @State private var attempt = 0
    @State private var visit: Int?

    var body: some View {
        Group {
            if let value = value ?? old { content(value) }
            else if let problem { EmptyState(icon: "wifi.exclamationmark", title: "That did not load", text: problem, button: "Try again") { self.problem = nil; attempt += 1 } }
            else { Skeleton() }
        }
        .onAppear {
            if visit == nil { visit = session.visit }
            if value == nil { value = old }
        }
        .onDisappear { if let name, let value { session.update(name, value, visit: visit) } }
        .task(id: [key, AnyHashable(attempt)]) { await reload() }
    }
    private var old: Value? {
        guard let name, let kept = session.kept[name]?.value as? Value, holds(kept) else { return nil }
        return kept
    }
    private func reload() async {
        if let name, value != nil, !alwaysAsks, let kept = session.kept[name], kept.isFresh, kept.key == key { return }
        let visit = session.visit
        do {
            let new = try await load()
            value = new
            problem = nil
            if let name { session.keep(name, new, key: key, visit: visit) }
        }
        catch is CancellationError {}
        catch { if value == nil { problem = error.localizedDescription } }
    }
}

struct Skeleton: View {
    var rows = 4
    @State private var isBright = false
    var body: some View {
        VStack(spacing: 14) {
            ForEach(0..<rows, id: \.self) { _ in
                HStack(spacing: 14) {
                    Circle().frame(width: 62, height: 62)
                    VStack(alignment: .leading, spacing: 9) { Capsule().frame(height: 13).padding(.trailing, 40); Capsule().frame(height: 11).padding(.trailing, 110) }
                }
                .foregroundStyle(Theme.field).card()
            }
        }
        .opacity(isBright ? 1 : 0.55).padding(.horizontal, 1)
        .onAppear { withAnimation(.easeInOut(duration: 0.8).repeatForever()) { isBright = true } }
        .accessibilityElement().accessibilityLabel("Loading")
    }
}

struct SignInPrompt: View {
    @Environment(AppSession.self) private var session
    let message: String
    var body: some View { EmptyState(icon: "person.fill", title: "Sign in to continue", text: message, button: "Login or Signup") { session.phase = .welcome } }
}

struct Badge: View {
    let count: Int
    var body: some View {
        Text(count > 99 ? "99+" : "\(count)").font(Theme.font(10, .semibold)).foregroundStyle(.white).contentTransition(.numericText())
            .padding(.horizontal, 5).frame(minWidth: 18, minHeight: 18).background(Theme.danger, in: .capsule).overlay { Capsule().stroke(.white, lineWidth: 1.5) }
            .bounce(on: count)
    }
}

/// Lays chips out in rows.
struct FlowLayout: Layout {
    var spacing: CGFloat = 8
    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let rows = place(subviews, width: proposal.width ?? .infinity)
        return CGSize(width: proposal.width ?? rows.width, height: rows.height)
    }
    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        for (view, point) in zip(subviews, place(subviews, width: bounds.width).points) {
            view.place(at: CGPoint(x: bounds.minX + point.x, y: bounds.minY + point.y), proposal: ProposedViewSize(width: bounds.width, height: nil))
        }
    }
    private func place(_ subviews: Subviews, width: CGFloat) -> (points: [CGPoint], width: CGFloat, height: CGFloat) {
        var points: [CGPoint] = [], x: CGFloat = 0, y: CGFloat = 0, row: CGFloat = 0, widest: CGFloat = 0
        for view in subviews {
            let size = view.sizeThatFits(ProposedViewSize(width: width, height: nil))
            if x > 0, x + size.width > width { x = 0; y += row + spacing; row = 0 }
            points.append(CGPoint(x: x, y: y))
            x += size.width + spacing
            row = max(row, size.height)
            widest = max(widest, x - spacing)
        }
        return (points, widest, y + row)
    }
}
