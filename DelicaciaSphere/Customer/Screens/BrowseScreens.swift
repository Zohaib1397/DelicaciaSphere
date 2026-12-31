//
//  BrowseScreens.swift
//  DelicaciaSphere
//
//  Shop lists, search and reviews.
//

import SwiftUI

/// Collects pages of a list as the customer scrolls.
@MainActor @Observable
final class Pages<Item: Codable & Identifiable> {
    var items: [Item]?
    private var next: Int? = 1
    private var isLoading = false

    func reset() { items = nil; next = 1 }
    /// Asks for the first page again, and keeps what the customer already scrolled to.
    func refresh(_ fetch: (Int) async throws -> PagedAnswer<Item>) async throws {
        guard let old = items else { try await loadMore(fetch); return }
        guard !isLoading else { return }
        isLoading = true
        defer { isLoading = false }
        let answer = try await fetch(1)
        let new = Set(answer.data.map(\.id))
        items = answer.data + (old.count > answer.data.count ? old.filter { !new.contains($0.id) } : [])
        if old.count <= answer.data.count { next = answer.meta.lastPage > 1 ? 2 : nil }
    }
    func loadMore(_ fetch: (Int) async throws -> PagedAnswer<Item>) async throws {
        guard let page = next, !isLoading else { return }
        isLoading = true
        defer { isLoading = false }
        let answer = try await fetch(page)
        let known = Set((items ?? []).map(\.id))
        items = (page == 1 ? [] : items ?? []) + answer.data.filter { page == 1 || !known.contains($0.id) }
        next = answer.meta.currentPage < answer.meta.lastPage ? page + 1 : nil
    }
    var hasMore: Bool { next != nil }
}

struct ShopListScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let category: MenuCategory?
    @State private var pages = Pages<ShopCard>()
    @State private var openOnly = false
    @State private var sort = "popular"
    @State private var problem: String?

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 14) {
                if category == nil { filters }
                if let shops = pages.items {
                    if shops.isEmpty { EmptyState(icon: "storefront", title: "No shops here yet", text: "Try another category, or turn off the filter.") }
                    LazyVGrid(columns: [GridItem(.adaptive(minimum: 300), spacing: 14)], spacing: 14) {
                        ForEach(shops) { shop in
                            Button { nav.push(.shop(shop.slug)) } label: { ShopCardView(shop: shop) }.buttonStyle(PressableStyle())
                                .onAppear { if shop.id == shops.last?.id, pages.hasMore { Task { await load() } } }
                        }
                    }
                } else if let problem {
                    EmptyState(icon: "wifi.exclamationmark", title: "That did not load", text: problem, button: "Try again") { Task { await load() } }
                } else { Skeleton() }
            }
            .padding(.horizontal, 16).padding(.vertical, 6)
        }
        .scrollIndicators(.hidden)
        .page(category?.name ?? "All shops", category == nil ? "Everything that delivers or serves near you" : "Shops that sell it")
        .task(id: name) { await open() }
    }

    private var name: String { "shops/\(category?.id ?? 0)/\(openOnly)/\(sort)/\(session.reloadKey)" }
    /// The list stays as it was while the customer looks at a shop.
    private func open() async {
        let name = name
        if let kept = session.kept[name], let old = kept.value as? Pages<ShopCard> {
            pages = old
            if kept.isFresh { return }
        } else { pages = Pages() }
        let new = pages, visit = session.visit
        problem = nil
        do { try await new.refresh(fetch) } catch is CancellationError {} catch { problem = error.localizedDescription }
        if new.items != nil, problem == nil, !Task.isCancelled { session.keep(name, new, visit: visit) }
    }

    private var filters: some View {
        ScrollView(.horizontal) {
            HStack(spacing: 8) {
                ChipButton(title: "Open now", icon: openOnly ? "checkmark" : nil, isSoft: !openOnly) { openOnly.toggle() }
                Rectangle().fill(Theme.line).frame(width: 1, height: 22)
                ForEach([("popular", "Popular"), ("nearest", "Nearest"), ("name", "A to Z")].filter { $0.0 != "nearest" || session.place?.latitude != nil }, id: \.0) { value, label in
                    ChipButton(title: label, isSoft: sort != value) { sort = value }.accessibilityAddTraits(sort == value ? .isSelected : [])
                }
            }
            .padding(.horizontal, 16)
        }
        .scrollIndicators(.hidden).padding(.horizontal, -16)
    }

    private func load() async {
        problem = nil
        do {
            try await pages.loadMore(fetch)
        } catch is CancellationError {} catch { problem = error.localizedDescription }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<ShopCard> {
        if let category { return try await session.api.get("categories/\(category.id)/shops", ["page": "\(page)"]) }
        return try await session.api.get("shops", ["page": "\(page)", "open": openOnly ? "1" : "0", "sort": sort])
    }
}

struct SearchScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var text = ""
    @State private var results: SearchResults?
    @State private var recent: [String] = []
    @State private var suggestions: [DishCard] = []
    @State private var problem: String?
    /// The words the results are for.
    @State private var searched: String?
    @State private var hasOpened = false
    @FocusState private var isTyping: Bool

    private var query: String { text.trimmingCharacters(in: .whitespaces) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack {
                    HStack {
                        Image(systemName: "magnifyingglass").foregroundStyle(Theme.muted)
                        TextField("Search dishes and shops", text: $text).focused($isTyping).submitLabel(.search).autocorrectionDisabled().onSubmit { Task { await finish() } }
                        if !text.isEmpty { Button("Clear", systemImage: "xmark.circle.fill") { text = "" }.labelStyle(.iconOnly).foregroundStyle(Theme.muted) }
                    }
                    .font(Theme.font(15)).padding(.horizontal, 16).frame(minHeight: 50).cardBackground(14)
                    if isTyping, !text.isEmpty { Button("Cancel") { isTyping = false; text = "" }.font(Theme.font(14, .medium)) }
                }
                if let problem { FormProblem(text: problem) }
                if query.count >= 2, let results { found(results) } else { start }
            }
            .padding(16)
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.immediately)
        .page("Search")
        .onAppear {
            guard !hasOpened else { return }
            recent = session.kept["recent"]?.value as? [String] ?? []
            suggestions = (session.kept["home"]?.value as? HomeAnswer).map { Array($0.dishes.prefix(6)) } ?? []
        }
        .task {
            if !hasOpened { hasOpened = true; isTyping = true }
            await loadRecent()
            if suggestions.isEmpty, let home: HomeAnswer = try? await session.api.get("home") { suggestions = Array(home.dishes.prefix(6)) }
        }
        .task(id: query) {
            guard query.count >= 2 else { results = nil; searched = nil; return }
            guard query != searched else { return }
            try? await Task.sleep(for: .milliseconds(350))
            guard !Task.isCancelled else { return }
            await search("search/live")
        }
    }

    @ViewBuilder private var start: some View {
        if !recent.isEmpty {
            HStack {
                Heading("Recent searches")
                ChipButton(title: "Clear", isSoft: true) { Task { do { try await session.api.call("DELETE", "search/recent"); recent = []; session.update("recent", recent, visit: session.visit) } catch { session.show(error) } } }
            }
            FlowLayout {
                ForEach(recent, id: \.self) { word in
                    Button { text = word; isTyping = false } label: { Fact(icon: "clock.arrow.circlepath", text: word).padding(.horizontal, 12).frame(minHeight: 38).background(.white, in: .capsule).overlay { Capsule().stroke(Theme.line) } }.buttonStyle(PressableStyle())
                }
            }
        }
        if !suggestions.isEmpty { Heading("Fresh dishes to try"); DishGrid(dishes: suggestions) }
    }

    @ViewBuilder private func found(_ results: SearchResults) -> some View {
        if results.shops.isEmpty && results.dishes.isEmpty { EmptyState(icon: "magnifyingglass", title: "Nothing found", text: "Nothing matches “\(query)”. Try another word.") }
        if !results.shops.isEmpty {
            Heading("Shops")
            ForEach(results.shops) { shop in Button { opened(.shop(shop.slug)) } label: { ShopCardView(shop: shop) }.buttonStyle(PressableStyle()) }
        }
        if !results.dishes.isEmpty { Heading("Dishes"); DishGrid(dishes: results.dishes) }
    }

    private func opened(_ route: Route) { nav.push(route) }
    private func finish() async { if query.count >= 2 { await search("search"); await loadRecent() } }
    private func search(_ path: String) async {
        let query = query
        do {
            let answer: SearchResults = try await session.api.get(path, ["q": query])
            session.favoriteIds.formUnion(answer.favoriteIds ?? [])
            results = answer
            searched = query
            problem = nil
        } catch is CancellationError {} catch { problem = error.localizedDescription }
    }
    private func loadRecent() async {
        let visit = session.visit
        guard session.isSignedIn, let answer: ListAnswer<String> = try? await session.api.get("search/recent") else { return }
        recent = answer.data
        session.keep("recent", answer.data, visit: visit)
    }
}

struct RatingBars: View {
    let rating: RatingSummary
    var body: some View {
        HStack(spacing: 24) {
            VStack(alignment: .leading, spacing: 4) {
                Text(rating.average ?? "–").font(Theme.title(46))
                Stars(rating: Double(rating.average ?? "") ?? 0)
                Text("\(rating.count) reviews").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            }
            VStack(spacing: 7) {
                ForEach((1...5).reversed(), id: \.self) { star in
                    HStack {
                        Text("\(star)").font(Theme.font(.footnote)).monospacedDigit()
                        ProgressView(value: Double(rating.stars?["\(star)"] ?? 0), total: Double(max(rating.count, 1)))
                    }
                }
            }
        }
    }
}

struct ReviewRow: View {
    let review: Review
    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text(review.customerName).font(Theme.font(.subheadline, .bold))
                Spacer()
                Text(Show.when(review.createdAt)).font(Theme.font(.caption)).foregroundStyle(Theme.muted)
            }
            Stars(rating: Double(review.rating))
            if let comment = review.comment { Text(comment).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
            if let reply = review.reply {
                Text("**The shop:** \(reply)").font(Theme.font(.footnote))
                    .padding(8).frame(maxWidth: .infinity, alignment: .leading).background(Theme.canvas, in: .rect(cornerRadius: 10))
            }
        }
        .card()
    }
}

struct ReviewsScreen: View {
    @Environment(AppSession.self) private var session
    let slug: String
    let name: String
    @State private var pages = Pages<Review>()
    @State private var rating: RatingSummary?
    var body: some View {
        ScrollView {
            LazyVStack(spacing: 14) {
                if let rating { RatingBars(rating: rating).card() } else { Skeleton() }
                if let reviews = pages.items {
                    if reviews.isEmpty { EmptyState(icon: "star", title: "No reviews yet", text: "Be the first to review \(name) after an order.") }
                    ForEach(reviews) { review in
                        ReviewRow(review: review).onAppear { if review.id == reviews.last?.id, pages.hasMore { Task { await load() } } }
                    }
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .page("Reviews", name)
        .onAppear {
            if let old = session.kept["reviews/\(slug)"]?.value as? Pages<Review> { pages = old }
            if let old = session.kept["rating/\(slug)"]?.value as? RatingSummary { rating = old }
        }
        .task {
            if session.kept["reviews/\(slug)"]?.isFresh == true { return }
            let visit = session.visit
            do {
                try await pages.refresh(fetch)
                session.keep("reviews/\(slug)", pages, visit: visit)
                if let rating { session.keep("rating/\(slug)", rating, visit: visit) }
            } catch { session.show(error) }
        }
    }
    private func load() async { do { try await pages.loadMore(fetch) } catch { session.show(error) } }
    private func fetch(_ page: Int) async throws -> PagedAnswer<Review> {
        let answer: ReviewsAnswer = try await session.api.get("shops/\(slug)/reviews", ["page": "\(page)"])
        rating = answer.rating
        return PagedAnswer(data: answer.data, meta: answer.meta)
    }
}
