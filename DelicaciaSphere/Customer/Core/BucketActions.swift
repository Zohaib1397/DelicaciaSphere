//
//  BucketActions.swift
//  DelicaciaSphere
//

import SwiftUI

/// A bucket holds one shop. This waits for the customer to say whether to start a new one.
struct PendingAdd: Identifiable {
    let id = UUID()
    let message: String
    let path: String
    let body: [String: Any]
    let done: () -> Void
}

extension AppSession {
    /// Adds a dish or drink. When the bucket has another shop's items, asks first.
    func add(_ path: String, _ body: [String: Any], done: @escaping () -> Void = {}) async {
        do {
            let answer: BucketAnswer = try await api.post(path, body)
            bucket = answer.bucket
            pendingAdd = nil
            done()
        } catch let error as APIError where error.isDifferentShop {
            pendingAdd = PendingAdd(message: error.localizedDescription, path: path, body: body, done: done)
        } catch { show(error) }
    }

    /// Finds what was ordered on the shop's menu of today and puts it in the bucket with the same choices.
    /// A dish the shop no longer offers like that is left out, and the customer is told.
    func reorder(_ number: String, done: @escaping () -> Void) async {
        do {
            let old: OrderAnswer = try await api.get("orders/\(number)")
            guard let slug = old.order.shop?.slug else { notice = "This shop is no longer here."; return }
            let menu: ShopAnswer = try await api.get("shops/\(slug)")
            var adds: [Reorder.Add] = [], missing: [String] = []
            for item in old.order.items ?? [] {
                if let add = Reorder.find(item, in: menu) { adds.append(add) } else { missing.append(item.title) }
            }
            await addAgain(adds, missing: missing, hasAdded: false, done: done)
        } catch { show(error) }
    }

    private func addAgain(_ adds: [Reorder.Add], missing: [String], hasAdded: Bool, done: @escaping () -> Void) async {
        var missing = missing, hasAdded = hasAdded
        for (index, add) in adds.enumerated() {
            do {
                let answer: BucketAnswer = try await api.post(add.path, add.body)
                bucket = answer.bucket
                hasAdded = true
            } catch let error as APIError where error.isDifferentShop {
                let rest = Array(adds.dropFirst(index + 1)), left = missing
                pendingAdd = PendingAdd(message: error.localizedDescription, path: add.path, body: add.body) { [weak self] in
                    Task { await self?.addAgain(rest, missing: left, hasAdded: true, done: done) }
                }
                return
            } catch let error as APIError where error.status == 404 || error.status == 422 { missing.append(add.title) }
            catch { show(error); return }
        }
        if hasAdded { done() }
        if !missing.isEmpty { notice = (hasAdded ? "Not added, because the shop does not offer it like that now: " : "The shop does not offer this now: ") + missing.joined(separator: ", ") }
    }

    func changeBucket(_ work: (API) async throws -> BucketAnswer) async {
        do { bucket = try await work(api).bucket } catch {
            show(error)
            await refreshBucket()
        }
    }
}

struct BucketConflict: ViewModifier {
    @Environment(AppSession.self) private var session
    func body(content: Content) -> some View {
        @Bindable var session = session
        content.alert("Start a new bucket?", isPresented: Binding(get: { session.pendingAdd != nil }, set: { if !$0 { session.pendingAdd = nil } }),
                      presenting: session.pendingAdd) { pending in
            Button("Start new", role: .destructive) {
                var body = pending.body
                body["start_new"] = true
                Task { await session.add(pending.path, body, done: pending.done) }
            }
            Button("Keep my bucket", role: .cancel) {}
        } message: { Text($0.message) }
    }
}

/// An order names its dishes and choices without ids, so they are looked up by name.
enum Reorder {
    struct Add { let title: String; let path: String; let body: [String: Any] }

    static func find(_ item: Order.Item, in menu: ShopAnswer) -> Add? {
        if let dish = menu.sections.lazy.flatMap(\.products).first(where: { same($0.title, item.title) }) {
            var body: [String: Any] = ["quantity": item.quantity]
            if let size = item.sizeName {
                guard let found = dish.sizes.first(where: { same($0.name, size) }) else { return nil }
                body["size_id"] = found.id
            } else if !dish.sizes.isEmpty { return nil }
            guard let toppings = ids((item.toppings ?? []).compactMap(\.name), dish.toppings.map { ($0.id, $0.name) }),
                  let leftOut = ids(item.leftOut ?? [], dish.ingredients.map { ($0.id, $0.name) }) else { return nil }
            if !toppings.isEmpty { body["topping_ids"] = toppings }
            if !leftOut.isEmpty { body["left_out_ingredient_ids"] = leftOut }
            var drinks: [[String: Any]] = []
            for drink in item.drinks ?? [] {
                guard let name = drink.name, let found = dish.drinks.first(where: { isDrink($0, name) }) else { return nil }
                drinks.append(["id": found.id, "quantity": drink.quantity ?? 1])
            }
            if !drinks.isEmpty { body["drinks"] = drinks }
            if let note = item.note, !note.isEmpty { body["note"] = note }
            return Add(title: item.title, path: "bucket/products/\(dish.id)", body: body)
        }
        guard let drink = menu.drinks.first(where: { isDrink($0, item.title) }) else { return nil }
        return Add(title: item.title, path: "bucket/shops/\(menu.shop.slug)/drinks/\(drink.id)", body: ["quantity": item.quantity])
    }

    private static func ids(_ names: [String], _ offered: [(Int, String)]) -> [Int]? {
        let found = names.compactMap { name in offered.first { same($0.1, name) }?.0 }
        return found.count == names.count ? found : nil
    }
    private static func isDrink(_ drink: MenuDrink, _ name: String) -> Bool { same(drink.name, name) || same("\(drink.name) \(drink.volume ?? "")", name) }
    private static func same(_ a: String, _ b: String) -> Bool {
        a.trimmingCharacters(in: .whitespaces).caseInsensitiveCompare(b.trimmingCharacters(in: .whitespaces)) == .orderedSame
    }
}
