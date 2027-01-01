//
//  DishEditScreen.swift
//  Delicacia Partner
//

import PhotosUI
import SwiftUI

/// What the shop typed. A dish saved without its sizes or extras loses them, so all of it is always sent.
struct DishForm: Equatable {
    var title = ""
    var description = ""
    var category: Int?
    var shopCategory: Int?
    var price = ""
    var minutes = "15"
    var isFreeDelivery = false
    var isActive = true
    var sizes: [Int: String] = [:]
    var toppings: [Int: String] = [:]
    var ingredients: Set<Int> = []
    var drinks: Set<Int> = []

    init() {}
    /// The dish as it is, with only what can still be picked: the server refuses the rest.
    init(_ p: ShopProduct, _ c: ProductChoices) {
        let has = { (list: [Int], id: Int?) in id.flatMap { list.contains($0) ? $0 : nil } }
        title = p.title
        description = p.description ?? ""
        category = has(c.categories.map(\.id), p.category?.id)
        shopCategory = has(c.vendorCategories.map(\.id), p.vendorCategoryId)
        price = p.basePrice
        minutes = "\(p.preparationTimeMins)"
        isFreeDelivery = p.isFreeDelivery
        isActive = p.isActive
        let sizeIds = Set(c.sizes.map(\.id)), toppingIds = Set(c.toppings.map(\.id))
        for size in p.sizes ?? [] where sizeIds.contains(size.id) { sizes[size.id] = size.price }
        for topping in p.toppings ?? [] where toppingIds.contains(topping.id) { toppings[topping.id] = topping.price }
        ingredients = Set(p.ingredientIds ?? []).intersection(c.ingredients.map(\.id))
        drinks = Set(p.drinkIds ?? []).intersection(c.drinks.map(\.id))
    }
    /// How many picked extras were switched off since.
    static func lost(_ p: ShopProduct, _ c: ProductChoices) -> Int {
        let form = DishForm(p, c)
        return (p.sizes?.count ?? 0) + (p.toppings?.count ?? 0) + (p.ingredientIds?.count ?? 0) + (p.drinkIds?.count ?? 0) - form.sizes.count - form.toppings.count - form.ingredients.count - form.drinks.count
    }

    var problem: String? {
        if title.trimmingCharacters(in: .whitespaces).isEmpty { return "Enter a name." }
        if category == nil { return "Choose a category." }
        if Double(price) == nil { return "Enter the price." }
        if !(1...240).contains(Int(minutes) ?? 0) { return "Enter a preparation time from 1 to 240 minutes." }
        if (Array(sizes.values) + Array(toppings.values)).contains(where: { Double($0) == nil }) { return "Enter a price for every size and topping you picked." }
        return nil
    }
    var body: [String: Any] {
        let priced = { (list: [Int: String]) in list.sorted { $0.key < $1.key }.map { ["id": $0.key, "price": $0.value] as [String: Any] } }
        let words = description.trimmingCharacters(in: .whitespacesAndNewlines)
        return ["title": title.trimmingCharacters(in: .whitespaces), "description": words.isEmpty ? NSNull() : words, "category_id": category ?? NSNull(), "vendor_category_id": shopCategory ?? NSNull(), "base_price": price,
                "preparation_time_mins": Int(minutes) ?? 0, "is_free_delivery": isFreeDelivery, "is_active": isActive, "sizes": priced(sizes), "toppings": priced(toppings), "ingredient_ids": ingredients.sorted(), "drink_ids": drinks.sorted()]
    }
}

extension String {
    /// Digits and one point, as a price is typed.
    var amount: String {
        let parts = replacingOccurrences(of: ",", with: ".").filter { $0.isNumber || $0 == "." }.split(separator: ".", omittingEmptySubsequences: false)
        guard parts.count > 1 else { return String((parts.first ?? "").prefix(9)) }
        return String((parts[0] + "." + parts.dropFirst().joined().prefix(2)).prefix(9))
    }
}
extension Binding where Value == String {
    /// Keeps what is typed a price.
    var amount: Binding<String> { Binding(get: { wrappedValue }, set: { wrappedValue = $0.amount }) }
}

struct DishEditScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let id: Int?
    @State private var choices: ProductChoices?
    @State private var dish: ShopProduct?
    @State private var form: DishForm?
    @State private var saved: DishForm?
    @State private var picture: Data?
    @State private var picked: PhotosPickerItem?
    @State private var adds: Extra?
    @State private var leaves = false
    @State private var archives = false
    @State private var loadProblem: String?
    @State private var problem: String?
    @State private var isBusy = false
    private var hasChanges: Bool { form != saved || picture != nil }

    var body: some View {
        ScrollView {
            Group {
                if let choices, form != nil { fields(choices) }
                else if let loadProblem { EmptyState(icon: "wifi.exclamationmark", title: "That did not load", text: loadProblem, button: "Try again") { self.loadProblem = nil; Task { await load() } } }
                else { Skeleton() }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .page(id == nil ? "Add a dish" : "Change dish", dish?.title)
        .bottomBar {
            if let form {
                FormProblem(text: problem)
                if let dish, dish.isArchived { PrimaryButton(title: "Bring it back", isBusy: isBusy) { run("\(dish.title) is back in your list.") { let _: ShopProductAnswer = try await session.api.put("vendor/products/\(dish.id)/restore") } } }
                else {
                    PrimaryButton(title: id == nil ? "Add dish" : "Save dish", isBusy: isBusy) {
                        if let missing = form.problem { problem = missing; return }
                        run(id == nil ? "\(form.title) is added." : "Your changes are saved.") { let _: ShopProductAnswer = try await session.api.save(id.map { "vendor/products/\($0)" } ?? "vendor/products", form.body, pictures: picture.map { ["image": $0] } ?? [:]) }
                    }
                    .disabled(!hasChanges)
                }
            }
        }
        .environment(\.leave) { if hasChanges, !isBusy { leaves = true } else { dismiss() } }
        .blocksSwipeBack(hasChanges)
        .task { if form == nil { await load() } }
        .onChange(of: picked) { _, item in
            guard let item else { return }
            Task {
                if let data = try? await item.loadTransferable(type: Data.self), let jpeg = UIImage(data: data)?.squareJPEG(side: 800) { picture = jpeg } else { problem = "This picture could not be opened. Choose another one." }
                picked = nil
            }
        }
        .sheet(item: $adds) { kind in AddExtraForm(kind: kind, add: add).presentationDetents([.medium]) }
        .alert("Leave without saving?", isPresented: $leaves) { Button("Leave", role: .destructive) { dismiss() }; Button("Keep editing", role: .cancel) {} } message: { Text("What you changed here is lost.") }
        .alert("Take \(dish?.title ?? "") away?", isPresented: $archives) {
            Button("Take it away", role: .destructive) { if let dish { run("\(dish.title) is archived.") { let _: ShopProductAnswer = try await session.api.delete("vendor/products/\(dish.id)") } } }
            Button("Keep it", role: .cancel) {}
        } message: { Text("Customers no longer see it. You can bring it back from Archived in your menu.") }
    }

    @ViewBuilder private func fields(_ c: ProductChoices) -> some View {
        let form = Binding(get: { self.form ?? DishForm() }, set: { self.form = $0 })
        let f = form.wrappedValue
        VStack(alignment: .leading, spacing: 14) {
            PhotosPicker(selection: $picked, matching: .images) {
                VStack(spacing: 10) {
                    if let picture, let image = UIImage(data: picture) { Image(uiImage: image).resizable().scaledToFill().frame(width: 150, height: 150).clipShape(.circle) } else { DishPhoto(url: dish?.imageUrl, name: f.title, size: 150) }
                    Label(dish?.imageUrl == nil && picture == nil ? "Add a picture" : "Change picture", systemImage: "camera.fill").font(Theme.font(13, .medium)).foregroundStyle(.white).padding(.horizontal, 14).frame(minHeight: 36).background(.tint, in: .capsule)
                }
                .frame(maxWidth: .infinity)
            }
            .buttonStyle(PressableStyle())
            if let dish, DishForm.lost(dish, c) > 0 {
                VStack(alignment: .leading, spacing: 6) { Fact(icon: "info.circle", text: "Some extras of this dish are switched off now.", color: Theme.amber); Text("They are taken off when you save.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }.frame(maxWidth: .infinity, alignment: .leading).card()
            }
            VStack(alignment: .leading, spacing: 12) {
                FormField(title: "Name", prompt: "Chicken burger", text: form.title)
                HStack(spacing: 10) {
                    FormField(title: "Price", prompt: "350", prefix: "Rs.", text: form.price.amount).keyboardType(.decimalPad)
                    FormField(title: "Ready in (minutes)", prompt: "15", text: Binding(get: { f.minutes }, set: { form.wrappedValue.minutes = String($0.filter(\.isNumber).prefix(3)) })).keyboardType(.numberPad)
                }
                HStack(spacing: 6) { ForEach(["10", "20", "30", "45"], id: \.self) { m in ChipButton(title: "\(m) min", isSoft: f.minutes != m) { form.wrappedValue.minutes = m } } }
                FormField(title: "Description", prompt: "What makes it good", lines: 5, text: form.description)
            }
            .card()
            picks("Category", "Where it shows on the home page.") { ForEach(c.categories) { one in ChipButton(title: one.name, isSoft: f.category != one.id) { form.wrappedValue.category = one.id } } }
            picks("Heading on your page", "Such as Family deals. Leave it off to show the dish under its category.") {
                ForEach(c.vendorCategories) { one in ChipButton(title: one.name, isSoft: f.shopCategory != one.id) { form.wrappedValue.shopCategory = f.shopCategory == one.id ? nil : one.id } }
                ChipButton(title: "New", icon: "plus", isSoft: true) { adds = .heading }
            }
            priced("Sizes", "Pick the sizes you sell and set a price for each. With none, the price above counts.", c.sizes, form.sizes, usual: { _ in f.price }, new: .sizes)
            priced("Toppings", "Paid extras customers can add.", c.toppings, form.toppings, usual: { $0.defaultPrice ?? $0.price ?? "" }, new: .toppings)
            picks("Ingredients", "What the dish is made with. Customers can leave them out.") {
                ForEach(c.ingredients) { one in chip(one.name, f.ingredients.contains(one.id)) { form.wrappedValue.ingredients.formSymmetricDifference([one.id]) } }
                ChipButton(title: "New", icon: "plus", isSoft: true) { adds = .ingredients }
            }
            picks("Drinks", "Drinks customers can add to this dish.") {
                ForEach(c.drinks) { one in chip(one.title + (one.price.map { " · " + Show.money($0) } ?? ""), f.drinks.contains(one.id)) { form.wrappedValue.drinks.formSymmetricDifference([one.id]) } }
                ChipButton(title: "New", icon: "plus", isSoft: true) { adds = .drinks }
            }
            VStack(spacing: 12) {
                SwitchRow(title: "Show on the menu", note: "A hidden dish stays saved.", isOn: form.isActive)
                SwitchRow(title: "Free delivery", isOn: form.isFreeDelivery)
            }
            .card()
            if let dish, !dish.isArchived { SoftButton(title: "Take this dish away", icon: "trash", isRed: true) { archives = true }.disabled(isBusy) }
        }
    }
    private func chip(_ title: String, _ isOn: Bool, _ action: @escaping () -> Void) -> some View { ChipButton(title: title, icon: isOn ? "checkmark" : nil, isSoft: !isOn, action: action).accessibilityAddTraits(isOn ? .isSelected : []) }
    private func picks<Chips: View>(_ title: String, _ note: String, @ViewBuilder _ chips: () -> Chips) -> some View {
        VStack(alignment: .leading, spacing: 10) { Heading(title, note: note); FlowLayout { chips() } }.frame(maxWidth: .infinity, alignment: .leading).card()
    }
    /// Extras with a price of their own, asked for once they are picked.
    private func priced(_ title: String, _ note: String, _ offered: [ShopExtra], _ picked: Binding<[Int: String]>, usual: @escaping (ShopExtra) -> String, new: Extra) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Heading(title, note: note)
            FlowLayout {
                ForEach(offered) { one in chip(one.name, picked.wrappedValue[one.id] != nil) { picked.wrappedValue[one.id] = picked.wrappedValue[one.id] == nil ? usual(one) : nil } }
                ChipButton(title: "New", icon: "plus", isSoft: true) { adds = new }
            }
            ForEach(offered.filter { picked.wrappedValue[$0.id] != nil }) { one in
                HStack {
                    Text(one.name).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink)
                    Spacer()
                    HStack(spacing: 6) {
                        Text("Rs.").foregroundStyle(Theme.muted)
                        TextField("0", text: Binding(get: { picked.wrappedValue[one.id] ?? "" }, set: { picked.wrappedValue[one.id] = $0.amount })).keyboardType(.decimalPad).accessibilityLabel("Price of \(one.name)")
                    }
                    .font(Theme.font(15)).padding(.horizontal, 12).frame(width: 140).frame(minHeight: 44).cardBackground(12)
                }
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading).card()
    }

    private func load() async {
        if choices == nil { choices = session.kept["product-choices"]?.value as? ProductChoices }
        let visit = session.visit
        do {
            if let id, dish == nil { let answer: ShopProductAnswer = try await session.api.get("vendor/products/\(id)"); dish = answer.product }
            let new: ProductChoices = try await session.api.get("vendor/product-choices")
            choices = new
            session.keep("product-choices", new, visit: visit)
            // Filled once, so an answer that comes later never wipes what was typed.
            if form == nil { form = dish.map { DishForm($0, new) } ?? DishForm(); saved = form }
        } catch is CancellationError {} catch { loadProblem = error.localizedDescription }
    }
    private func run(_ notice: String, _ work: @escaping () async throws -> Void) {
        guard !isBusy else { return }
        isBusy = true
        problem = nil
        Task { do { try await work(); session.notice = notice; dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
    }
    /// The new one is picked at once.
    private func add(_ kind: Extra, _ name: String, _ price: String, _ volume: String) async throws {
        if kind == .heading {
            let answer: ShopCategoryAnswer = try await session.api.post("vendor/shop-categories", ["name": name, "is_active": true])
            choices?.vendorCategories.append(answer.category)
            form?.shopCategory = answer.category.id
            return
        }
        var body: [String: Any] = ["name": name, "is_active": true]
        if kind == .toppings { body["default_price"] = price }
        if kind == .drinks { body["price"] = price; if !volume.isEmpty { body["volume"] = volume } }
        let answer: ShopExtraAnswer = try await session.api.post("vendor/extras/\(kind.rawValue)", body)
        switch kind {
        case .sizes: choices?.sizes.append(answer.item); form?.sizes[answer.item.id] = form?.price ?? ""
        case .toppings: choices?.toppings.append(answer.item); form?.toppings[answer.item.id] = price
        case .drinks: choices?.drinks.append(answer.item); form?.drinks.insert(answer.item.id)
        default: choices?.ingredients.append(answer.item); form?.ingredients.insert(answer.item.id)
        }
    }
}

enum Extra: String, Identifiable {
    case heading, sizes, toppings, ingredients, drinks
    var hasPrice: Bool { self == .toppings || self == .drinks }
    var id: String { rawValue }
    var words: (title: String, prompt: String) {
        switch self { case .heading: ("New heading", "Family deals"); case .sizes: ("New size", "Large"); case .toppings: ("New topping", "Extra cheese"); case .ingredients: ("New ingredient", "Onion"); case .drinks: ("New drink", "Cola") }
    }
}

private struct AddExtraForm: View {
    @Environment(\.dismiss) private var dismiss
    let kind: Extra
    let add: (Extra, String, String, String) async throws -> Void
    @State private var name = ""
    @State private var price = ""
    @State private var volume = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        VStack(spacing: 14) {
            ScreenTitle(kind.words.title)
            FormField(title: "Name", prompt: kind.words.prompt, text: $name)
            if kind == .drinks { FormField(title: "Volume", prompt: "500 ml", text: $volume) }
            if kind.hasPrice { FormField(title: kind == .drinks ? "Price" : "Usual price", prompt: "50", prefix: "Rs.", text: $price.amount).keyboardType(.decimalPad) }
            FormProblem(text: problem)
            PrimaryButton(title: "Add", isBusy: isBusy) {
                isBusy = true
                Task { do { try await add(kind, name.trimmingCharacters(in: .whitespaces), price, volume.trimmingCharacters(in: .whitespaces)); dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
            }
            .disabled(isBusy || name.trimmingCharacters(in: .whitespaces).isEmpty || (kind.hasPrice && Double(price) == nil))
        }
        .padding(20).frame(maxHeight: .infinity, alignment: .top).background(Theme.canvas)
    }
}

struct SwitchRow: View {
    let title: String
    var note: String?
    @Binding var isOn: Bool
    var body: some View {
        Toggle(isOn: $isOn) { VStack(alignment: .leading, spacing: 1) { Text(title).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink); if let note { Text(note).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) } } }
    }
}
