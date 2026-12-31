//
//  ShopSettingsScreens.swift
//  Delicacia Partner
//

import PhotosUI
import SwiftUI

struct ShopProfileScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    @State private var settings: ShopSettings?
    @State private var form: ShopSettings.Profile?
    @State private var saved: ShopSettings.Profile?
    @State private var logo: Data?
    @State private var cover: Data?
    @State private var pickedLogo: PhotosPickerItem?
    @State private var pickedCover: PhotosPickerItem?
    @State private var showsMap = false
    @State private var leaves = false
    @State private var problem: String?
    @State private var isBusy = false
    private var hasChanges: Bool { form != saved || logo != nil || cover != nil }

    var body: some View {
        ScrollView {
            Loader(key: 0, name: "shop-settings", alwaysAsks: true, value: $settings, load: { try await session.api.get("vendor/shop") }) { _ in if form != nil { fields } }
                .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .page("Shop profile", "How customers find and recognise you")
        .bottomBar { if form != nil { FormProblem(text: problem); PrimaryButton(title: "Save profile", isBusy: isBusy, action: save).disabled(!hasChanges) } }
        .environment(\.leave) { if hasChanges, !isBusy { leaves = true } else { dismiss() } }
        .blocksSwipeBack(hasChanges)
        // The newest answer fills the form, unless something was typed already.
        .onChange(of: settings?.shop, initial: true) { _, new in if let new { if !hasChanges { form = new }; saved = new } }
        .onChange(of: pickedLogo) { _, item in read(item) { logo = $0.squareJPEG(side: 800); pickedLogo = nil } }
        .onChange(of: pickedCover) { _, item in read(item) { cover = $0.wideJPEG(most: 1600); pickedCover = nil } }
        .sheet(isPresented: $showsMap) {
            NavigationStack {
                AddressForm(place: place, isShop: true, title: "Use this place") { new in form?.address = new.details; form?.latitude = new.latitude.map { "\($0)" }; form?.longitude = new.longitude.map { "\($0)" }; showsMap = false }
                    .page("Your shop's place", "Move the map until the pin is on your shop", isSheet: true)
            }
            .environment(\.leave, nil)
        }
        .alert("Leave without saving?", isPresented: $leaves) { Button("Leave", role: .destructive) { dismiss() }; Button("Keep editing", role: .cancel) {} } message: { Text("What you changed here is lost.") }
    }

    private var place: DeliveryPlace {
        var place = DeliveryPlace()
        place.details = form?.address ?? ""
        place.latitude = form?.latitude.flatMap(Double.init)
        place.longitude = form?.longitude.flatMap(Double.init)
        return place
    }
    private func read(_ item: PhotosPickerItem?, _ use: @escaping (UIImage) -> Void) {
        guard let item else { return }
        Task { if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data) { use(image) } else { problem = "This picture could not be opened. Choose another one." } }
    }

    @ViewBuilder private var fields: some View {
        let form = Binding(get: { self.form! }, set: { self.form = $0 })
        let f = form.wrappedValue
        VStack(alignment: .leading, spacing: 14) {
            VStack(alignment: .leading, spacing: 12) {
                Heading("Pictures", note: "A wide photo of your food or shop works best as the cover.")
                PhotosPicker(selection: $pickedCover, matching: .images) {
                    shown(cover, f.coverUrl, 1200).frame(height: 130).frame(maxWidth: .infinity).clipShape(.rect(cornerRadius: 16))
                        .overlay(alignment: .topTrailing) { Image(systemName: "camera.fill").font(.system(size: 14)).foregroundStyle(.white).frame(width: 34, height: 34).background(.tint, in: .circle).padding(10) }
                }
                .buttonStyle(PressableStyle()).accessibilityLabel("Change the cover photo")
                HStack(spacing: 12) {
                    shown(logo, f.logoUrl, 400).frame(width: 64, height: 64).clipShape(.rect(cornerRadius: 16))
                    PhotosPicker(selection: $pickedLogo, matching: .images) { Label("Change logo", systemImage: "camera.fill").font(Theme.font(13, .medium)).foregroundStyle(.tint).padding(.horizontal, 14).frame(minHeight: 36).background(.tint.opacity(0.10), in: .capsule) }.buttonStyle(PressableStyle())
                }
            }
            .card()
            VStack(spacing: 12) {
                FormField(title: "Shop name", prompt: "Biryani Darbar", icon: "storefront", text: form.shopName)
                FormField(title: "Shop phone", prompt: "051 2345678", icon: "phone", text: Binding(get: { f.phoneNumber ?? "" }, set: { form.wrappedValue.phoneNumber = $0 })).keyboardType(.phonePad)
            }
            .card()
            VStack(alignment: .leading, spacing: 10) {
                Heading("Location", note: "Customers see how far you are, and drivers find you.")
                if f.latitude == nil { Fact(icon: "exclamationmark.triangle.fill", text: "Not on the map yet", color: Theme.amber) }
                else if let address = f.address { HStack(alignment: .top, spacing: 8) { Image(systemName: "mappin.and.ellipse").foregroundStyle(.tint); Text(address).foregroundStyle(Theme.ink) }.font(Theme.font(.subheadline)) }
                SoftButton(title: f.latitude == nil ? "Set it on the map" : "Change the place", icon: "map") { showsMap = true }
            }
            .frame(maxWidth: .infinity, alignment: .leading).card()
            VStack(alignment: .leading, spacing: 10) {
                Heading("Opening hours", note: "A closing time before the opening time means after midnight.")
                ForEach(form.openingHours, id: \.day) { $day in
                    VStack(alignment: .leading, spacing: 6) {
                        Toggle(isOn: $day.isOpen) { HStack(spacing: 8) { Text(day.day.capitalized).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink); if !day.isOpen { Text("Closed").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) } } }
                        if day.isOpen { HStack(spacing: 10) { time($day.opens, "\(day.day.capitalized) opens"); Text("to").font(Theme.font(.footnote)).foregroundStyle(Theme.muted); time($day.closes, "\(day.day.capitalized) closes") } }
                    }
                }
                if let first = f.openingHours.first(where: \.isOpen) {
                    ChipButton(title: "Use \(first.day.capitalized)'s hours every day", isSoft: true) { form.wrappedValue.openingHours = f.openingHours.map { .init(day: $0.day, isOpen: true, opens: first.opens, closes: first.closes) } }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading).card()
        }
    }
    @ViewBuilder private func shown(_ new: Data?, _ url: String?, _ width: Int) -> some View {
        if let image = new.flatMap(UIImage.init) { Color.clear.overlay { Image(uiImage: image).resizable().scaledToFill() }.clipped() } else { RemoteImage(url: url, width: width, name: form?.shopName ?? "") }
    }
    /// The server keeps the clock on the wall, "10:00", so the phone's own time zone plays no part.
    private func time(_ value: Binding<String>, _ label: String) -> some View {
        DatePicker(label, selection: Binding(get: {
            let parts = value.wrappedValue.split(separator: ":").compactMap { Int($0) }
            return Calendar.current.date(from: DateComponents(year: 2026, month: 1, day: 1, hour: parts.first ?? 10, minute: parts.count > 1 ? parts[1] : 0)) ?? .now
        }, set: { let c = Calendar.current.dateComponents([.hour, .minute], from: $0); value.wrappedValue = String(format: "%02d:%02d", c.hour ?? 0, c.minute ?? 0) }), displayedComponents: .hourAndMinute).labelsHidden()
    }
    private func save() {
        guard let f = form, !isBusy else { return }
        if f.shopName.trimmingCharacters(in: .whitespaces).isEmpty { problem = "Enter your shop's name."; return }
        guard let address = f.address, !address.isEmpty, let latitude = f.latitude, let longitude = f.longitude else { problem = "Set your shop's place on the map."; return }
        isBusy = true
        problem = nil
        let phone = (f.phoneNumber ?? "").trimmingCharacters(in: .whitespaces)
        let body: [String: Any] = ["shop_name": f.shopName, "phone_number": phone.isEmpty ? NSNull() : phone, "address": address, "latitude": latitude, "longitude": longitude,
                                   "opening_hours": f.openingHours.map { ["day": $0.day, "is_open": $0.isOpen, "opens": $0.opens, "closes": $0.closes] as [String: Any] }]
        let visit = session.visit
        Task {
            do {
                let new: ShopSettings = try await session.api.save("vendor/shop", body, pictures: ["logo": logo, "cover": cover].compactMapValues { $0 })
                logo = nil; cover = nil
                form = new.shop; saved = new.shop; settings = new
                session.keep("shop-settings", new, visit: visit)
                session.notice = "Your shop profile is saved."
            } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

/// How customers can order, and who brings it. Every switch saves straight away.
struct ShopDeliveryScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var settings: ShopSettings?
    @State private var switches: ShopSettings.Mode?
    @State private var problem: String?
    @State private var isBusy = false
    private static let kinds = ["delivery": ("Home delivery", "Orders are brought to the customer, as far as you deliver."), "pickup": ("Pickup", "Customers collect their order from your shop."), "dine_in": ("Dine-in", "Customers order from their table and pay there.")]
    private static let modes = ["system": "The platform's drivers deliver your orders.", "own": "Drivers you add deliver your orders, and only yours.", "self": "You take the food to the customer and collect the cash. No driver account needed."]

    var body: some View {
        ScrollView {
            Loader(key: 0, name: "shop-settings", alwaysAsks: true, value: $settings, load: { try await session.api.get("vendor/shop") }) { content($0.delivery) }
                .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively).page("Orders and delivery", "Every switch saves straight away")
        .alert("Switch to \(switches?.label.lowercased() ?? "")?", isPresented: Binding(get: { switches != nil }, set: { if !$0 { switches = nil } }), presenting: switches) { mode in
            Button("Switch") { put("delivery", ["mode": mode.value, "is_on": true, "replace": true]) }
            Button("Keep it", role: .cancel) {}
        } message: { _ in Text("Only one can deliver at a time. \(settings?.delivery.chosen?.label ?? "") is turned off.") }
    }

    @ViewBuilder private func content(_ d: ShopSettings.Delivery) -> some View {
        let chosen = d.chosen
        VStack(alignment: .leading, spacing: 14) {
            if !d.takesOrders { FormProblem(text: "Customers cannot order from you right now. " + (d.isOverLimit ? "You reached the limit of what you can owe the platform." : "Turn on at least one way to order.")).card() }
            FormProblem(text: problem)
            VStack(alignment: .leading, spacing: 14) {
                Heading("How customers can order", note: "Orders already placed carry on.")
                ForEach(d.orderTypes, id: \.value) { kind in
                    let words = Self.kinds[kind.value] ?? (kind.value, "")
                    SwitchRow(title: words.0, note: kind.isAllowed ? words.1 : "Turned off by the admin", isOn: Binding(get: { kind.isOn && kind.isAllowed }, set: { put("order-types", ["type": kind.value, "is_on": $0]) })).disabled(!kind.isAllowed || isBusy)
                }
            }
            .card()
            if d.orderTypes.contains(where: { $0.value == "delivery" && $0.isOn && $0.isAllowed }) {
                VStack(alignment: .leading, spacing: 14) {
                    Heading("Who delivers?")
                    ForEach(d.choices) { mode in
                        SwitchRow(title: mode.label, note: mode.isAllowed ? Self.modes[mode.value] ?? mode.hint : mode.hint ?? "Turned off by the admin", isOn: Binding(get: { mode.isChosen && mode.isAllowed }, set: { isOn in
                            if isOn, let chosen, chosen.value != mode.value { switches = mode } else { put("delivery", ["mode": mode.value, "is_on": isOn]) }
                        })).disabled(!mode.isAllowed || isBusy)
                    }
                    if let text = chosen == nil ? "Choose who delivers your orders to start taking delivery orders." : !d.hasPin ? "You do not deliver yet. Set your place on the map in your shop profile." : d.missingDrivers != nil ? "You do not deliver yet, because there is no driver." : nil {
                        Label { Text(text).foregroundStyle(Theme.ink) } icon: { Image(systemName: "exclamationmark.triangle.fill").foregroundStyle(Theme.amber) }.font(Theme.font(.footnote))
                    }
                    if chosen?.value == "own" { SoftButton(title: "Manage my drivers", icon: "person.2") { nav.push(.ownDrivers) } }
                }
                .card()
                if chosen != nil {
                    RadiusCard(delivery: d, isBusy: isBusy) { put("delivery-radius", ["delivery_radius_km": $0 ?? NSNull()]) }.id(d.radiusKm)
                    ChargeCard(charge: d.charge, isBusy: isBusy) { put("delivery-charge", $0) }.id(d.charge)
                }
            }
        }
    }
    private func put(_ path: String, _ body: [String: Any]) {
        guard !isBusy else { return }
        isBusy = true
        problem = nil
        let visit = session.visit
        Task {
            do { let new: ShopSettings = try await session.api.put("vendor/shop/\(path)", body); withAnimation { settings = new }; session.keep("shop-settings", new, visit: visit) } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

private struct RadiusCard: View {
    let delivery: ShopSettings.Delivery
    let isBusy: Bool
    let save: (Any?) -> Void
    @State private var km = ""
    var body: some View {
        let usual = delivery.defaultRadiusKm.formatted()
        VStack(alignment: .leading, spacing: 12) {
            Heading("How far you deliver", note: "Customers farther away cannot choose delivery. Leave it empty for the usual \(usual) km.")
            FormField(title: "Deliver up to (km)", prompt: "\(usual) (usual)", text: $km.amount).keyboardType(.decimalPad)
            SoftButton(title: "Save distance") { save(km.isEmpty ? nil : km) }.disabled(isBusy || km == delivery.radiusKm ?? "")
        }
        .card().onAppear { km = delivery.radiusKm ?? "" }
    }
}

private struct ChargeCard: View {
    let charge: ShopSettings.Charge
    let isBusy: Bool
    let save: ([String: Any]) -> Void
    @State private var type = ""
    @State private var flat = ""
    @State private var baseKm = ""
    @State private var base = ""
    @State private var perKm = ""

    private var platform: String {
        let r = charge.platform, money = { (v: Double?) in Show.money(String(format: "%.2f", v ?? 0)) }
        return r.type == "flat" ? "\(money(r.flatCharge)) for every delivery" : "\(money(r.baseCharge)) up to \((r.baseKm ?? 0).formatted()) km, then \(money(r.perKmCharge)) for each extra km"
    }
    private var amounts: [String: String] { type == "flat" ? ["delivery_flat_charge": flat] : type == "distance" ? ["delivery_base_km": baseKm, "delivery_base_charge": base, "delivery_per_km_charge": perKm] : [:] }
    private var isNew: Bool {
        let a = charge.amounts, old = ["delivery_flat_charge": a.deliveryFlatCharge, "delivery_base_km": a.deliveryBaseKm, "delivery_base_charge": a.deliveryBaseCharge, "delivery_per_km_charge": a.deliveryPerKmCharge]
        return type != charge.type || amounts.contains { $0.value != (old[$0.key] ?? nil) ?? "" }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Heading("Delivery charge")
            if !charge.mayUseOwn { Text("Customers pay \(platform). The admin sets this for the platform's drivers.").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted) } else {
                option("platform", "The platform's charge", "Customers pay \(platform).")
                option("flat", "My own flat charge", "The same amount for every delivery, near or far.")
                option("distance", "My own charge by distance", "One amount up to a base distance, then more for each extra km.")
                if type == "flat" { FormField(title: "Delivery charge", prompt: "150", prefix: "Rs.", text: $flat.amount).keyboardType(.decimalPad) }
                if type == "distance" {
                    HStack(spacing: 10) {
                        FormField(title: "Base distance (km)", prompt: "3", text: $baseKm.amount).keyboardType(.decimalPad)
                        FormField(title: "Base charge", prompt: "100", prefix: "Rs.", text: $base.amount).keyboardType(.decimalPad)
                    }
                    FormField(title: "Each extra km", prompt: "30", prefix: "Rs.", text: $perKm.amount).keyboardType(.decimalPad)
                }
                SoftButton(title: "Save delivery charge") { save((["delivery_charge_type": type] as [String: Any]).merging(amounts) { $1 }) }.disabled(isBusy || !isNew || amounts.values.contains(""))
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading).card()
        .onAppear {
            let a = charge.amounts
            type = charge.type; flat = a.deliveryFlatCharge ?? ""; baseKm = a.deliveryBaseKm ?? ""; base = a.deliveryBaseCharge ?? ""; perKm = a.deliveryPerKmCharge ?? ""
        }
    }
    private func option(_ value: String, _ title: String, _ note: String) -> some View {
        Button { withAnimation(.snappy) { type = value } } label: {
            HStack(spacing: 10) {
                Image(systemName: type == value ? "largecircle.fill.circle" : "circle").foregroundStyle(type == value ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.muted))
                VStack(alignment: .leading, spacing: 1) { Text(title).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink); Text(note).font(Theme.font(.footnote)).foregroundStyle(Theme.muted).multilineTextAlignment(.leading) }
                Spacer(minLength: 0)
            }
            .padding(12).overlay { RoundedRectangle(cornerRadius: 14).stroke(type == value ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.line), lineWidth: type == value ? 1.5 : 0.8) }.contentShape(.rect)
        }
        .buttonStyle(PressableStyle()).accessibilityAddTraits(type == value ? .isSelected : [])
    }
}
