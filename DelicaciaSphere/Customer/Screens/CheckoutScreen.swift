//
//  CheckoutScreen.swift
//  DelicaciaSphere
//

import SwiftUI

struct CheckoutScreen: View {
    @Environment(AppSession.self) private var session
    @State private var info: CheckoutInfo?
    @State private var showsPlaces = false
    @State private var problem: String?
    @State private var isBusy = false
    @State private var placed: Order?

    var body: some View {
        if let placed { OrderPlaced(order: placed) } else { form }
    }

    private var form: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                Loader(key: session.reloadKey, name: "checkout", alwaysAsks: true, holds: isCurrent, value: $info, load: load) { info in fields(info) }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .page("Complete payment", info?.bucket.shop.map { "Your order from \($0.name)" })
        .modifier(ConfirmBar(info: info, problem: problem, isBusy: isBusy) { if let info { place(info) } })
        .sheet(isPresented: $showsPlaces) { PlacePicker(shopArea: info?.shopArea) }
    }

    /// The kept page is shown again only for the bucket it was made for.
    private func isCurrent(_ info: CheckoutInfo) -> Bool {
        guard let now = session.bucket else { return false }
        return now.total == info.bucket.total && now.itemCount == info.bucket.itemCount && now.deliveryType == info.bucket.deliveryType && now.shop?.id == info.bucket.shop?.id
    }

    @ViewBuilder private func fields(_ info: CheckoutInfo) -> some View {
        let bucket = info.bucket
        @Bindable var draft = session.draft
        Heading("Payment")
        HStack(spacing: 14) {
            Image("cod").resizable().scaledToFit().padding(6).frame(width: 66, height: 54).background(Theme.canvas, in: .rect(cornerRadius: 12))
            VStack(alignment: .leading) {
                Text("Cash on delivery").font(Theme.font(.headline))
                Text("Pay in cash when you get your order.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            }
            Spacer(minLength: 0)
            Image(systemName: "checkmark.circle.fill").font(.system(size: 21)).foregroundStyle(.tint)
        }
        .card().overlay { RoundedRectangle(cornerRadius: 16).stroke(.tint, lineWidth: 1.5) }
        Heading(Show.deliveryType(bucket.deliveryType))
        switch bucket.deliveryType {
        case "delivery":
            DeliverToRow { showsPlaces = true }
            if session.isSignedIn, let place = session.place, place.addressId == nil { Toggle("Save this address for next time", isOn: $draft.savesAddress).font(Theme.font(.subheadline)) }
        case "dine_in": FormField(title: "Table number", prompt: "As written on your table", icon: "table.furniture", text: $draft.table)
        default: Text("Pick it up from \(bucket.shop?.name ?? "the shop") when it is ready.").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted)
        }
        Heading("Your details")
        FormField(title: "Full name", prompt: "Ayesha Khan", icon: "person", text: $draft.name).textContentType(.name)
        FormField(title: "Phone number", prompt: "3XX XXXXXXX", prefix: "+92", text: $draft.phone).keyboardType(.phonePad).textContentType(.telephoneNumber)
        FormField(title: "Anything else?", prompt: "Ring the bell, leave it at the gate…", lines: 4, text: $draft.note)
        ForEach(bucket.problems, id: \.self) { FormProblem(text: $0) }
    }

    private func load() async throws -> CheckoutInfo {
        let answer: CheckoutInfo = try await session.api.get("checkout")
        session.bucket = answer.bucket
        let draft = session.draft
        if draft.name.isEmpty { draft.name = answer.customer?.name ?? "" }
        if draft.phone.isEmpty { draft.phone = String(PhoneNumber.local(answer.customer?.phone ?? "").dropFirst()) }
        return answer
    }

    private func place(_ info: CheckoutInfo) {
        problem = nil
        let draft = session.draft, name = draft.name, phone = draft.phone, table = draft.table, note = draft.note
        var body: [String: Any] = ["delivery_type": info.bucket.deliveryType, "customer_name": name.trimmingCharacters(in: .whitespaces), "customer_phone": PhoneNumber.local(phone)]
        if name.isEmpty || phone.isEmpty { problem = "Enter your name and phone number."; return }
        switch info.bucket.deliveryType {
        case "delivery":
            guard let place = session.place else { problem = "Choose where to deliver."; return }
            if let id = place.addressId {
                body["address_id"] = id
                if let saved = info.addresses.first(where: { $0.id == id }), saved.latitude == nil {
                    guard let lat = place.latitude, let lon = place.longitude else {
                        if info.needsPin { problem = "This address has no place on the map. Edit it and set the pin."; return }
                        break
                    }
                    body["pin"] = ["latitude": lat, "longitude": lon]
                }
            } else {
                body["address"] = place.body
                if session.isSignedIn { body["save_address"] = draft.savesAddress }
            }
        case "dine_in":
            if table.isEmpty { problem = "Enter your table number."; return }
            body["table_number"] = table
        default: break
        }
        if !note.isEmpty { body["additional_info"] = String(note.prefix(500)) }
        isBusy = true
        Task {
            do {
                let answer: OrderOnly = try await session.api.post("checkout", body)
                withAnimation { placed = answer.order }
                draft.table = ""
                draft.note = ""
            } catch { problem = error.localizedDescription }
            await session.refreshBucket()
            isBusy = false
        }
    }
}

/// The total and the button that places the order, always in reach.
private struct ConfirmBar: ViewModifier {
    let info: CheckoutInfo?
    let problem: String?
    let isBusy: Bool
    let confirm: () -> Void
    func body(content: Content) -> some View {
        if let bucket = info?.bucket {
            content.bottomBar {
                FormProblem(text: problem)
                BillRow(title: bucket.isDeliveryEstimate && bucket.deliveryType == "delivery" ? "Total, delivery estimated" : "Total", amount: bucket.total, isTotal: true)
                PrimaryButton(title: "Confirm order", isBusy: isBusy, action: confirm).disabled(!bucket.canCheckout)
            }
        } else { content }
    }
}

private struct OrderPlaced: View {
    @Environment(Navigator.self) private var nav
    let order: Order
    @State private var appeared = false
    var body: some View {
        VStack(spacing: 14) {
            Spacer()
            Motion(name: "success", once: true).frame(width: 230, height: 230)
            Text("Order placed").font(Theme.title(26)).foregroundStyle(Theme.ink)
            Text(order.deliveryType.value == "delivery" ? "Your order will be delivered soon. Inshallah" : "The shop has your order. Inshallah it will be ready soon.")
                .font(Theme.font(.body)).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
            Text("Order \(order.orderNumber)").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            Spacer()
            PrimaryButton(title: "See your order") { nav.show(.bucket, [.order(order.orderNumber)]) }
            SoftButton(title: "Back to home") { nav.show(.bucket, []); nav.show(.home, []) }
        }
        .padding(16).readableWidth(480)
        .background(Theme.canvas.ignoresSafeArea()).toolbar(.hidden, for: .navigationBar)
        .sensoryFeedback(.success, trigger: appeared)
        .onAppear { appeared = true }
    }
}
