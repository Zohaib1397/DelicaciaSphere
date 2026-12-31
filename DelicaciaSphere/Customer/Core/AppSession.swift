//
//  AppSession.swift
//  DelicaciaSphere
//

import SwiftUI

/// Where the customer wants the food: a saved address, or a place picked on the map.
struct DeliveryPlace: Codable, Hashable {
    var addressId: Int?
    var label = "Home"
    var details = ""
    var house = ""
    var street = ""
    var postalCode = ""
    var latitude: Double?
    var longitude: Double?

    init() {}
    init(_ a: Address) {
        addressId = a.id
        label = a.label
        details = a.addressDetails
        house = a.houseApartmentNo ?? ""
        street = a.street ?? ""
        postalCode = a.postalCode ?? ""
        latitude = a.latitude
        longitude = a.longitude
    }

    /// Everything an address keeps. An order takes no postal code.
    var full: [String: Any] { postalCode.isEmpty ? body : body.merging(["postal_code": postalCode]) { $1 } }
    var body: [String: Any] {
        var b: [String: Any] = ["label": label, "address_details": details]
        if !house.isEmpty { b["house_apartment_no"] = house }
        if !street.isEmpty { b["street"] = street }
        if let latitude, let longitude { b["latitude"] = latitude; b["longitude"] = longitude }
        return b
    }
}

/// An answer kept while the app runs, so a page that was open before shows at once.
struct Kept {
    var value: Any
    let key: AnyHashable
    private let at = Date()
    init(_ value: Any, key: AnyHashable) { self.value = value; self.key = key }
    var isFresh: Bool { Date().timeIntervalSince(at) < 120 }
}

@MainActor @Observable
final class CheckoutDraft {
    var name = ""
    var phone = ""
    var table = ""
    var note = ""
    var savesAddress = true
}

@MainActor @Observable
final class AppSession {
    enum Phase { case splash, welcome, waiting, main }

    /// One code base, two apps: customers order with one, shops and drivers work with the other.
    #if PARTNER
    let isPartner = true
    #elseif DEBUG
    let isPartner = ProcessInfo.processInfo.arguments.contains("--partner")
    #else
    let isPartner = false
    #endif
    /// False while an admin has not approved this shop or driver yet.
    private(set) var isApproved = true
    var isShop: Bool { user?.role == "vendor" }
    private func accepts(_ user: AccountUser) -> Bool { isPartner ? ["vendor", "driver"].contains(user.role) : user.role == "customer" }

    let api = API()
    @ObservationIgnored private(set) lazy var live = LiveUpdates(api: api)

    var phase = Phase.splash
    var config: AppConfig?
    var user: AccountUser?
    var needsEmailVerification = false
    var bucket: Bucket?
    var favoriteIds: Set<Int> = []
    var unread = UnreadCounts(notifications: 0, chats: 0)
    /// A short message shown over any screen.
    var notice: String?
    var pendingAdd: PendingAdd?
    /// The start-up problem, when the app could not reach the server.
    var startProblem: String?
    /// Goes up when what is on the screens may have changed: sign-in, sign-out, new place.
    var reloadKey = 0
    /// Answers by name. Emptied at sign-out.
    @ObservationIgnored private(set) var kept: [String: Kept] = [:]
    /// Goes up at sign-in and sign-out, so an answer for one customer is never kept for the next.
    @ObservationIgnored private(set) var visit = 0
    /// What the customer typed at checkout, until the order is placed.
    var draft = CheckoutDraft()

    var place: DeliveryPlace? {
        didSet {
            api.latitude = place?.latitude
            api.longitude = place?.longitude
            #if DEBUG
            if Demo.isOn { return }
            #endif
            UserDefaults.standard.set(place.flatMap { try? JSONEncoder().encode($0) }, forKey: "place")
        }
    }

    var isSignedIn: Bool { user != nil }
    var accent: Color { Theme.accent(config?.colorScheme) }

    init() {
        #if DEBUG
        if Demo.isOn {
            // The demo has its own customer, and never touches the saved one.
            api.token = ["guest", "login"].contains(Demo.screen) ? nil : "demo"
            api.guestToken = "demo"
            return
        }
        #endif
        api.token = Keychain.read("token")
        api.guestToken = Keychain.read("guest")
        if let data = UserDefaults.standard.data(forKey: "place"), let saved = try? JSONDecoder().decode(DeliveryPlace.self, from: data) {
            place = saved
            api.latitude = saved.latitude
            api.longitude = saved.longitude
        }
        api.onSignedOut = { [weak self] in
            self?.forgetUser()
            self?.phase = .welcome
            self?.notice = "Please sign in again."
        }
    }

    // MARK: Start

    func start() async {
        startProblem = nil
        do {
            async let pause: Void? = try? Task.sleep(for: .seconds(1))
            config = try await api.get("app-config")
            if !isPartner { try await ensureGuest() }
            if api.token != nil {
                do {
                    let me: MeAnswer = try await api.get("auth/me")
                    guard accepts(me.user) else { await turnAway(); return }
                    isApproved = me.isApproved ?? true
                    enter(me.user, needsVerification: me.needsEmailVerification ?? false)
                } catch let error as APIError where error.status == 401 {
                    _ = await pause
                    return
                }
            }
            _ = await pause
            let seenWelcome = UserDefaults.standard.bool(forKey: "isGuest")
            phase = isSignedIn && !isApproved ? .waiting : isSignedIn || (seenWelcome && !isPartner) ? .main : .welcome
            #if DEBUG
            if Demo.isOn { phase = Demo.screen == "login" ? .welcome : Demo.screen == "waiting" ? .waiting : .main }
            #endif
            await refreshBucket()
        } catch {
            startProblem = error.localizedDescription
        }
    }

    /// One guest code per phone. It stays after login and logout.
    private func ensureGuest() async throws {
        guard api.guestToken == nil else { return }
        let answer: GuestAnswer = try await api.post("guest")
        api.guestToken = answer.guestToken
        Keychain.write("guest", answer.guestToken)
    }

    // MARK: Sign in and out

    func login(_ login: String, _ password: String) async throws {
        try await signIn("auth/login", ["login": login, "password": password])
    }

    func register(name: String, email: String, phone: String, password: String) async throws {
        try await signIn("auth/register", ["full_name": name, "email": email, "phone_number": phone, "password": password, "terms": true])
    }

    private func signIn(_ path: String, _ body: [String: Any]) async throws {
        if !isPartner { try? await ensureGuest() }
        var body = body
        body["device_name"] = UIDevice.current.model
        let answer: AuthToken = try await api.post(path, body)
        api.token = answer.token
        guard accepts(answer.user) else { await turnAway(); return }
        if isPartner { let me: MeAnswer = try await api.get("auth/me"); isApproved = me.isApproved ?? true }
        Keychain.write("token", answer.token)
        if place?.addressId != nil { place = nil }
        forgetPages()
        enter(answer.user, needsVerification: false)
        phase = isApproved ? .main : .waiting
        reloadKey += 1
        if let me: MeAnswer = try? await api.get("auth/me") { needsEmailVerification = me.needsEmailVerification ?? false }
        await refreshBucket()
    }

    /// A shop or driver who wants to join. An admin decides, and until then the app waits.
    func apply(as kind: String, _ body: [String: Any]) async throws { try await signIn("applications/\(kind)", body.merging(["terms": true]) { $1 }) }
    func checkApproval() async throws {
        let me: MeAnswer = try await api.get("auth/me")
        if me.isApproved ?? true { isApproved = true; phase = .main; reloadKey += 1 }
    }

    /// Shops and drivers have their own app.
    private func turnAway() async {
        try? await api.call("POST", "auth/logout")
        forgetUser()
        phase = .welcome
        notice = isPartner ? "This app is for shops and drivers. Please order in the Delicacia Sphere app." : "Please use the Partner app"
    }

    func continueAsGuest() {
        UserDefaults.standard.set(true, forKey: "isGuest")
        phase = .main
        Task { await refreshBucket() }
    }

    func logout() async {
        try? await api.call("POST", "auth/logout")
        forgetUser()
        phase = .welcome
    }

    func deleteAccount(password: String) async throws {
        try await api.call("DELETE", "account", ["current_password": password])
        forgetUser()
        phase = .welcome
    }

    private func enter(_ user: AccountUser, needsVerification: Bool) {
        self.user = user
        needsEmailVerification = needsVerification
        live.start(config?.live)
        Task {
            if !isPartner { await loadDefaultPlace() }
            await refreshUnread()
            await Alerts.shared.check(api)
        }
        #if DEBUG
        if Demo.isOn { return }
        #endif
        if config?.push?.isOn == true { Push.shared.register(api) }
    }

    private func forgetUser() {
        live.stop()
        Alerts.shared.forget()
        api.token = nil
        Keychain.write("token", nil)
        Task { await Push.shared.forget(api) }
        forgetPages()
        user = nil
        isApproved = true
        needsEmailVerification = false
        bucket = nil
        favoriteIds = []
        unread = UnreadCounts(notifications: 0, chats: 0)
        place = nil
        UserDefaults.standard.set(false, forKey: "isGuest")
        reloadKey += 1
    }

    // MARK: Kept pages

    func keep(_ name: String, _ value: Any, key: AnyHashable = 0, visit: Int) {
        if visit == self.visit { kept[name] = Kept(value, key: key) }
    }
    /// Takes over a change made on the page, without calling it fresh.
    func update(_ name: String, _ value: Any, visit: Int?) {
        if visit == self.visit { kept[name]?.value = value }
    }
    private func forgetPages() {
        visit += 1
        kept = [:]
        draft = CheckoutDraft()
    }

    // MARK: Shared data

    private func loadDefaultPlace() async {
        guard let list: ListAnswer<Address> = try? await api.get("addresses") else { return }
        if let here = place {
            // Chosen before signing in: it becomes the first saved address.
            guard here.addressId == nil, here.latitude != nil, list.data.isEmpty, let saved = try? await saveAddress(here) else { return }
            await choose(DeliveryPlace(saved))
        } else if let first = list.data.first(where: \.isDefault) ?? list.data.first { await choose(DeliveryPlace(first)) }
    }

    func saveAddress(_ place: DeliveryPlace) async throws -> Address {
        let answer: AddressAnswer
        if let id = place.addressId { answer = try await api.put("addresses/\(id)", place.full) } else { answer = try await api.post("addresses", place.full) }
        if var list = kept["addresses"]?.value as? [Address] {
            if let at = list.firstIndex(where: { $0.id == answer.address.id }) { list[at] = answer.address } else { list.append(answer.address) }
            kept["addresses"]?.value = list
        }
        return answer.address
    }

    func choose(_ place: DeliveryPlace?) async {
        self.place = place
        reloadKey += 1
        await refreshBucket()
    }

    func refreshBucket() async {
        if !isPartner, let answer: BucketAnswer = try? await api.get("bucket") { bucket = answer.bucket }
    }

    func refreshUnread() async {
        guard isSignedIn, let counts: UnreadCounts = try? await api.get("unread-counts") else { return }
        unread = counts
    }

    func toggleFavorite(_ id: Int) async {
        guard isSignedIn else { notice = "Sign in to keep your favorite dishes."; return }
        let wasFavorite = favoriteIds.contains(id)
        if wasFavorite { favoriteIds.remove(id) } else { favoriteIds.insert(id) }
        do { try await api.call(wasFavorite ? "DELETE" : "POST", "favorites/\(id)") } catch {
            if wasFavorite { favoriteIds.insert(id) } else { favoriteIds.remove(id) }
            show(error)
        }
    }

    func show(_ error: Error) {
        guard !(error is CancellationError) else { return }
        if (error as? APIError)?.status == 401 { return }
        notice = error.localizedDescription
    }
}
