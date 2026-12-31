//
//  DishScreen.swift
//  DelicaciaSphere
//

import SwiftUI

struct DishScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let slug: String
    let dishId: Int
    @State private var shop: ShopAnswer?
    @State private var choice = DishChoice()
    /// Once the photo has scrolled away, the buttons get a bar with the name behind them.
    @State private var showsBar = false

    var body: some View {
        ScrollView {
            Loader(key: session.reloadKey, name: "shop/\(slug)", value: $shop, load: load) { shop in
                if let dish = find(shop) { DishDetails(dish: dish, shop: shop) }
                else { EmptyState(icon: "fork.knife", title: "Not on the menu now", text: "Have a look at what else the shop has.", button: "Go back") { dismiss() }.padding(.top, 80) }
            }
            .padding(.top, shop == nil ? 80 : 0).padding(.horizontal, shop == nil ? 16 : 0)
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .onScrollGeometryChange(for: Bool.self) { $0.contentOffset.y + $0.contentInsets.top > 250 } action: { _, isPast in
            withAnimation(.easeOut(duration: 0.2)) { showsBar = isPast }
        }
        .overlay(alignment: .top) {
            HStack(spacing: 12) {
                CircleButton(label: "Back", icon: "chevron.left") { dismiss() }
                Text(shop.flatMap(find)?.title ?? "").font(Theme.title(18)).foregroundStyle(Theme.ink).lineLimit(1).opacity(showsBar ? 1 : 0).accessibilityHidden(true)
                Spacer(minLength: 0)
                HeartButton(dishId: dishId, size: 42)
            }
            .padding(.horizontal, 16).padding(.vertical, 8)
            .background { Color.white.shadow(color: .black.opacity(0.07), radius: 8, y: 3).ignoresSafeArea().opacity(showsBar ? 1 : 0) }
        }
        .environment(choice)
        .background(Color.white.ignoresSafeArea())
        .toolbar(.hidden, for: .navigationBar)
        .modifier(Footer(isReady: shop.flatMap(find) != nil) {
            if let shop, let dish = find(shop) { DishFooter(dish: dish, shop: shop.shop, choice: choice) { dismiss() } }
        })
    }

    private struct Footer<Bar: View>: ViewModifier {
        let isReady: Bool
        @ViewBuilder let bar: () -> Bar
        func body(content: Content) -> some View { if isReady { content.bottomBar(bar) } else { content } }
    }

    private func find(_ shop: ShopAnswer) -> MenuProduct? { shop.sections.lazy.flatMap(\.products).first { $0.id == dishId } }
    private func load() async throws -> ShopAnswer {
        let answer: ShopAnswer = try await session.api.get("shops/\(slug)")
        session.favoriteIds.formUnion(answer.favoriteIds)
        if choice.sizeId == nil { choice.sizeId = find(answer)?.sizes.first?.id }
        return answer
    }
}

/// What the customer picked, sent as it is; the server works out the price.
@MainActor @Observable
final class DishChoice {
    var sizeId: Int?
    var toppings: Set<Int> = []
    var leftOut: Set<Int> = []
    var drinks: [Int: Int] = [:]
    var note = ""
    var quantity = 1
    var hasExtras: Bool { !toppings.isEmpty || !drinks.isEmpty }

    var body: [String: Any] {
        var b: [String: Any] = ["quantity": quantity]
        if let sizeId { b["size_id"] = sizeId }
        if !toppings.isEmpty { b["topping_ids"] = toppings.sorted() }
        if !leftOut.isEmpty { b["left_out_ingredient_ids"] = leftOut.sorted() }
        if !drinks.isEmpty { b["drinks"] = drinks.sorted { $0.key < $1.key }.map { ["id": $0.key, "quantity": $0.value] } }
        let text = note.trimmingCharacters(in: .whitespacesAndNewlines)
        if !text.isEmpty { b["note"] = String(text.prefix(255)) }
        return b
    }
}

private struct DishDetails: View {
    @Environment(DishChoice.self) private var choice
    @Environment(Navigator.self) private var nav
    let dish: MenuProduct
    let shop: ShopAnswer

    var body: some View {
        @Bindable var choice = choice
        VStack(alignment: .leading, spacing: 0) {
            header
            VStack(alignment: .leading, spacing: 22) {
                VStack(alignment: .leading, spacing: 8) {
                    HStack(alignment: .firstTextBaseline) {
                        Text(dish.title).font(Theme.title(25)).foregroundStyle(Theme.ink).accessibilityAddTraits(.isHeader)
                        Spacer()
                        if let percent = dish.offerPercent { OfferTag(percent: percent) }
                    }
                    if let text = dish.description { Text(text).font(Theme.font(.body)).foregroundStyle(Theme.muted) }
                    FlowLayout(spacing: 14) {
                        Fact(icon: "storefront.fill", text: shop.shop.name)
                        if let mins = dish.preparationTimeMins { Fact(icon: "clock.fill", text: "\(mins) min") }
                        if let d = Show.distance(shop.shop.distanceKm) { Fact(icon: "location.fill", text: d) }
                        if dish.isFreeDelivery { Fact(icon: "scooter", text: "Free delivery", color: Theme.success) }
                        RatingLabel(rating: shop.rating.average, count: shop.rating.count)
                    }
                    .padding(.top, 2)
                }
                if !dish.sizes.isEmpty { sizes }
                if !dish.ingredients.isEmpty {
                    section("Ingredients", "Tap what you want left out") {
                        tiles(dish.ingredients) { item in toggle(&choice.leftOut, item.id) } content: { item in
                            let isOut = choice.leftOut.contains(item.id)
                            OptionTile(title: item.name, isCrossed: isOut).accessibilityElement(children: .ignore).accessibilityLabel("\(item.name), \(isOut ? "left out" : "included")")
                        }
                    }
                }
                if !dish.toppings.isEmpty {
                    section("Add toppings", "Extras, added to the price") {
                        tiles(dish.toppings) { item in toggle(&choice.toppings, item.id) } content: { item in
                            OptionTile(title: item.name, subtitle: "+ \(Show.money(item.price))", isSelected: choice.toppings.contains(item.id))
                                .accessibilityElement(children: .combine).accessibilityAddTraits(choice.toppings.contains(item.id) ? .isSelected : [])
                        }
                    }
                }
                if !dish.drinks.isEmpty { section("Add a drink", nil) { DrinkWheel(drinks: dish.drinks) } }
                FormField(title: "Note for the kitchen", prompt: "Extra spicy, well done…", lines: 3, text: $choice.note)
            }
            .padding(.horizontal, 16).padding(.top, 18).padding(.bottom, 24).readableWidth()
        }
    }

    private var header: some View {
        // Overlays, so the large circle does not make the page wider than the screen.
        Theme.tile.frame(height: 330)
            .overlay { Circle().fill(.white).frame(width: 900, height: 900).offset(x: -160, y: 560) }
            .overlay { DishPhoto(url: dish.imageUrl, name: dish.title, size: 236).padding(.top, 46) }
            .clipped().ignoresSafeArea(edges: [.top, .horizontal]).accessibilityHidden(true)
    }

    @ViewBuilder private var sizes: some View {
        @Bindable var choice = choice
        section("Choose a size", nil) {
            VStack(spacing: 8) {
                ForEach(dish.sizes) { size in
                    let isOn = choice.sizeId == size.id
                    Button { withAnimation(.snappy) { choice.sizeId = size.id } } label: {
                        HStack(spacing: 12) {
                            Image(systemName: isOn ? "checkmark.circle.fill" : "circle").font(.system(size: 20)).foregroundStyle(isOn ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.line))
                            Text(size.name).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink)
                            Spacer()
                            MoneyText(amount: size.price).foregroundStyle(Theme.ink)
                        }
                        .padding(.horizontal, 14).frame(minHeight: 50)
                        .background(isOn ? AnyShapeStyle(.tint.opacity(0.07)) : AnyShapeStyle(.white), in: .rect(cornerRadius: 14))
                        .overlay { RoundedRectangle(cornerRadius: 14).stroke(isOn ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.line), lineWidth: isOn ? 1.5 : 1) }.contentShape(.rect)
                    }
                    .buttonStyle(PressableStyle()).accessibilityAddTraits(isOn ? .isSelected : [])
                }
            }
            .sensoryFeedback(.selection, trigger: choice.sizeId)
        }
    }

    private func section<Content: View>(_ title: String, _ note: String?, @ViewBuilder content: () -> Content) -> some View {
        VStack(alignment: .leading, spacing: 10) { Heading(title, note: note); content() }
    }

    private func toggle(_ set: inout Set<Int>, _ id: Int) { if set.remove(id) == nil { set.insert(id) } }

    private func tiles<Item: Identifiable, Tile: View>(_ items: [Item], tap: @escaping (Item) -> Void, @ViewBuilder content: @escaping (Item) -> Tile) -> some View {
        ScrollView(.horizontal) {
            HStack(alignment: .top, spacing: 8) {
                ForEach(items) { item in Button { withAnimation(.snappy) { tap(item) } } label: { content(item) }.buttonStyle(PressableStyle(scale: 0.93)) }
            }
            .padding(.horizontal, 16).padding(.top, 8)
        }
        .scrollIndicators(.hidden).padding(.horizontal, -16).padding(.top, -8)
        .sensoryFeedback(.selection, trigger: choice.toppings.count + choice.leftOut.count)
    }
}

/// The design's wheel: the drink in the middle is the large one, and Add puts it on the list below.
private struct DrinkWheel: View {
    @Environment(DishChoice.self) private var choice
    let drinks: [MenuDrink]
    @State private var current: Int?

    var body: some View {
        let selected = drinks.first { $0.id == current } ?? drinks[0]
        VStack(spacing: 12) {
            ScrollView(.horizontal) {
                HStack(spacing: 6) {
                    ForEach(drinks) { drink in
                        DrinkPicture(name: drink.name, volume: drink.volume, url: drink.imageUrl).padding(.vertical, 10).frame(width: 84, height: 150)
                            .scrollTransition(axis: .horizontal) { view, phase in view.scaleEffect(1 - min(abs(phase.value), 1) * 0.4, anchor: .bottom).opacity(1 - min(abs(phase.value), 1) * 0.5) }
                            .contentShape(.rect).onTapGesture { withAnimation(.snappy) { current = drink.id } }
                            .accessibilityElement().accessibilityLabel([drink.name, drink.volume].compactMap { $0 }.joined(separator: " ")).accessibilityAddTraits(.isButton)
                    }
                }
                .scrollTargetLayout()
            }
            .scrollPosition(id: $current, anchor: .center).scrollTargetBehavior(.viewAligned)
            .modifier(CenteredItems(width: 84)).scrollIndicators(.hidden).frame(height: 158)
            .background {
                RoundedRectangle(cornerRadius: 18).fill(Theme.tile)
                    .overlay { RoundedRectangle(cornerRadius: 20).fill(.white).frame(width: 96, height: 146).shadow(color: .black.opacity(0.08), radius: 8, y: 3) }
            }
            .clipShape(.rect(cornerRadius: 18)).sensoryFeedback(.selection, trigger: current)
            .onAppear { if current == nil { current = drinks[drinks.count / 2].id } }

            HStack {
                VStack(alignment: .leading, spacing: 1) {
                    Text(selected.name).font(Theme.font(15, .semibold)).foregroundStyle(Theme.ink)
                    Text([selected.volume, Show.money(selected.price)].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                }
                .contentTransition(.opacity).animation(.snappy, value: selected.id)
                Spacer()
                ChipButton(title: "Add", icon: "plus") { withAnimation(.snappy) { choice.drinks[selected.id, default: 0] += 1 } }.disabled(choice.drinks[selected.id, default: 0] >= 50)
            }
            ForEach(drinks.filter { choice.drinks[$0.id] != nil }) { drink in
                HStack(spacing: 12) {
                    DrinkPicture(name: drink.name, volume: drink.volume, url: drink.imageUrl).frame(width: 34, height: 44)
                    VStack(alignment: .leading, spacing: 0) {
                        Text(drink.name).font(Theme.font(14, .medium)).foregroundStyle(Theme.ink)
                        if let volume = drink.volume { Text(volume).font(Theme.font(.caption)).foregroundStyle(Theme.muted) }
                    }
                    Spacer()
                    QuantityStepper(quantity: choice.drinks[drink.id] ?? 0, minimum: 0) { n in withAnimation(.snappy) { choice.drinks[drink.id] = n > 0 ? n : nil } }
                }
                .card(14, padding: 10).transition(.scale(scale: 0.95).combined(with: .opacity))
            }
        }
    }
}

private struct CenteredItems: ViewModifier {
    let width: CGFloat
    @State private var available: CGFloat = 0
    func body(content: Content) -> some View {
        content.contentMargins(.horizontal, max((available - width) / 2, 0), for: .scrollContent)
            .onGeometryChange(for: CGFloat.self) { $0.size.width } action: { available = $0 }
    }
}

private struct DishFooter: View {
    @Environment(AppSession.self) private var session
    let dish: MenuProduct
    let shop: ShopDetail
    let choice: DishChoice
    let done: () -> Void
    @State private var isBusy = false

    var body: some View {
        // Extras and offers are priced by the server, in the bucket.
        HStack(alignment: .center) {
            VStack(alignment: .leading, spacing: 0) {
                Text(dish.sizes.first { $0.id == choice.sizeId }?.name ?? "Price").font(Theme.font(.caption)).foregroundStyle(Theme.muted)
                MoneyText(amount: dish.sizes.first { $0.id == choice.sizeId }?.price ?? dish.price, size: 20).foregroundStyle(Theme.ink)
            }
            if choice.hasExtras { Text("+ extras").font(Theme.font(.caption, .medium)).foregroundStyle(Theme.success) }
            Spacer()
            QuantityStepper(quantity: choice.quantity) { n in withAnimation(.snappy) { choice.quantity = n } }
        }
        PrimaryButton(title: shop.isOpen ? "Add to bucket" : "Closed now", icon: shop.isOpen ? "bag.badge.plus" : nil, isBusy: isBusy) {
            isBusy = true
            Task {
                await session.add("bucket/products/\(dish.id)", choice.body) { session.notice = "\(dish.title) is in your bucket."; done() }
                isBusy = false
            }
        }
        .disabled(!shop.isOpen)
    }
}
