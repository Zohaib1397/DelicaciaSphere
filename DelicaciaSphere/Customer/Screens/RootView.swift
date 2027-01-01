//
//  RootView.swift
//  DelicaciaSphere
//

import SwiftUI

struct RootView: View {
    @State private var session = AppSession()
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        ZStack {
            switch session.phase {
            case .splash: SplashScreen().overlay(alignment: .bottom) { startProblem }
            case .welcome: AuthFlow().transition(.opacity)
            case .waiting: WaitingScreen().transition(.opacity)
            case .main: MainTabs().transition(.opacity)
            }
        }
        .animation(.easeInOut, value: session.phase)
        .overlay(alignment: .top) { NoticeBar() }
        .environment(session)
        .tint(session.accent)
        .preferredColorScheme(.light) // The design has no dark version.
        .task { await session.start() }
        .task(id: session.phase == .splash) {
            #if DEBUG
            if Demo.isOn { return }
            #endif
            if session.phase != .splash { await Alerts.shared.askPermission() }
        }
        .onChange(of: scenePhase) { _, phase in
            if phase == .background, session.isSignedIn { Alerts.schedule() }
            guard phase == .active, session.phase == .main else { return }
            Task { await session.refreshBucket(); await session.refreshUnread(); await Alerts.shared.check(session.api) }
        }
    }

    @ViewBuilder private var startProblem: some View {
        if let problem = session.startProblem {
            VStack(spacing: 12) {
                Text(problem).multilineTextAlignment(.center)
                Button("Try again") { Task { await session.start() } }.buttonStyle(.borderedProminent)
            }
            .padding(20).font(Theme.font(.subheadline)).card().padding()
        }
    }
}

private struct NoticeBar: View {
    @Environment(AppSession.self) private var session
    var body: some View {
        if let notice = session.notice {
            Text(notice)
                .font(Theme.font(.subheadline, .semibold))
                .foregroundStyle(.white)
                .padding(.horizontal, 16).padding(.vertical, 12)
                .background(Theme.ink.opacity(0.93), in: .rect(cornerRadius: 16)).shadow(color: .black.opacity(0.2), radius: 12, y: 4)
                .padding(.horizontal, 20).padding(.top, 6)
                .transition(.move(edge: .top).combined(with: .opacity))
                .onTapGesture { withAnimation { session.notice = nil } }
                .task(id: notice) {
                    AccessibilityNotification.Announcement(notice).post()
                    try? await Task.sleep(for: .seconds(4))
                    if !Task.isCancelled { withAnimation { session.notice = nil } }
                }
        }
    }
}

enum AppTab: Int, CaseIterable {
    case home, chat, bucket, profile, orders, menu, jobs
    var title: String { ["Home", "Chat", "Bucket", "Profile", "Orders", "Menu", "Jobs"][rawValue] }
    @ViewBuilder func image(_ isOn: Bool) -> some View {
        switch self {
        case .orders: Image(systemName: isOn ? "list.clipboard.fill" : "list.clipboard")
        case .menu: Image(systemName: "fork.knife")
        case .jobs: Image(systemName: "scooter")
        default: Image(["home", "chat", "basket", "profile"][rawValue] + (isOn ? ".fill" : ""))
        }
    }
}

enum Route: Hashable {
    case shop(String)
    case dish(shop: String, id: Int)
    case category(MenuCategory)
    case shops
    case reviews(slug: String, name: String)
    case search
    case checkout
    case orders
    case order(String)
    case track(String)
    case chat(id: Int, title: String)
    case addresses
    case favorites
    case notifications
    case personalInfo
    case help
    // The Partner app
    case shopReviews
    case dishEdit(Int?)
    case shopProfile
    case shopDelivery
    case ownDrivers
    case offers
    case offerEdit(Int?)
    case extras
    case payments
    case shopAccount
    case statements
    case statement(Int)
    case job(String)
    case wallet
}

@MainActor @Observable
final class Navigator {
    var tab = AppTab.home
    var tabs: [AppTab] = [.home, .chat, .bucket, .profile]
    var paths: [AppTab: [Route]] = [:]
    var path: [Route] {
        get { paths[tab] ?? [] }
        set { paths[tab] = newValue }
    }
    func push(_ route: Route) { path.append(route) }
    func show(_ tab: AppTab, _ path: [Route]? = nil) {
        self.tab = tab
        if let path { paths[tab] = path }
    }
}

struct MainTabs: View {
    @Environment(AppSession.self) private var session
    @State private var nav = Navigator()
    @State private var visited: Set<AppTab> = [.home]

    var body: some View {
        ZStack {
            ForEach(nav.tabs, id: \.self) { tab in
                if visited.contains(tab) {
                    NavigationStack(path: Binding(get: { nav.paths[tab] ?? [] }, set: { nav.paths[tab] = $0 })) {
                        root(tab)
                            .toolbar(.hidden, for: .navigationBar)
                            .background(Theme.canvas.ignoresSafeArea())
                            .safeAreaInset(edge: .bottom, spacing: 0) { TabPills(nav: nav) }
                            .navigationDestination(for: Route.self) { destination($0) }
                    }
                    .opacity(nav.tab == tab ? 1 : 0)
                    .allowsHitTesting(nav.tab == tab)
                    .accessibilityHidden(nav.tab != tab)
                }
            }
        }
        .environment(nav)
        .onAppear { if session.isPartner { nav.tabs = session.isShop ? [.home, .orders, .menu, .chat, .profile] : [.home, .jobs, .chat, .profile] } }
        .onChange(of: nav.tab, initial: true) { _, tab in visited.insert(tab) }
        .modifier(BucketConflict())
        .onAppear { Alerts.shared.onOpen = { route in
            // An open sheet would hide the page.
            UIApplication.shared.connectedScenes.compactMap { ($0 as? UIWindowScene)?.keyWindow?.rootViewController }.forEach { $0.dismiss(animated: true) }
            if case .chat = route { nav.show(.chat, [route]) } else { nav.show(.profile, [route]) }
        } }
        .onDisappear { Alerts.shared.onOpen = nil }
        #if DEBUG
        .onAppear {
            guard Demo.isOn else { return }
            let (tab, path) = Demo.route(Demo.screen)
            nav.show(tab, path)
        }
        #endif
        .task(id: session.user?.id) {
            guard let id = session.user?.id else { return }
            await session.live.listen("private-user.\(id)") { _ in Task { await session.refreshUnread(); await Alerts.shared.check(session.api) } }
        }
    }

    @ViewBuilder private func root(_ tab: AppTab) -> some View {
        switch tab {
        case .home: if !session.isPartner { HomeTab() } else if session.isShop { ShopHomeTab() } else { DriverHomeTab() }
        case .orders: OrdersTab()
        case .menu: MenuTab()
        case .jobs: JobsTab()
        case .chat: ChatTab(isShown: nav.tab == .chat)
        case .bucket: BucketTab()
        case .profile: ProfileTab()
        }
    }

    @ViewBuilder private func destination(_ route: Route) -> some View {
        switch route {
        case .shop(let slug): ShopScreen(slug: slug)
        case .dish(let slug, let id): DishScreen(slug: slug, dishId: id)
        case .category(let category): ShopListScreen(category: category)
        case .shops: ShopListScreen(category: nil)
        case .reviews(let slug, let name): ReviewsScreen(slug: slug, name: name)
        case .search: SearchScreen()
        case .checkout: CheckoutScreen()
        case .orders: OrdersScreen()
        // Notifications and chats name an order; for a partner it is the shop's order or the driver's job.
        case .order(let number): if !session.isPartner { OrderScreen(number: number) } else if session.isShop { ShopOrderScreen(number: number) } else { JobScreen(number: number) }
        case .job(let number): JobScreen(number: number)
        case .shopReviews: ShopReviewsScreen()
        case .dishEdit(let id): DishEditScreen(id: id)
        case .shopProfile: ShopProfileScreen()
        case .shopDelivery: ShopDeliveryScreen()
        case .ownDrivers: OwnDriversScreen()
        case .offers: OffersScreen()
        case .offerEdit(let id): OfferEditScreen(id: id)
        case .extras: ExtrasScreen()
        case .payments: PaymentsScreen()
        case .shopAccount: ShopAccountScreen()
        case .statements: StatementsScreen()
        case .statement(let id): StatementScreen(id: id)
        case .wallet: WalletScreen()
        case .track(let number): TrackScreen(number: number)
        case .chat(let id, let title): ChatScreen(id: id, title: title)
        case .addresses: AddressesScreen()
        case .favorites: FavoritesScreen()
        case .notifications: NotificationsScreen()
        case .personalInfo: PersonalInfoScreen()
        case .help: HelpScreen()
        }
    }
}

/// The floating bar at the bottom, with a pill on the current tab.
private struct TabPills: View {
    @Environment(AppSession.self) private var session
    let nav: Navigator
    @ScaledMetric private var textSize = 13
    var body: some View {
        HStack {
            ForEach(nav.tabs, id: \.self) { tab in
                let selected = nav.tab == tab
                Button {
                    withAnimation(.spring.speed(2.5)) { nav.show(tab, selected ? [] : nil) }
                } label: {
                    HStack(spacing: 6) {
                        tab.image(selected).frame(height: 24).bounce(on: selected)
                        if selected { Text(tab.title).font(Theme.font(min(textSize, 17), .medium)) }
                    }
                    .padding(.vertical, 11).padding(.horizontal, nav.tabs.count > 4 ? 13 : 18)
                    .foregroundStyle(selected ? Color.white : Color(hex: 0x8794B4))
                    .background { if selected { Capsule().fill(.tint) } }
                    .overlay(alignment: .topTrailing) { if badge(tab) > 0, !selected { Badge(count: badge(tab)).offset(x: -4) } }
                }
                .buttonStyle(.plain)
                .accessibilityLabel(badge(tab) > 0 ? "\(tab.title), \(badge(tab))" : tab.title)
                .accessibilityAddTraits(selected ? .isSelected : [])
                if tab != .profile { Spacer(minLength: 0) }
            }
        }
        .padding(8)
        .background(Color.white, in: .capsule).overlay { Capsule().stroke(Theme.line, lineWidth: 0.8) }
        .shadow(color: Color(hex: 0x0B1437).opacity(0.12), radius: 16, y: 5)
        .frame(maxWidth: 420)
        .padding(.horizontal, 16).padding(.top, 26).padding(.bottom, 4)
        .frame(maxWidth: .infinity)
        // Fades what scrolls behind, so words never run through the bar.
        .background { LinearGradient(stops: [.init(color: Theme.canvas.opacity(0), location: 0), .init(color: Theme.canvas, location: 0.45)], startPoint: .top, endPoint: .bottom).ignoresSafeArea().allowsHitTesting(false) }
    }
    private func badge(_ tab: AppTab) -> Int {
        switch tab {
        case .chat: session.unread.chats
        case .bucket: session.bucket?.itemCount ?? 0
        default: 0
        }
    }
}
