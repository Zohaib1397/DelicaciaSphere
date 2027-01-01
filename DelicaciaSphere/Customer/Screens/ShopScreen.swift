//
//  ShopScreen.swift
//  DelicaciaSphere
//

import SwiftUI

struct ShopScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let slug: String
    @State private var answer: ShopAnswer?
    @State private var showsHours = false
    @State private var chosen: String?

    var body: some View {
        ScrollViewReader { scroll in
            ScrollView {
                Loader(key: session.reloadKey, name: "shop/\(slug)", value: $answer, load: load) { answer in
                    LazyVStack(alignment: .leading, spacing: 12, pinnedViews: .sectionHeaders) {
                        cover(answer.shop)
                        if !answer.offers.isEmpty { BannerPager(banners: answer.offers) }
                        info(answer)
                        Section {
                            ForEach(answer.sections) { section in
                                Heading(section.title).padding(.top, 8).id(section.key)
                                ForEach(section.products) { product in
                                    Button { nav.push(.dish(shop: slug, id: product.id)) } label: { MenuRow(product: product) }.buttonStyle(PressableStyle(scale: 0.98))
                                }
                            }
                            if !answer.drinks.isEmpty {
                                Heading("Drinks").padding(.top, 8).id("drinks")
                                ForEach(answer.drinks) { DrinkRow(slug: slug, drink: $0) }
                            }
                        } header: { chips(answer, scroll) }
                    }
                    .readableWidth(760)
                }
                .padding(.horizontal, 16).padding(.bottom, 20)
            }
            .scrollIndicators(.hidden)
        }
        .page(answer?.shop.name ?? "Shop", answer.map { $0.shop.isOpen ? "Open now · \(today($0.shop))" : "Closed now" })
        .safeAreaInset(edge: .bottom) { BucketBar() }
    }

    private func load() async throws -> ShopAnswer {
        let answer: ShopAnswer = try await session.api.get("shops/\(slug)")
        session.favoriteIds.formUnion(answer.favoriteIds)
        return answer
    }

    private func cover(_ shop: ShopDetail) -> some View {
        RemoteImage(url: shop.coverUrl, width: 1200, name: shop.name).frame(height: 170).grayscale(shop.isOpen ? 0 : 0.9)
            .overlay { LinearGradient(colors: [.clear, .black.opacity(0.7)], startPoint: .center, endPoint: .bottom) }
            .overlay(alignment: .bottomLeading) {
                HStack(spacing: 12) {
                    RemoteImage(url: shop.logoUrl, name: shop.name).frame(width: 60, height: 60).clipShape(.rect(cornerRadius: 14)).overlay { RoundedRectangle(cornerRadius: 14).stroke(.white, lineWidth: 2.5) }
                    VStack(alignment: .leading, spacing: 5) {
                        OpenTag(isOpen: shop.isOpen)
                        if let address = shop.address { Text(address).font(Theme.font(.caption)).foregroundStyle(.white).lineLimit(2) }
                    }
                }
                .padding(14)
            }
            .clipShape(.rect(cornerRadius: 18))
    }

    private func info(_ answer: ShopAnswer) -> some View {
        let shop = answer.shop
        return VStack(alignment: .leading, spacing: 12) {
            HStack(spacing: 0) {
                Button { nav.push(.reviews(slug: slug, name: shop.name)) } label: {
                    HStack(spacing: 6) { RatingLabel(rating: answer.rating.average, count: answer.rating.count); Text("Reviews").font(Theme.font(12.5, .medium)).lineLimit(1).fixedSize(); Image(systemName: "chevron.right").font(.system(size: 10, weight: .bold)) }.frame(minHeight: 40).contentShape(.rect)
                }
                Spacer()
                Button { withAnimation(.snappy) { showsHours.toggle() } } label: {
                    HStack(spacing: 4) { Fact(icon: "clock.fill", text: today(shop)); Image(systemName: "chevron.down").font(.system(size: 10, weight: .bold)).rotationEffect(.degrees(showsHours ? 180 : 0)) }.frame(minHeight: 40).contentShape(.rect)
                }
                .accessibilityHint("Shows all opening hours")
            }
            .buttonStyle(.plain).foregroundStyle(Theme.muted)
            if showsHours {
                ForEach(shop.openingHours, id: \.day) { h in
                    HStack { Text(h.day.capitalized); Spacer(); Text(hours(h)).monospacedDigit() }.font(Theme.font(.footnote)).foregroundStyle(h.isOpen ? Theme.ink : Theme.muted)
                }
            }
            FlowLayout {
                if let d = Show.distance(shop.distanceKm) { Tag(text: d, color: Theme.muted) }
                ForEach(shop.orderTypes, id: \.value) { Tag(text: $0.label, color: Theme.teal) }
            }
            if shop.isTooFar { Label("This shop does not deliver to your place.", systemImage: "exclamationmark.triangle.fill").font(Theme.font(.footnote)).foregroundStyle(Theme.amber) }
        }
        .card()
    }

    private func hours(_ h: ShopDetail.Hours) -> String { h.isOpen ? "\(h.opens ?? "") – \(h.closes ?? "")" : "Closed" }
    /// Opening hours are in the shop's timezone, not the phone's.
    private func today(_ shop: ShopDetail) -> String {
        let f = DateFormatter()
        f.locale = Locale(identifier: "en_US_POSIX")
        f.timeZone = TimeZone(identifier: session.config?.timezone ?? "Asia/Karachi")
        f.dateFormat = "EEEE"
        let day = f.string(from: .now).lowercased()
        return shop.openingHours.first { $0.day == day }.map(hours) ?? "Hours"
    }

    private func chips(_ answer: ShopAnswer, _ scroll: ScrollViewProxy) -> some View {
        let items = answer.sections.map { ($0.key, $0.title) } + (answer.drinks.isEmpty ? [] : [("drinks", "Drinks")])
        return ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ForEach(items, id: \.0) { key, title in
                    ChipButton(title: title, isSoft: (chosen ?? items.first?.0) != key) {
                        chosen = key
                        withAnimation { scroll.scrollTo(key, anchor: UnitPoint(x: 0, y: 0.1)) }
                    }
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 8)
        }
        .scrollIndicators(.hidden).background(Theme.canvas).padding(.horizontal, -16)
    }
}

private struct MenuRow: View {
    let product: MenuProduct
    var body: some View {
        HStack(spacing: 14) {
            VStack(alignment: .leading, spacing: 4) {
                Text(product.title).font(Theme.font(.headline)).foregroundStyle(Theme.ink)
                if let text = product.description { Text(text).font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(2) }
                HStack(spacing: 8) {
                    if !product.sizes.isEmpty { Text("From").font(Theme.font(.caption)).foregroundStyle(Theme.muted) }
                    MoneyText(amount: product.price).foregroundStyle(Theme.ink)
                    if let percent = product.offerPercent { OfferTag(percent: percent) }
                }
                .padding(.top, 2)
            }
            .multilineTextAlignment(.leading)
            Spacer(minLength: 0)
            DishPhoto(url: product.imageUrl, name: product.title, size: 84)
        }
        .card().contentShape(.rect)
    }
}

struct OfferTag: View {
    let percent: String
    var body: some View { Tag(text: "\((Double(percent) ?? 0).formatted())% off", color: Theme.danger) }
}

private struct DrinkRow: View {
    @Environment(AppSession.self) private var session
    let slug: String
    let drink: MenuDrink
    @State private var isBusy = false
    var body: some View {
        HStack(spacing: 14) {
            DrinkPicture(name: drink.name, volume: drink.volume, url: drink.imageUrl).padding(5).frame(width: 52, height: 58).background(Theme.tile, in: .rect(cornerRadius: 12))
            VStack(alignment: .leading, spacing: 1) {
                Text(drink.name).font(Theme.font(14.5, .semibold)).foregroundStyle(Theme.ink)
                Text([drink.volume, Show.money(drink.price)].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            }
            Spacer()
            ChipButton(title: "Add", icon: "plus") {
                isBusy = true
                Task { await session.add("bucket/shops/\(slug)/drinks/\(drink.id)", ["quantity": 1]) { session.notice = "\(drink.name) is in your bucket." }; isBusy = false }
            }
            .disabled(isBusy).opacity(isBusy ? 0.5 : 1)
        }
        .card(padding: 10)
    }
}

/// Appears once something is in the bucket, with the server's own total.
struct BucketBar: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    var body: some View {
        if let bucket = session.bucket, bucket.itemCount > 0 {
            Button { nav.show(.bucket, []) } label: {
                HStack(spacing: 12) {
                    Text("\(bucket.itemCount)").font(Theme.font(13, .semibold)).foregroundStyle(.tint).frame(minWidth: 28, minHeight: 28).background(.white, in: .circle)
                    Text("View your bucket").font(Theme.font(15.5, .medium))
                    Spacer()
                    MoneyText(amount: bucket.total, size: 16).contentTransition(.numericText())
                }
                .foregroundStyle(.white).padding(.horizontal, 16).frame(minHeight: 54).background(.tint, in: .rect(cornerRadius: 18))
                .shadow(color: .black.opacity(0.18), radius: 12, y: 4)
            }
            .buttonStyle(PressableStyle()).padding(.horizontal, 16).padding(.bottom, 6).readableWidth()
            .transition(.move(edge: .bottom).combined(with: .opacity))
        }
    }
}
