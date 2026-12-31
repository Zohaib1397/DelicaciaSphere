//
//  BucketTab.swift
//  DelicaciaSphere
//

import SwiftUI

struct BucketTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var busyLine: Int?
    @State private var showsPlaces = false

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                ScreenTitle("Your bucket")
                if let bucket = session.bucket {
                    if bucket.lines.isEmpty { empty } else { filled(bucket) }
                } else { Skeleton() }
            }
            .padding(16).readableWidth()
        }
        .scrollDismissesKeyboard(.interactively)
        .refreshable { await session.refreshBucket() }
        .task { await session.refreshBucket() }
        .sheet(isPresented: $showsPlaces) { PlacePicker() }
    }

    private var empty: some View {
        VStack(spacing: 12) {
            Image("scene_delivery").resizable().scaledToFit().frame(maxWidth: 300).accessibilityHidden(true)
            Text("Your bucket is empty").font(Theme.font(.title3)).foregroundStyle(Theme.ink)
            Text("Add a dish and it will wait for you here.").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).padding(.bottom, 8)
            PrimaryButton(title: "Find something tasty") { nav.show(.home, []) }
            SoftButton(title: "My orders", icon: "list.clipboard") { nav.push(.orders) }
        }
        .multilineTextAlignment(.center).frame(maxWidth: .infinity)
    }

    @ViewBuilder private func filled(_ bucket: Bucket) -> some View {
        if bucket.orderTypes.count > 1 {
            PillPicker(options: bucket.orderTypes.map { ($0, Show.deliveryType($0)) }, selection: Binding(get: { bucket.deliveryType }, set: choose))
        }
        if bucket.deliveryType == "delivery" { DeliverToRow { showsPlaces = true } }
        VStack(spacing: 0) {
            if let shop = bucket.shop {
                Button { nav.push(.shop(shop.slug)) } label: {
                    HStack(spacing: 8) {
                        Image(systemName: "storefront.fill").foregroundStyle(.tint)
                        Text(shop.name).font(Theme.font(.headline)).foregroundStyle(Theme.ink)
                        Spacer()
                        Text("Add more").font(Theme.font(13, .medium)).foregroundStyle(.tint)
                        Image(systemName: "chevron.right").font(.system(size: 11, weight: .bold)).foregroundStyle(.tint)
                    }
                    .padding(14).contentShape(.rect)
                }
                .buttonStyle(.plain)
            }
            ForEach(bucket.lines) { line in
                Divider().overlay(Theme.line).padding(.horizontal, 14)
                BucketRow(line: line, isBusy: busyLine == line.id) { quantity in change(line, quantity) }
            }
        }
        .cardBackground()
        PromoField(promo: bucket.promo)
        BillDetails(bucket: bucket).card()
        ForEach(bucket.problems, id: \.self) { Label($0, systemImage: "exclamationmark.triangle.fill").font(Theme.font(.footnote)).foregroundStyle(Theme.amber) }
        PrimaryButton(title: "Proceed to payment", icon: "creditcard") { nav.push(.checkout) }.disabled(!bucket.canCheckout)
    }

    private func choose(_ type: String) {
        Task {
            await session.changeBucket { api in try await api.put("bucket/delivery-type", ["delivery_type": type]) }
        }
    }

    private func change(_ line: BucketLine, _ quantity: Int) {
        busyLine = line.id
        Task {
            await session.changeBucket { api in
                quantity < 1 ? try await api.delete("bucket/items/\(line.id)") : try await api.put("bucket/items/\(line.id)", ["quantity": quantity])
            }
            busyLine = nil
        }
    }
}

struct DeliverToRow: View {
    @Environment(AppSession.self) private var session
    let action: () -> Void
    var body: some View {
        Button(action: action) {
            HStack(spacing: 12) {
                Image(systemName: "mappin.and.ellipse").font(.system(size: 17, weight: .semibold)).foregroundStyle(.tint).frame(width: 42, height: 42).background(.tint.opacity(0.10), in: .circle)
                VStack(alignment: .leading, spacing: 1) {
                    Text(session.place.map { "Deliver to \($0.label)" } ?? "Deliver to").font(Theme.font(.caption)).foregroundStyle(Theme.muted)
                    Text(session.place.map { [$0.house, $0.details].filter { !$0.isEmpty }.joined(separator: ", ") } ?? "Choose where to deliver")
                        .font(Theme.font(14.5, .medium)).foregroundStyle(Theme.ink).multilineTextAlignment(.leading).lineLimit(2)
                }
                Spacer(minLength: 0)
                Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(Theme.muted)
            }
            .card().contentShape(.rect)
        }
        .buttonStyle(PressableStyle())
    }
}

private struct BucketRow: View {
    let line: BucketLine
    let isBusy: Bool
    let change: (Int) -> Void
    var body: some View {
        HStack(alignment: .top, spacing: 14) {
            if line.kind == "drink" { DrinkPicture(name: line.title, volume: nil, url: line.imageUrl).padding(6).frame(width: 68, height: 68).background(Theme.tile, in: .circle) }
            else { DishPhoto(url: line.imageUrl, name: line.title, size: 68) }
            VStack(alignment: .leading, spacing: 4) {
                HStack(alignment: .firstTextBaseline) {
                    Text(line.title).font(Theme.font(.headline)).foregroundStyle(Theme.ink)
                    Spacer(minLength: 8)
                    MoneyText(amount: line.total).foregroundStyle(Theme.ink)
                }
                if !line.details.isEmpty { Text(line.details).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                if let note = line.note { Label(note, systemImage: "text.bubble").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                if let problem = line.problem { Text(problem).font(Theme.font(.footnote)).foregroundStyle(Theme.danger) }
                HStack(spacing: 10) {
                    QuantityStepper(quantity: line.quantity, isBusy: isBusy, change: change)
                    if let percent = line.offer?.percent { OfferTag(percent: percent) }
                    Spacer()
                    Button { change(0) } label: { Image(systemName: "trash").font(.system(size: 15, weight: .medium)).foregroundStyle(Theme.danger).frame(width: 38, height: 38).background(Theme.danger.opacity(0.08), in: .circle).contentShape(.circle) }
                        .buttonStyle(PressableStyle(scale: 0.9)).disabled(isBusy).accessibilityLabel("Remove \(line.title)")
                }
                .padding(.top, 4)
            }
        }
        .padding(14)
    }
}

private struct PromoField: View {
    @Environment(AppSession.self) private var session
    let promo: Bucket.Promo?
    @State private var code = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        if let promo {
            HStack {
                Label(promo.code, systemImage: "checkmark.seal.fill").font(Theme.font(.subheadline, .semibold)).foregroundStyle(Theme.success)
                if let problem = promo.problem { Text(problem).font(Theme.font(.caption)).foregroundStyle(Theme.danger) }
                Spacer()
                ChipButton(title: "Remove", isSoft: true) { Task { await session.changeBucket { try await $0.delete("bucket/promo") } } }
            }
            .card(padding: 12)
        } else {
            VStack(spacing: 6) {
                HStack(spacing: 10) {
                    Image(systemName: "tag").foregroundStyle(Theme.muted)
                    TextField("Promo code", text: $code).font(Theme.font(15)).textInputAutocapitalization(.characters).autocorrectionDisabled().onSubmit(apply)
                    ChipButton(title: "Apply", isSoft: code.isEmpty, action: apply).disabled(code.isEmpty || isBusy)
                }
                .padding(.leading, 14).padding(.trailing, 8).frame(minHeight: 54).cardBackground(14)
                FormProblem(text: problem)
            }
        }
    }
    private func apply() {
        isBusy = true
        Task {
            do {
                let answer: BucketAnswer = try await session.api.put("bucket/promo", ["code": code.trimmingCharacters(in: .whitespaces)])
                session.bucket = answer.bucket
                problem = nil
                code = ""
            } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

struct BillRow: View {
    let title: String
    let amount: String
    var isMinus = false
    var isTotal = false
    var isTaken = false
    var body: some View {
        HStack {
            Text(title)
            Spacer()
            if isTotal { MoneyText(amount: amount, size: 18) } else { Text((isMinus || isTaken ? "– " : "") + Show.money(amount)).font(Theme.font(14, .medium)).monospacedDigit().foregroundStyle(isMinus ? Theme.success : Theme.ink) }
        }
        .font(Theme.font(isTotal ? .headline : .subheadline))
        .foregroundStyle(isMinus ? Theme.success : isTotal ? Theme.ink : Theme.muted)
        .accessibilityElement(children: .combine)
    }
}

private struct BillDetails: View {
    let bucket: Bucket
    var body: some View {
        VStack(alignment: .leading, spacing: 13) {
            Heading("Bill details")
            BillRow(title: "Subtotal", amount: bucket.subtotal)
            if !Show.isZero(bucket.offerDiscount) { BillRow(title: "Offers", amount: bucket.offerDiscount, isMinus: true) }
            if !Show.isZero(bucket.discount) { BillRow(title: "Promo code", amount: bucket.discount, isMinus: true) }
            if bucket.deliveryType == "delivery" {
                if bucket.isFreeDelivery { HStack { Text("Delivery"); Spacer(); Text("Free").fontWeight(.semibold).foregroundStyle(Theme.success) }.font(Theme.font(.subheadline)) }
                else { BillRow(title: bucket.isDeliveryEstimate ? "Delivery (estimate)" : "Delivery", amount: bucket.deliveryCost) }
            }
            if !Show.isZero(bucket.incomeTax) { BillRow(title: "Income tax", amount: bucket.incomeTax) }
            if !Show.isZero(bucket.serviceCharge) { BillRow(title: "Service charge", amount: bucket.serviceCharge) }
            Divider().overlay(Theme.line)
            BillRow(title: "Total", amount: bucket.total, isTotal: true)
        }
    }
}
