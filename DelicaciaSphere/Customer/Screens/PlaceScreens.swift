//
//  PlaceScreens.swift
//  DelicaciaSphere
//
//  Choosing where to deliver, and the saved addresses.
//

import CoreLocation
import MapKit
import SwiftUI

/// The sheet behind "Deliver to": saved addresses, or a new place on the map.
struct PlacePicker: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    var shopArea: CheckoutInfo.ShopArea?
    @State private var addresses: [Address] = []
    @State private var isLoading = true
    @State private var isKnown = false
    @State private var showsMap = false

    var body: some View {
        NavigationStack {
            Group {
                if isLoading { Skeleton().padding(16).page("Deliver to", isSheet: true) }
                else if addresses.isEmpty { AddressForm(place: session.place ?? DeliveryPlace(), shopArea: shopArea, title: "Deliver here", save: use).page("Deliver to", "Move the map to your place", isSheet: true) }
                else { list.page("Deliver to", isSheet: true) }
            }
        }
        .onAppear { if isLoading, let old = session.kept["addresses"]?.value as? [Address], !old.isEmpty { addresses = old; isLoading = false } }
        .task {
            let visit = session.visit
            if session.isSignedIn, let answer: ListAnswer<Address> = try? await session.api.get("addresses") {
                addresses = answer.data
                isKnown = true
                session.keep("addresses", answer.data, visit: visit)
            }
            isLoading = false
        }
    }

    private var list: some View {
        ScrollView {
            VStack(spacing: 14) {
                ForEach(addresses) { address in
                    Button { Task { try? await use(DeliveryPlace(address)) } } label: {
                        HStack {
                            AddressLabel(address: address)
                            if session.place?.addressId == address.id { Image(systemName: "checkmark.circle.fill").font(.system(size: 20)).foregroundStyle(.tint) }
                        }
                        .card()
                    }
                    .buttonStyle(PressableStyle())
                }
                SoftButton(title: "Somewhere else", icon: "map") { showsMap = true }
            }
            .padding(16).readableWidth()
        }
        .navigationDestination(isPresented: $showsMap) { AddressForm(place: DeliveryPlace(), shopArea: shopArea, title: "Deliver here", save: use).page("Somewhere else", "Move the map to your place") }
    }

    private func use(_ place: DeliveryPlace) async throws {
        var place = place
        // A place moved on the map is no longer the saved address it came from.
        if isKnown, !addresses.contains(where: { DeliveryPlace($0) == place }) { place.addressId = nil }
        // A new place joins the customer's addresses, as "Save as" says.
        if session.isSignedIn, place.addressId == nil { place = DeliveryPlace(try await session.saveAddress(place)) }
        await session.choose(place)
        dismiss()
    }
}

struct AddressLabel: View {
    let address: Address
    var body: some View {
        HStack(spacing: 14) {
            Image(systemName: icon).font(.system(size: 17, weight: .medium)).foregroundStyle(.tint).frame(width: 44, height: 44).background(.tint.opacity(0.10), in: .circle)
            VStack(alignment: .leading, spacing: 3) {
                HStack {
                    Text(address.label).font(Theme.font(.headline))
                    if address.isDefault { Tag(text: "Default", color: Theme.teal) }
                }
                Text([address.houseApartmentNo, address.addressDetails].compactMap { $0 }.joined(separator: ", ")).multilineTextAlignment(.leading).font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            }
            Spacer(minLength: 0)
        }
        .contentShape(.rect)
    }
    private var icon: String {
        switch address.label.lowercased() { case "home": "house"; case "work", "office": "briefcase"; default: "mappin" }
    }
}

struct AddressesScreen: View {
    @Environment(AppSession.self) private var session
    @State private var addresses: [Address]?
    @State private var editing: DeliveryPlace?
    @State private var removing: Address?

    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Loader(key: 0, name: "addresses", alwaysAsks: true, value: $addresses, load: load) { list in
                    if list.isEmpty { EmptyState(icon: "map", title: "No addresses yet", text: "Save one to order faster next time.") }
                    ForEach(list) { address in
                        VStack(alignment: .leading, spacing: 10) {
                            HStack(spacing: 8) {
                                AddressLabel(address: address)
                                CircleButton(label: "Edit \(address.label)", icon: "pencil", size: 38) { editing = DeliveryPlace(address) }
                                CircleButton(label: "Remove \(address.label)", icon: "trash", size: 38) { removing = address }
                            }
                            if !address.isDefault { ChipButton(title: "Make default", isSoft: true) { makeDefault(address) }.padding(.leading, 58) }
                        }
                        .card()
                    }
                }
            }
            .padding(16).readableWidth()
        }
        .page("Addresses", "Where we bring your food")
        .bottomBar { PrimaryButton(title: "Add new address", icon: "plus") { editing = DeliveryPlace() } }
        .sheet(item: $editing) { place in
            NavigationStack {
                AddressForm(place: place, title: place.addressId == nil ? "Add address" : "Save changes", save: save)
                    .page(place.addressId == nil ? "New address" : "Change address", "Move the map to your place", isSheet: true)
            }
        }
        .confirmationDialog("Remove this address?", isPresented: Binding(get: { removing != nil }, set: { if !$0 { removing = nil } }), titleVisibility: .visible, presenting: removing) { address in
            Button("Remove \(address.label)", role: .destructive) { remove(address) }
        }
    }

    private func load() async throws -> [Address] {
        let answer: ListAnswer<Address> = try await session.api.get("addresses")
        return answer.data
    }
    private func save(_ place: DeliveryPlace) async throws {
        let saved = try await session.saveAddress(place)
        if session.place == nil || session.place?.addressId == saved.id { await session.choose(DeliveryPlace(saved)) }
        addresses = try await load()
        editing = nil
    }
    private func makeDefault(_ address: Address) {
        Task {
            var b = DeliveryPlace(address).full
            b["is_default"] = true
            do { let _: AddressAnswer = try await session.api.put("addresses/\(address.id)", b); addresses = try await load() } catch { session.show(error) }
        }
    }
    private func remove(_ address: Address) {
        Task {
            do {
                try await session.api.call("DELETE", "addresses/\(address.id)")
                addresses?.removeAll { $0.id == address.id }
                if session.place?.addressId == address.id { await session.choose(nil) }
            } catch { session.show(error) }
        }
    }
}

extension DeliveryPlace: Identifiable { var id: Int { addressId ?? 0 } }

/// The map with the pin in the middle, and the address under it.
struct AddressForm: View {
    @Environment(AppSession.self) private var session
    @State var place: DeliveryPlace
    var shopArea: CheckoutInfo.ShopArea?
    /// A shop needs only its place and address.
    var isShop = false
    let title: String
    let save: (DeliveryPlace) async throws -> Void

    @State private var camera: MapCameraPosition
    @State private var pin: CGPoint?
    @State private var isMoving = false
    @State private var isFinding = false
    @State private var isLocated = false
    @State private var lookup: Task<Void, Never>?
    @State private var problem: String?
    @State private var isBusy = false
    @State private var locator = Locator()

    private static let islamabad = CLLocationCoordinate2D(latitude: 33.6844, longitude: 73.0479)

    init(place: DeliveryPlace, shopArea: CheckoutInfo.ShopArea? = nil, isShop: Bool = false, title: String, save: @escaping (DeliveryPlace) async throws -> Void) {
        _place = State(initialValue: place)
        self.shopArea = shopArea
        self.isShop = isShop
        self.title = title
        self.save = save
        let known = place.latitude.flatMap { lat in place.longitude.map { CLLocationCoordinate2D(latitude: lat, longitude: $0) } }
        let center = known ?? shopArea.map { CLLocationCoordinate2D(latitude: $0.latitude, longitude: $0.longitude) } ?? Self.islamabad
        _camera = State(initialValue: .region(MKCoordinateRegion(center: center, latitudinalMeters: known == nil ? 6000 : 700, longitudinalMeters: known == nil ? 6000 : 700)))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                map
                Group {
                    FormField(title: isFinding ? "Finding the address…" : "Address", prompt: "Area and road", lines: 3, text: $place.details)
                    if !isShop {
                    FormField(title: "House or apartment", prompt: "House 91, floor 2", icon: "house", text: $place.house)
                    HStack(spacing: 12) {
                        FormField(title: "Street", prompt: "Street 5", text: $place.street)
                        FormField(title: "Postal code", prompt: "44000", text: $place.postalCode).keyboardType(.numberPad)
                    }
                    Heading("Save as").padding(.top, 4)
                    HStack(spacing: 8) {
                        ForEach(["Home", "Work", "Other"], id: \.self) { label in
                            ChipButton(title: label, icon: ["Home": "house.fill", "Work": "briefcase.fill"][label] ?? "mappin", isSoft: place.label != label) { place.label = label }
                                .accessibilityAddTraits(place.label == label ? .isSelected : [])
                        }
                    }
                    }
                }
                .padding(.horizontal, 16)
            }
            .readableWidth()
            .padding(.bottom, 16)
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .bottomBar { FormProblem(text: problem); PrimaryButton(title: title, isBusy: isBusy, action: submit) }
    }

    private var map: some View {
        MapReader { proxy in mapView(proxy) }
    }

    private func mapView(_ proxy: MapProxy) -> some View {
        Map(position: $camera) {
            UserAnnotation()
            if let shopArea {
                MapCircle(center: CLLocationCoordinate2D(latitude: shopArea.latitude, longitude: shopArea.longitude), radius: shopArea.radiusKm * 1000)
                    .foregroundStyle(.blue.opacity(0.08)).stroke(.blue.opacity(0.5), lineWidth: 1)
            }
        }
        .onMapCameraChange(frequency: .continuous) { _ in if !isMoving { isMoving = true } }
        .onMapCameraChange(frequency: .onEnd) { context in
            isMoving = false
            // The map also settles while it opens. Only the customer moving it, or their location, chooses a place.
            guard camera.positionedByUser || isLocated else { return }
            // Read the place under the pin itself: the map can run under a cutout, so its own center may differ.
            settle(pin.flatMap { proxy.convert($0, from: .global) } ?? context.region.center)
        }
        .frame(height: 280)
        .overlay {
            Color.clear.frame(width: 1, height: 1).allowsHitTesting(false)
                .onGeometryChange(for: CGPoint.self) { CGPoint(x: $0.frame(in: .global).midX, y: $0.frame(in: .global).midY) } action: { pin = $0 }
        }
        .overlay {
            PlacePin(isLifted: isMoving)
        }
        .overlay(alignment: .bottomTrailing) {
            CircleButton(label: "Use my location", icon: "location.fill", isSolid: true, size: 48) {
                Task {
                    if let here = await locator.find() { isLocated = true; withAnimation { camera = .region(MKCoordinateRegion(center: here, latitudinalMeters: 500, longitudinalMeters: 500)) } }
                    else { session.notice = "Your location is not available. Move the map to your place instead." }
                }
            }
            .padding(12)
        }
        .overlay(alignment: .top) {
            if place.latitude == nil {
                Text("Move the map to your place").font(Theme.font(.footnote, .semibold))
                    .padding(.horizontal, 12).padding(.vertical, 7).foregroundStyle(Theme.ink).background(.white, in: .capsule).shadow(color: .black.opacity(0.12), radius: 5, y: 2).padding(12)
            }
        }
    }

    /// Asks for the street address once, after the pin stops, because each lookup may cost money.
    private func settle(_ point: CLLocationCoordinate2D) {
        if let lat = place.latitude, let lon = place.longitude, abs(lat - point.latitude) < 0.00002, abs(lon - point.longitude) < 0.00002 { return }
        place.latitude = (point.latitude * 1e6).rounded() / 1e6
        place.longitude = (point.longitude * 1e6).rounded() / 1e6
        lookup?.cancel()
        lookup = Task {
            try? await Task.sleep(for: .milliseconds(500))
            guard !Task.isCancelled, let lat = place.latitude, let lon = place.longitude else { return }
            isFinding = true
            if let answer: MapAddressAnswer = try? await session.api.post("maps/address", ["latitude": lat, "longitude": lon]), !Task.isCancelled, let text = answer.address { place.details = text }
            isFinding = false
        }
    }

    private func submit() {
        guard place.latitude != nil else { problem = "Move the map so the pin is on your place."; return }
        guard !place.details.trimmingCharacters(in: .whitespaces).isEmpty else { problem = "Enter the address."; return }
        isBusy = true
        problem = nil
        Task {
            do { try await save(place) } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

/// The pin over the middle of the map. Its tip marks the place, and it lifts while the map moves.
struct PlacePin: View {
    let isLifted: Bool
    var body: some View {
        ZStack(alignment: .bottom) {
            Ellipse().fill(.black.opacity(isLifted ? 0.12 : 0.25)).frame(width: isLifted ? 20 : 12, height: 5).offset(y: 2.5)
            VStack(spacing: -7) {
                Circle().fill(.tint).frame(width: 38, height: 38).overlay { Circle().fill(.white).frame(width: 14, height: 14) }.zIndex(1)
                Image(systemName: "arrowtriangle.down.fill").font(.system(size: 19)).foregroundStyle(.tint)
            }
            .shadow(color: .black.opacity(0.2), radius: 3, y: 2).offset(y: isLifted ? -14 : 0)
        }
        .frame(height: 50, alignment: .bottom).offset(y: -25)
        .animation(.snappy(duration: 0.2), value: isLifted).allowsHitTesting(false).accessibilityHidden(true)
    }
}

/// Asks once for the phone's location.
@MainActor
final class Locator: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var waiting: CheckedContinuation<CLLocationCoordinate2D?, Never>?

    func find() async -> CLLocationCoordinate2D? {
        guard waiting == nil else { return nil }
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyNearestTenMeters
        return await withCheckedContinuation { continuation in
            waiting = continuation
            switch manager.authorizationStatus {
            case .notDetermined: manager.requestWhenInUseAuthorization()
            case .denied, .restricted: finish(nil)
            default: manager.requestLocation()
            }
        }
    }
    private func finish(_ point: CLLocationCoordinate2D?) { waiting?.resume(returning: point); waiting = nil }

    nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            guard waiting != nil else { return }
            if status == .denied || status == .restricted { finish(nil) } else if status != .notDetermined { self.manager.requestLocation() }
        }
    }
    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        let point = locations.last?.coordinate
        Task { @MainActor in finish(point) }
    }
    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) { Task { @MainActor in finish(nil) } }
}
