//
//  OfferScreens.swift
//  Delicacia Partner
//
//  The shop's banners, and its own sizes, ingredients, toppings and drinks.
//

import PhotosUI
import SwiftUI

struct OffersScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    var body: some View {
        ScrollView {
            PagedList(name: "offers", empty: ("tag", "No offers yet", "Make a banner with a discount, or show something new."), fetch: { try await session.api.get("vendor/offers", ["page": "\($0)"]) }) { } row: { (offer: ShopOffer, _) in
                VStack(alignment: .leading, spacing: 10) {
                    BannerSlide(banner: offer.banner, height: offer.style == "picture" ? 110 : 170) { change(offer) }.opacity(offer.isActive && !offer.hasEnded ? 1 : 0.55)
                    HStack(spacing: 6) {
                        Text(offer.title).font(Theme.font(.headline)).foregroundStyle(Theme.ink).lineLimit(1)
                        Spacer(minLength: 0)
                        Tag(text: offer.hasEnded ? "Ended" : offer.isActive ? "Shown" : "Hidden", color: offer.hasEnded ? Theme.danger : offer.isActive ? Theme.success : Theme.muted)
                        ChipButton(title: "Change", isSoft: true) { change(offer) }
                    }
                    if offer.validFrom != nil || offer.validTo != nil { Text([offer.validFrom.map { "From \(Moment.words($0))" }, offer.validTo.map { "until \(Moment.words($0))" }].compactMap { $0 }.joined(separator: " ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                }
                .card()
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("Offers", "Banners on your page and on Home")
        .bottomBar { PrimaryButton(title: "New offer", icon: "plus") { nav.push(.offerEdit(nil)) } }
    }
    private func change(_ offer: ShopOffer) { session.keep("offer/\(offer.id)", offer, visit: session.visit); nav.push(.offerEdit(offer.id)) }
}

/// "2027-01-05T18:00" on the platform's clock. The phone's own time zone plays no part.
enum Moment {
    private static func format(_ text: String) -> DateFormatter { let f = DateFormatter(); f.locale = Locale(identifier: "en_US_POSIX"); f.timeZone = TimeZone(identifier: "UTC"); f.dateFormat = text; return f }
    static func date(_ text: String) -> Date { format("yyyy-MM-dd'T'HH:mm").date(from: String(text.prefix(16))) ?? .now }
    static func text(_ date: Date) -> String { format("yyyy-MM-dd'T'HH:mm").string(from: date) }
    static func words(_ text: String) -> String { var style = Date.FormatStyle(date: .abbreviated, time: .shortened); style.timeZone = TimeZone(identifier: "UTC") ?? .current; return date(text).formatted(style) }
    static func today(at time: String) -> String { let f = format("yyyy-MM-dd"); f.timeZone = .current; return f.string(from: .now) + "T" + time }
}

struct OfferEditScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let id: Int?
    @State private var offer = ShopOffer()
    @State private var saved = ShopOffer()
    @State private var hasOpened = false
    @State private var picture: Data?
    @State private var removes = false
    @State private var picked: PhotosPickerItem?
    @State private var targets: OfferTargets?
    @State private var search = ""
    @State private var leaves = false
    @State private var deletes = false
    @State private var problem: String?
    @State private var isBusy = false
    private var hasChanges: Bool { offer != saved || picture != nil || removes }
    private var hasPicture: Bool { picture != nil || (offer.imageUrl != nil && !removes) }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) { preview; look; words; kind; leads; when; if id != nil { SoftButton(title: "Delete this offer", icon: "trash", isRed: true) { deletes = true }.disabled(isBusy) } }
                .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .page(id == nil ? "New offer" : "Change offer", saved.title.isEmpty ? nil : saved.title)
        .bottomBar {
            FormProblem(text: problem)
            PrimaryButton(title: id == nil ? "Add offer" : "Save offer", isBusy: isBusy) {
                if let missing = offer.problem(hasPicture: hasPicture) { problem = missing; return }
                run(id == nil ? "Your offer is added." : "Your changes are saved.") { let _: ShopOfferAnswer = try await session.api.save(id.map { "vendor/offers/\($0)" } ?? "vendor/offers", offer.body(removesPicture: removes && picture == nil), pictures: picture.map { ["image": $0] } ?? [:]) }
            }
            .disabled(!hasChanges)
        }
        .environment(\.leave) { if hasChanges, !isBusy { leaves = true } else { dismiss() } }
        .blocksSwipeBack(hasChanges)
        .onAppear {
            guard !hasOpened else { return }
            hasOpened = true
            if let id, let old = session.kept["offer/\(id)"]?.value as? ShopOffer { offer = old; saved = old }
        }
        .onChange(of: picked) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self), let image = UIImage(data: data), let new = offer.style == "color" ? image.clearPicture() : image.wideJPEG(most: 1600) { picture = new; removes = false; problem = nil } else { problem = "This picture could not be opened. Choose another one." }
                picked = nil
            }
        }
        .alert("Leave without saving?", isPresented: $leaves) { Button("Leave", role: .destructive) { dismiss() }; Button("Keep editing", role: .cancel) {} } message: { Text("What you changed here is lost.") }
        .alert("Delete this offer?", isPresented: $deletes) {
            Button("Delete", role: .destructive) { if let id { run("The offer is deleted.") { try await session.api.call("DELETE", "vendor/offers/\(id)") } } }
            Button("Keep it", role: .cancel) {}
        } message: { Text("It cannot be brought back. To only hide it, turn off Show the banner.") }
    }

    @ViewBuilder private var preview: some View {
        let banner = { var b = offer.banner; if b.title.isEmpty { b.title = "Your title" }; if removes { b.bannerImageUrl = nil }; return b }()
        BannerSlide(banner: banner, height: offer.style == "picture" ? 112 : 184, picture: picture)
        if offer.style != "color", !hasPicture { small("The preview fills in once you choose a picture.") }
    }
    private var look: some View {
        section("Style") {
            PillPicker(options: [("color", "Color"), ("background", "Picture + text"), ("picture", "Picture only")], selection: $offer.style)
            if offer.style == "color" { colors } else if offer.style == "background" {
                small("Shade behind the text")
                PillPicker(options: [("none", "None"), ("light", "Light"), ("medium", "Medium"), ("strong", "Strong")], selection: $offer.shadeStrength)
                if offer.shadeStrength != "none" {
                    SwitchRow(title: "My own shade color", note: "Otherwise dark for white text, and light for dark text.", isOn: Binding(get: { offer.shadeColor != nil }, set: { offer.shadeColor = $0 ? "#5b0000" : nil }))
                    if offer.shadeColor != nil { HexField(title: "Shade color", text: $offer.shadeColor) }
                }
            } else { small("Picture size"); PillPicker(options: [("fill", "Fill the width"), ("whole", "Show all of it")], selection: $offer.pictureFit) }
            HStack(spacing: 8) {
                PhotosPicker(selection: $picked, matching: .images) { PickLabel(title: hasPicture ? "Change picture" : "Choose a picture", isSoft: hasPicture || offer.style == "color") }.buttonStyle(PressableStyle())
                if hasPicture, offer.style == "color" { ChipButton(title: "Remove it", isSoft: true) { picture = nil; removes = offer.imageUrl != nil } }
            }
            small(offer.style == "color" ? "A picture beside the text is optional. One with a clear background looks best." : "Best size: 1600 × 500.")
        }
    }
    @ViewBuilder private var colors: some View {
        let mode = offer.colorFrom == nil ? "brand" : offer.colorTo == nil ? "one" : "gradient", first = Theme.bannerPresets[0]
        PillPicker(options: [("brand", "App colors"), ("one", "One color"), ("gradient", "Gradient")], selection: Binding(get: { mode }, set: { new in
            offer.colorFrom = new == "brand" ? nil : offer.colorFrom ?? first.from
            offer.colorTo = new == "gradient" ? offer.colorTo ?? first.to : nil
        }))
        if mode != "brand" {
            FlowLayout(spacing: 10) {
                ForEach(Theme.bannerPresets, id: \.name) { preset in
                    let isOn = offer.colorFrom == preset.from && (mode == "one" || offer.colorTo == preset.to), from = Theme.color(preset.from) ?? .clear
                    Button { offer.colorFrom = preset.from; offer.colorTo = mode == "gradient" ? preset.to : nil; offer.textColor = preset.text } label: {
                        Circle().fill(LinearGradient(colors: [from, mode == "one" ? from : Theme.color(preset.to) ?? from], startPoint: .topLeading, endPoint: .bottomTrailing)).padding(4).overlay { if isOn { Circle().stroke(.tint, lineWidth: 2.5) } }.frame(width: 42, height: 42)
                    }
                    .buttonStyle(PressableStyle()).accessibilityLabel(preset.name).accessibilityAddTraits(isOn ? .isSelected : [])
                }
            }
            HexField(title: mode == "one" ? "Color" : "First color", text: $offer.colorFrom)
            if mode == "gradient" { HexField(title: "Second color", text: $offer.colorTo); PillPicker(options: [(90, "Across"), (135, "Corner"), (180, "Down")], selection: $offer.gradientAngle) }
        }
    }
    private var words: some View {
        section("Words", note: offer.style == "picture" ? "The name is not shown on the banner." : nil) {
            FormField(title: offer.style == "picture" ? "Name" : "Title", prompt: offer.style == "picture" ? "Eid sale" : "Hot & Crispy Offer", text: $offer.title)
            if offer.style != "picture" {
                FormField(title: "Line under the title", prompt: "Get up to 20% off", text: text(\.subtitle))
                PillPicker(options: [("light", "White text"), ("dark", "Dark text")], selection: $offer.textColor)
                PillPicker(options: [("left", "Left"), ("center", "Center"), ("right", "Right")], selection: $offer.textAlign)
            }
        }
    }
    private var kind: some View {
        section("What it is") {
            PillPicker(options: [("offer", "Offer"), ("promotion", "Promotion")], selection: $offer.type)
            if offer.type == "offer" { FormField(title: "Discount in percent, paid by your shop", prompt: "20", text: text(\.discountPercent).amount).keyboardType(.decimalPad) } else { small("A promotion shows something new and takes no money off.") }
        }
    }
    private var leads: some View {
        section("Where it leads") {
            FlowLayout { ForEach([("", "My whole shop"), ("product", "A dish"), ("category", "A category"), ("url", "A web page")], id: \.0) { value, label in ChipButton(title: label, isSoft: (offer.targetType ?? "") != value) { offer.targetType = value.isEmpty ? nil : value; offer.targetId = nil; search = "" } } }
            if offer.targetType == "url" { FormField(title: "Web page address", prompt: "https://…", text: text(\.targetUrl)).keyboardType(.URL).autocorrectionDisabled().textInputAutocapitalization(.never) }
            if offer.targetType == "product" || offer.targetType == "category" {
                Loader(key: 0, name: "offer-targets", alwaysAsks: true, value: $targets, load: { try await session.api.get("vendor/offer-targets") }) { targets in
                    let all = offer.targetType == "product" ? targets.products : targets.categories, wanted = search.trimmingCharacters(in: .whitespaces)
                    let found = all.filter { $0.id == offer.targetId } + all.filter { $0.id != offer.targetId && (wanted.isEmpty || $0.name.localizedCaseInsensitiveContains(wanted)) }
                    VStack(alignment: .leading, spacing: 10) {
                        if all.count > 12 { FormField(title: "Search", prompt: "Type a name", icon: "magnifyingglass", text: $search) }
                        FlowLayout { ForEach(found.prefix(12)) { one in ChipButton(title: one.name, icon: one.id == offer.targetId ? "checkmark" : nil, isSoft: one.id != offer.targetId) { offer.targetId = one.id } } }
                        if found.count > 12 { small("\(found.count - 12) more. Search to find them.") }
                    }
                }
            }
        }
    }
    private var when: some View {
        section("When", note: "Leave both off to show it all the time.") {
            moment("Starts", $offer.validFrom, "09:00")
            moment("Ends", $offer.validTo, "23:59")
            SwitchRow(title: "Show the banner", isOn: $offer.isActive)
            FormField(title: "Place in the list, lowest first", text: Binding(get: { "\(offer.sortOrder)" }, set: { offer.sortOrder = Int($0.filter(\.isNumber).prefix(4)) ?? 0 })).keyboardType(.numberPad)
        }
    }
    /// A day and a time, on the platform's clock like the website's form.
    @ViewBuilder private func moment(_ label: String, _ value: Binding<String?>, _ usual: String) -> some View {
        SwitchRow(title: label, isOn: Binding(get: { value.wrappedValue != nil }, set: { value.wrappedValue = $0 ? Moment.today(at: usual) : nil }))
        if let text = value.wrappedValue {
            DatePicker(label, selection: Binding(get: { Moment.date(text) }, set: { value.wrappedValue = Moment.text($0) })).labelsHidden().environment(\.timeZone, TimeZone(identifier: "UTC") ?? .current)
        }
    }
    private func section<C: View>(_ title: String, note: String? = nil, @ViewBuilder _ content: () -> C) -> some View { VStack(alignment: .leading, spacing: 12) { Heading(title, note: note); content() }.frame(maxWidth: .infinity, alignment: .leading).card() }
    private func small(_ text: String) -> some View { Text(text).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
    private func text(_ path: WritableKeyPath<ShopOffer, String?>) -> Binding<String> { Binding(get: { offer[keyPath: path] ?? "" }, set: { offer[keyPath: path] = $0.isEmpty ? nil : $0 }) }
    private func run(_ notice: String, _ work: @escaping () async throws -> Void) {
        guard !isBusy else { return }
        isBusy = true
        problem = nil
        Task { do { try await work(); session.notice = notice; dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
    }
}

/// The look of a chip, for the photo picker.
private struct PickLabel: View {
    let title: String
    var isSoft = true
    var body: some View {
        Label(title, systemImage: "camera.fill").font(Theme.font(13, .medium)).foregroundStyle(isSoft ? AnyShapeStyle(.tint) : AnyShapeStyle(.white)).padding(.horizontal, 14).frame(minHeight: 36).background(isSoft ? AnyShapeStyle(.tint.opacity(0.10)) : AnyShapeStyle(.tint), in: .capsule)
    }
}

private struct HexField: View {
    let title: String
    @Binding var text: String?
    var body: some View {
        HStack(alignment: .bottom, spacing: 10) {
            FormField(title: title, prompt: "#c2410c", text: Binding(get: { text ?? "" }, set: { text = "#" + $0.lowercased().filter { "0123456789abcdef".contains($0) }.prefix(6) })).autocorrectionDisabled().textInputAutocapitalization(.never)
            Circle().fill(Theme.color(text) ?? Theme.field).overlay { Circle().stroke(Theme.line, lineWidth: 0.8) }.frame(width: 44, height: 44).padding(.bottom, 3).accessibilityHidden(true)
        }
    }
}

// MARK: Sizes, ingredients, toppings and drinks

private let extraWords = ["sizes": ("size", "Large"), "ingredients": ("ingredient", "Lettuce"), "toppings": ("topping", "Extra cheese"), "drinks": ("drink", "Cola")]

struct ExtrasScreen: View {
    @Environment(AppSession.self) private var session
    @State private var kind = "sizes"
    @State private var text = ""
    @State private var search = ""
    @State private var editing: ShopExtra?
    @State private var shown: Pages<ShopExtra>?
    var body: some View {
        ScrollView {
            PagedList(name: "extras/\(kind)/\(search)", empty: ("magnifyingglass", "Nothing here yet", search.isEmpty ? "Add your own here. The shared ones are already there when you add a dish." : "Try another word."), fetch: fetch) {
                PillPicker(options: [("sizes", "Sizes"), ("ingredients", "Ingredients"), ("toppings", "Toppings"), ("drinks", "Drinks")], selection: $kind)
                FormField(title: "Search", prompt: "Type a name", icon: "magnifyingglass", text: $text).autocorrectionDisabled()
            } row: { (extra: ShopExtra, pages) in
                let isShared = extra.isGlobal ?? true
                Button { shown = pages; editing = extra } label: {
                    HStack(spacing: 12) {
                        if kind != "sizes" { ExtraPicture(kind: kind, extra: extra, size: 46) }
                        VStack(alignment: .leading, spacing: 1) {
                            Text(extra.name).font(Theme.font(.headline)).foregroundStyle(Theme.ink)
                            let details = [(extra.defaultPrice ?? extra.price).map(Show.money), extra.volume, extra.drinkType].compactMap { $0 }.joined(separator: " · ")
                            if !details.isEmpty { Text(details).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                        }
                        Spacer(minLength: 0)
                        if isShared { Tag(text: "Shared", color: Theme.teal) } else if extra.isActive == false { Tag(text: "Off", color: Theme.muted) }
                        if !isShared { Image(systemName: "pencil").foregroundStyle(Theme.muted) }
                    }
                    .card()
                }
                .buttonStyle(PressableStyle()).disabled(isShared).onAppear { shown = pages }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.immediately).page("Sizes and extras", "Your own, to pick from when you add a dish")
        .bottomBar { PrimaryButton(title: "Add \(kind == "ingredients" ? "an" : "a") \(extraWords[kind]?.0 ?? "")", icon: "plus") { editing = ShopExtra(id: 0, name: "") } }
        .task(id: text) { try? await Task.sleep(for: .milliseconds(350)); if !Task.isCancelled { search = text.trimmingCharacters(in: .whitespaces) } }
        .sheet(item: $editing) { extra in
            NavigationStack { ExtraForm(kind: kind, start: extra) { new in if let at = shown?.items?.firstIndex(where: { $0.id == new.id }) { shown?.items?[at] = new } else { reload += 1 } } }
        }
        .id(reload)
    }
    @State private var reload = 0
    private func fetch(_ page: Int) async throws -> PagedAnswer<ShopExtra> {
        var query = ["page": "\(page)"]
        if !search.isEmpty { query["search"] = search }
        return try await session.api.get("vendor/extras/\(kind)", query)
    }
}

private struct ExtraPicture: View {
    let kind: String
    let extra: ShopExtra
    var new: Data?
    let size: CGFloat
    var body: some View {
        Group {
            if let image = new.flatMap(UIImage.init) { Image(uiImage: image).resizable().scaledToFit() }
            else if let url = extra.imageUrl { RemoteImage(url: url, name: extra.name) }
            else if kind == "drinks" { DrinkPicture(name: extra.name, volume: extra.volume, url: nil).padding(5) } else { Image(Art.food(extra.name)).resizable().scaledToFit().padding(5) }
        }
        .frame(width: size, height: size).background(Theme.tile).clipShape(.rect(cornerRadius: 14)).accessibilityHidden(true)
    }
}

private struct ExtraForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let kind: String
    let start: ShopExtra
    let done: (ShopExtra) -> Void
    @State private var name = ""
    @State private var price = ""
    @State private var volume = ""
    @State private var type = ""
    @State private var isOn = true
    @State private var picture: Data?
    @State private var picked: PhotosPickerItem?
    @State private var problem: String?
    @State private var isBusy = false
    private var hasPrice: Bool { kind == "toppings" || kind == "drinks" }
    var body: some View {
        let words = extraWords[kind] ?? ("", "")
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                if kind != "sizes" {
                    HStack(spacing: 12) {
                        ExtraPicture(kind: kind, extra: ShopExtra(id: start.id, name: name, imageUrl: start.imageUrl, volume: volume), new: picture, size: 84)
                        PhotosPicker(selection: $picked, matching: .images) { PickLabel(title: start.imageUrl == nil && picture == nil ? "Add a picture" : "Change picture") }.buttonStyle(PressableStyle())
                    }
                }
                FormField(title: "Name", prompt: words.1, text: $name)
                if hasPrice { FormField(title: kind == "drinks" ? "Price" : "Usual price", prompt: "50", prefix: "Rs.", text: $price.amount).keyboardType(.decimalPad) }
                if kind == "drinks" { FormField(title: "Volume", prompt: "500 ml", text: $volume); FormField(title: "Kind of drink", prompt: "Soft drink", text: $type) }
                SwitchRow(title: "Can be picked for dishes", note: "Dishes that already have it keep it when you turn this off.", isOn: $isOn).card()
                FormProblem(text: problem)
                PrimaryButton(title: start.id == 0 ? "Add" : "Save", isBusy: isBusy, action: save)
            }
            .padding(16)
        }
        .scrollDismissesKeyboard(.interactively).page(start.id == 0 ? "New \(words.0)" : "Change \(words.0)", isSheet: true)
        .onAppear { name = start.name; price = start.defaultPrice ?? start.price ?? ""; volume = start.volume ?? ""; type = start.drinkType ?? ""; isOn = start.isActive ?? true }
        .onChange(of: picked) { _, item in
            guard let item else { return }
            Task { if let data = try? await item.loadTransferable(type: Data.self), let new = UIImage(data: data)?.clearPicture() { picture = new } else { problem = "This picture could not be opened. Choose another one." }; picked = nil }
        }
    }
    private func save() {
        guard !isBusy else { return }
        let clean = { (text: String) -> Any in let t = text.trimmingCharacters(in: .whitespaces); return t.isEmpty ? NSNull() : t }
        if name.trimmingCharacters(in: .whitespaces).isEmpty { problem = "Enter a name."; return }
        if hasPrice, Double(price) == nil { problem = "Enter the price."; return }
        var body: [String: Any] = ["name": name.trimmingCharacters(in: .whitespaces), "is_active": isOn]
        if kind == "toppings" { body["default_price"] = price }
        if kind == "drinks" { body["price"] = price; body["volume"] = clean(volume); body["drink_type"] = clean(type) }
        isBusy = true
        problem = nil
        Task {
            do { let answer: ShopExtraAnswer = try await session.api.save("vendor/extras/\(kind)" + (start.id == 0 ? "" : "/\(start.id)"), body, pictures: picture.map { ["image": $0] } ?? [:]); dismiss(); done(answer.item) } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}
