//
//  HomeTab.swift
//  DelicaciaSphere
//

import SwiftUI

struct HomeTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @Environment(\.openURL) private var openURL
    @State private var home: HomeAnswer?
    @State private var showsPlaces = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                topBar
                searchBar
                if session.needsEmailVerification { VerifyEmailBanner() }
                Loader(key: session.reloadKey, name: "home", value: $home, load: load) { home in
                    VStack(alignment: .leading, spacing: 22) {
                        if !home.offers.isEmpty { offers(home.offers) }
                        categories(home.categories)
                        if !home.shops.isEmpty { shops(home.shops) }
                        if !home.dishes.isEmpty {
                            VStack(spacing: 12) { Heading("Recommended for you"); DishGrid(dishes: home.dishes) }
                        }
                    }
                }
            }
            .padding(16)
        }
        .scrollIndicators(.hidden)
        .refreshable { home = (try? await load()) ?? home; await session.refreshUnread() }
        .sheet(isPresented: $showsPlaces) { PlacePicker() }
    }

    private func load() async throws -> HomeAnswer {
        let answer: HomeAnswer = try await session.api.get("home")
        session.favoriteIds.formUnion(answer.favoriteIds)
        return answer
    }

    private var topBar: some View {
        HStack(spacing: 10) {
            Button { showsPlaces = true } label: {
                HStack(spacing: 10) {
                    Image(systemName: "mappin.and.ellipse").font(.system(size: 17, weight: .semibold)).foregroundStyle(.tint).frame(width: 42, height: 42).background(.tint.opacity(0.10), in: .circle)
                    VStack(alignment: .leading, spacing: 0) {
                        Text("Deliver to").font(Theme.font(.caption)).foregroundStyle(Theme.muted)
                        HStack(spacing: 4) {
                            Text(session.place?.details ?? "Choose location").font(Theme.font(15, .semibold)).lineLimit(1)
                            Image(systemName: "chevron.down").font(.system(size: 11, weight: .bold))
                        }
                        .foregroundStyle(Theme.ink)
                    }
                }
                .contentShape(.rect)
            }
            .buttonStyle(PressableStyle())
            Spacer(minLength: 0)
            CircleButton(label: "My orders", icon: "list.clipboard") { nav.push(.orders) }
            CircleButton(label: session.unread.notifications > 0 ? "Notifications, \(session.unread.notifications) new" : "Notifications", icon: "bell") { nav.push(.notifications) }
                .symbolEffect(.wiggle, value: session.unread.notifications)
                .overlay(alignment: .topTrailing) { if session.unread.notifications > 0 { Badge(count: session.unread.notifications).offset(x: 4, y: -4) } }
        }
    }

    private var searchBar: some View {
        Button { nav.push(.search) } label: {
            HStack(spacing: 10) { Image(systemName: "magnifyingglass").foregroundStyle(.tint); Text("Search dishes and shops"); Spacer() }
                .font(Theme.font(15)).foregroundStyle(Theme.muted).padding(.horizontal, 16).frame(minHeight: 50).cardBackground(14)
        }
        .buttonStyle(PressableStyle())
    }

    private func categories(_ list: [MenuCategory]) -> some View {
        VStack(spacing: 12) {
            Heading("Browse by category")
            ScrollView(.horizontal) {
                LazyHStack(alignment: .top, spacing: 14) {
                    ForEach(list) { category in
                        Button { nav.push(.category(category)) } label: {
                            VStack(spacing: 7) {
                                RemoteImage(url: category.imageUrl, name: category.name).frame(width: 68, height: 68).clipShape(.circle)
                                    .overlay { Circle().stroke(.white, lineWidth: 3) }.shadow(color: .black.opacity(0.10), radius: 5, y: 2)
                                Text(category.name).font(Theme.font(11.5, .medium)).foregroundStyle(Theme.ink).lineLimit(2).multilineTextAlignment(.center)
                            }
                            .frame(width: 76).contentShape(.rect)
                        }
                        .buttonStyle(PressableStyle())
                    }
                }
                .padding(.horizontal, 16).padding(.vertical, 4)
            }
            .frame(height: 118).scrollIndicators(.hidden).padding(.horizontal, -16)
        }
    }

    private func shops(_ list: [ShopCard]) -> some View {
        VStack(spacing: 12) {
            HStack { Heading("Popular shops"); ChipButton(title: "See all", isSoft: true) { nav.push(.shops) } }
            ScrollView(.horizontal) {
                LazyHStack(spacing: 12) {
                    ForEach(list) { shop in
                        Button { nav.push(.shop(shop.slug)) } label: { ShopCardView(shop: shop).frame(width: 272) }.buttonStyle(PressableStyle())
                    }
                }
                .scrollTargetLayout().padding(.vertical, 6)
            }
            .contentMargins(.horizontal, 16, for: .scrollContent).scrollTargetBehavior(.viewAligned)
            .scrollIndicators(.hidden).padding(.horizontal, -16)
        }
    }

    private func offers(_ list: [Banner]) -> some View {
        ScrollView(.horizontal) {
            HStack(spacing: 12) {
                ForEach(list) { offer in BannerView(banner: offer) { open(offer) }.containerRelativeFrame(.horizontal) { width, _ in min(list.count > 1 ? width - 24 : width, 520) } }
            }
            .scrollTargetLayout().padding(.vertical, 4)
        }
        .contentMargins(.horizontal, 16, for: .scrollContent).scrollTargetBehavior(.viewAligned)
        .scrollIndicators(.hidden).padding(.horizontal, -16)
    }

    private func open(_ banner: Banner) {
        guard let href = banner.href else { return }
        if banner.isExternal == true {
            if let url = URL(string: href), url.scheme == "https" { openURL(url) }
            return
        }
        guard let parts = URLComponents(string: href) else { return }
        let path = parts.path.split(separator: "/").map(String.init)
        guard path.count == 2 else { return }
        if path[0] == "shops" {
            if let dish = parts.queryItems?.first(where: { $0.name == "dish" })?.value.flatMap(Int.init) { nav.push(.dish(shop: path[1], id: dish)) }
            else { nav.push(.shop(path[1])) }
        } else if path[0] == "categories", let id = Int(path[1]) {
            nav.push(.category(home?.categories.first { $0.id == id } ?? MenuCategory(id: id, name: banner.title, imageUrl: nil)))
        }
    }
}

struct DishGrid: View {
    @Environment(Navigator.self) private var nav
    let dishes: [DishCard]
    var body: some View {
        LazyVGrid(columns: [GridItem(.adaptive(minimum: 150), spacing: 12, alignment: .top)], spacing: 14) {
            ForEach(Array(dishes.enumerated()), id: \.element.id) { index, dish in
                Button { nav.push(.dish(shop: dish.shop.slug, id: dish.id)) } label: { DishCardView(dish: dish) }
                    .buttonStyle(PressableStyle())
                    // Beside the photo, above the box: the round photo leaves this corner free.
                    .overlay(alignment: .topTrailing) { HeartButton(dishId: dish.id, size: 32).padding(.top, 4) }
                    .appearIn(index)
            }
        }
    }
}

/// An ingredient or topping: its drawing on a tile, ticked when chosen or crossed when left out.
struct OptionTile: View {
    let title: String
    var subtitle: String?
    var isSelected = false
    var isCrossed = false
    var body: some View {
        VStack(spacing: 4) {
            Image(Art.food(title)).resizable().scaledToFit().padding(9).frame(width: 66, height: 66).opacity(isCrossed ? 0.3 : 1)
                .background(isSelected ? AnyShapeStyle(.tint.opacity(0.14)) : AnyShapeStyle(Theme.tile), in: .rect(cornerRadius: 16))
                .overlay { RoundedRectangle(cornerRadius: 16).stroke(isSelected ? AnyShapeStyle(.tint) : isCrossed ? AnyShapeStyle(Theme.danger.opacity(0.6)) : AnyShapeStyle(.clear), lineWidth: 1.8) }
                .overlay(alignment: .topTrailing) {
                    if isSelected || isCrossed {
                        Image(systemName: isCrossed ? "xmark" : "checkmark").font(.system(size: 9, weight: .heavy)).foregroundStyle(.white).frame(width: 20, height: 20)
                            .background(isCrossed ? AnyShapeStyle(Theme.danger) : AnyShapeStyle(.tint), in: .circle).overlay { Circle().stroke(.white, lineWidth: 2) }.offset(x: 6, y: -6)
                            .transition(.scale.combined(with: .opacity))
                    }
                }
            Text(title).font(Theme.font(11, .medium)).foregroundStyle(isCrossed ? Theme.muted : Theme.ink).strikethrough(isCrossed).lineLimit(2).multilineTextAlignment(.center).fixedSize(horizontal: false, vertical: true)
            if let subtitle { Text(subtitle).font(Theme.font(10.5, .medium)).foregroundStyle(Theme.success) }
        }
        .frame(width: 78).contentShape(.rect)
    }
}

struct BannerView: View {
    let banner: Banner
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            VStack(alignment: .leading, spacing: 6) {
                Text(banner.title).font(.custom("ButterChicken", size: 24, relativeTo: .title)).foregroundStyle(Theme.ink).lineLimit(2).minimumScaleFactor(0.8)
                if let subtitle = banner.subtitle { Text(subtitle).font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(2) }
                if banner.href != nil { Text("Order now").font(Theme.font(12.5, .medium)).foregroundStyle(.white).padding(.horizontal, 14).padding(.vertical, 7).background(.tint, in: .capsule) }
            }
            .multilineTextAlignment(.leading).padding(16).padding(.trailing, 128).frame(maxWidth: .infinity, minHeight: 146, alignment: .leading)
            .background { Color.white.overlay { Image("doodle").resizable().scaledToFill() }.clipped() }
            .overlay(alignment: .trailing) {
                if banner.bannerImageUrl != nil { RemoteImage(url: banner.bannerImageUrl, width: 800, name: banner.title).frame(width: 128) }
                else {
                    HStack(alignment: .bottom, spacing: -14) {
                        Image("meal_burger").resizable().scaledToFit().frame(width: 74).zIndex(1)
                        Image("meal_fries").resizable().scaledToFit().frame(width: 66).padding(.bottom, 6)
                    }
                    .frame(width: 128).padding(.trailing, 6)
                }
            }
            .clipShape(.rect(cornerRadius: 16)).cardBackground()
        }
        .buttonStyle(PressableStyle())
    }
}

struct VerifyEmailBanner: View {
    @Environment(AppSession.self) private var session
    @State private var isBusy = false
    var body: some View {
        HStack(spacing: 12) {
            Image(systemName: "envelope.badge").foregroundStyle(Theme.amber).font(.system(size: 18))
            Text("Open the link we emailed you to verify your address.").font(Theme.font(.footnote)).foregroundStyle(Theme.ink).frame(maxWidth: .infinity, alignment: .leading)
            ChipButton(title: "Send again", isSoft: true) {
                isBusy = true
                Task {
                    do { let a: MessageAnswer = try await session.api.post("auth/email/verification-link"); session.notice = a.message } catch { session.show(error) }
                    isBusy = false
                }
            }
            .disabled(isBusy)
        }
        .padding(12).background(Theme.amber.opacity(0.09), in: .rect(cornerRadius: 14))
    }
}
