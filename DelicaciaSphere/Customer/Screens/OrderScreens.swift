//
//  OrderScreens.swift
//  DelicaciaSphere
//

import MapKit
import SwiftUI

struct OrdersScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var pages = Pages<Order>()
    @State private var filter = "running"
    @State private var problem: String?

    var body: some View {
        ScrollView {
            LazyVStack(spacing: 14) {
                PillPicker(options: [("running", "Running"), ("delivered", "Completed"), ("cancelled", "Cancelled")], selection: $filter)
                if let orders = pages.items {
                    let shown = orders.filter { filter == "running" ? $0.isRunning : $0.status.value == filter }
                    ForEach(shown) { order in OrderRow(order: order) }
                    if pages.hasMore { ProgressView().padding().id(orders.count).onAppear { Task { await load() } } }
                    else if shown.isEmpty { EmptyState(icon: "takeoutbag.and.cup.and.straw", title: "Nothing here yet", text: "Your orders will show up here.") }
                } else if let problem {
                    EmptyState(icon: "wifi.exclamationmark", title: "That did not load", text: problem, button: "Try again") { Task { await load() } }
                } else { Skeleton() }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("My orders")
        .refreshable { await reload() }
        .onAppear { if let old = session.kept["orders"]?.value as? Pages<Order> { pages = old } }
        .task { await reload() }
    }
    private func reload() async {
        let visit = session.visit
        problem = nil
        do {
            try await pages.refresh(fetch)
            session.keep("orders", pages, visit: visit)
        } catch is CancellationError {} catch { problem = error.localizedDescription }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<Order> { try await session.api.get("orders", ["page": "\(page)"]) }
    private func load() async {
        problem = nil
        do { try await pages.loadMore(fetch) } catch is CancellationError {} catch { problem = error.localizedDescription }
    }
}

private struct OrderRow: View {
    @Environment(Navigator.self) private var nav
    let order: Order
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button { nav.push(.order(order.orderNumber)) } label: {
                VStack(alignment: .leading, spacing: 5) {
                    HStack(spacing: 8) {
                        Text(order.shop?.name ?? "Order").font(Theme.font(.headline)).foregroundStyle(Theme.ink).lineLimit(1)
                        Spacer(minLength: 0)
                        StatusTag(status: order.status)
                    }
                    Text(order.itemSummary ?? "").font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(2).multilineTextAlignment(.leading)
                    HStack {
                        MoneyText(amount: order.totalPrice).foregroundStyle(Theme.ink)
                        Spacer()
                        Text(Show.when(order.createdAt)).font(Theme.font(.caption)).foregroundStyle(Theme.muted)
                    }
                    .padding(.top, 2)
                }
                .contentShape(.rect)
            }
            .buttonStyle(.plain)
            if order.isRunning {
                Divider().overlay(Theme.line)
                HStack(spacing: 8) {
                    Fact(icon: order.deliveryType.value == "delivery" ? "scooter" : "bag.fill", text: order.deliveryType.label)
                    Spacer()
                    if order.deliveryType.value == "delivery" { ChipButton(title: "Track", icon: "location.fill", isSoft: true) { nav.push(.track(order.orderNumber)) } }
                    ChipButton(title: "View") { nav.push(.order(order.orderNumber)) }
                }
            } else if order.status.value == "delivered" {
                Rectangle().fill(Theme.line).frame(height: 1)
                HStack(spacing: 8) {
                    Fact(icon: order.deliveryType.value == "delivery" ? "scooter" : "bag", text: order.deliveryType.label)
                    Spacer()
                    ChipButton(title: "View", isSoft: true) { nav.push(.order(order.orderNumber)) }
                    ReorderButton(number: order.orderNumber)
                }
            }
        }
        .card()
    }
}

/// Puts the same dishes in the bucket, for the customer to look over. It never places the order.
struct ReorderButton: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let number: String
    var isWide = false
    @State private var isBusy = false
    var body: some View {
        Group {
            if isWide { PrimaryButton(title: "Reorder", icon: "arrow.clockwise", isBusy: isBusy, action: reorder) }
            else { ChipButton(title: isBusy ? "Adding…" : "Reorder", icon: "arrow.clockwise", action: reorder) }
        }
        .disabled(isBusy).symbolEffect(.rotate, isActive: isBusy)
    }
    private func reorder() {
        isBusy = true
        Task { await session.reorder(number) { nav.show(.bucket, []) }; isBusy = false }
    }
}

struct StatusTag: View {
    let status: ValueLabel
    var body: some View { Tag(text: status.label, color: status.value == "cancelled" ? Theme.danger : status.value == "delivered" ? Theme.success : Theme.amber) }
}

/// Keeps an order fresh: live events when signed in, a timer for guests or when live is off.
private struct OrderRefresh: ViewModifier {
    @Environment(AppSession.self) private var session
    let number: String
    let isRunning: Bool
    let reload: () async -> Void
    func body(content: Content) -> some View {
        content
            .task(id: number) { await session.live.listen("private-order.\(number)") { _ in Task { await reload() } } }
            .task(id: isRunning) {
                let seconds = session.isSignedIn && session.config?.live != nil ? 60 : 15
                while isRunning, !Task.isCancelled {
                    try? await Task.sleep(for: .seconds(seconds))
                    if !Task.isCancelled { await reload() }
                }
            }
    }
}

struct OrderScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @Environment(\.openURL) private var openURL
    let number: String
    @State private var answer: OrderAnswer?
    @State private var asksCancel = false
    @State private var showsReview = false
    @State private var isBusy = false

    var body: some View {
        ScrollView {
            Loader(key: number, name: "order/\(number)", alwaysAsks: true, value: $answer, load: load) { answer in details(answer) }.padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden)
        .page(answer?.order.shop?.name ?? "Your order", "Order \(number)") { if let status = answer?.order.status { StatusTag(status: status) } }
        .refreshable { await reload() }
        .modifier(OrderRefresh(number: number, isRunning: answer?.order.isRunning ?? true, reload: reload))
        .alert("Cancel this order?", isPresented: $asksCancel) {
            Button("Cancel order", role: .destructive) { cancel() }
            Button("Keep it", role: .cancel) {}
        }
        .sheet(isPresented: $showsReview) { ReviewForm(number: number) { await reload() }.presentationDetents([.medium, .large]) }
    }

    @ViewBuilder private func details(_ answer: OrderAnswer) -> some View {
        let order = answer.order
        VStack(alignment: .leading, spacing: 14) {
            if order.isRunning { OrderSteps(order: order).card() }
            if let reason = order.cancelReason { Label(reason, systemImage: "xmark.octagon.fill").font(Theme.font(.subheadline)).foregroundStyle(Theme.danger).card() }
            if order.isRunning, order.deliveryType.value == "delivery" { PrimaryButton(title: "Track your order", icon: "map") { nav.push(.track(number)) } }
            if order.status.value == "delivered" { ReorderButton(number: number, isWide: true) }
            ForEach(answer.chats) { chat in
                SoftButton(title: "Chat with \(chat.title)" + ((chat.unread ?? 0) > 0 ? " (\(chat.unread ?? 0))" : ""), icon: "bubble.left.and.bubble.right") { nav.push(.chat(id: chat.id, title: chat.title)) }
            }
            VStack(alignment: .leading, spacing: 14) {
                Heading("Items")
                ForEach(order.items ?? []) { item in
                    HStack(alignment: .top, spacing: 12) {
                        if item.imageUrl == nil, Art.drink(item.title, volume: nil) != nil {
                            DrinkPicture(name: item.title, volume: nil, url: nil).padding(5).frame(width: 54, height: 54).background(Theme.tile, in: .circle)
                        } else { DishPhoto(url: item.imageUrl, name: item.title, size: 54) }
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(item.quantity) × \(item.title)").font(Theme.font(14.5, .semibold)).foregroundStyle(Theme.ink)
                            if !item.details.isEmpty { Text(item.details).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                            if let note = item.note { Text(note).font(Theme.font(.footnote)).italic().foregroundStyle(Theme.muted) }
                        }
                        Spacer(minLength: 8)
                        MoneyText(amount: item.totalPrice, size: 14).foregroundStyle(Theme.ink)
                    }
                }
            }
            .card()
            VStack(alignment: .leading, spacing: 10) {
                Heading(order.deliveryType.label)
                if let address = order.deliveryAddress { Label(address, systemImage: "mappin.and.ellipse") }
                if let table = order.tableNumber { Label("Table \(table)", systemImage: "table.furniture") }
                if let info = order.additionalInfo { Label(info, systemImage: "text.bubble") }
                Label(Show.when(order.createdAt), systemImage: "calendar")
                if let phone = order.shop?.phoneNumber, let url = PhoneNumber.link(phone) { ChipButton(title: "Call the shop", icon: "phone.fill", isSoft: true) { openURL(url) } }
            }
            .font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).card()
            VStack(spacing: 11) {
                Heading("Bill details")
                if let v = order.subtotal { BillRow(title: "Subtotal", amount: v) }
                if let v = order.offerDiscount, !Show.isZero(v) { BillRow(title: "Offers", amount: v, isMinus: true) }
                if let v = order.promoDiscount, !Show.isZero(v) { BillRow(title: "Promo code", amount: v, isMinus: true) }
                if let v = order.deliveryCost, order.deliveryType.value == "delivery" { BillRow(title: "Delivery", amount: v) }
                if let v = order.incomeTax, !Show.isZero(v) { BillRow(title: "Income tax", amount: v) }
                if let v = order.serviceCharge, !Show.isZero(v) { BillRow(title: "Service charge", amount: v) }
                Divider().overlay(Theme.line)
                BillRow(title: "Total", amount: order.totalPrice, isTotal: true)
            }
            .card()
            if let review = order.review { Heading("Your review"); ReviewRow(review: review) }
            if answer.canReview { PrimaryButton(title: "Rate your order", icon: "star.fill") { showsReview = true } }
            if answer.canCancel { SoftButton(title: "Cancel order", isRed: true) { asksCancel = true }.disabled(isBusy) }
        }
    }

    private func load() async throws -> OrderAnswer { try await session.api.get("orders/\(number)") }
    private func reload() async { if let fresh = try? await load() { withAnimation { answer = fresh } } }
    private func cancel() {
        isBusy = true
        Task {
            do { let _: OrderOnly = try await session.api.put("orders/\(number)/cancel"); session.notice = "Your order is cancelled." } catch { session.show(error) }
            await reload()
            isBusy = false
        }
    }
}

extension PhoneNumber {
    static func link(_ phone: String) -> URL? { URL(string: "tel:" + phone.filter { $0.isNumber || $0 == "+" }) }
}

/// The estimate, what is happening now, and the four round steps of the design.
struct OrderSteps: View {
    let order: Order
    private var steps: [(icon: String, name: String, statuses: [String])] {
        let isDelivery = order.deliveryType.value == "delivery"
        return [("checkmark.seal", "Accepted", ["accepted"]), ("oven", "Preparing", ["preparing"]),
                isDelivery ? ("scooter", "On the way", ["picked_up"]) : ("bell", "Ready", ["ready"]),
                ("shippingbox", isDelivery ? "Delivered" : "Done", ["delivered"])]
    }
    private var reached: Int { ["placed": 0, "accepted": 1, "preparing": 2, "ready": order.deliveryType.value == "delivery" ? 2 : 3, "picked_up": 3, "delivered": 4][order.status.value] ?? 0 }

    var body: some View {
        VStack(spacing: 12) {
            if let drawing = Motion.status(order.status.value) { Motion(name: drawing).frame(width: 112, height: 112) }
            if let mins = order.estimatedDeliveryMins, order.isRunning {
                (Text(order.status.value == "picked_up" ? "Arriving in about " : "Ready in about ") + Text("\(mins) min").foregroundStyle(.tint)).font(Theme.font(17, .semibold)).foregroundStyle(Theme.ink)
            }
            Text(order.timeline?.last?.note ?? order.status.label).font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
            HStack(alignment: .top, spacing: 0) {
                ForEach(Array(steps.enumerated()), id: \.offset) { index, step in
                    let isDone = index < reached
                    VStack(spacing: 5) {
                        Image(systemName: isDone ? "checkmark" : step.icon).font(.system(size: 15, weight: .semibold))
                            .contentTransition(.symbolEffect(.replace)).symbolEffect(.breathe, isActive: order.isRunning && index == reached)
                            .foregroundStyle(isDone ? AnyShapeStyle(.white) : AnyShapeStyle(.tint)).frame(width: 38, height: 38)
                            .background(isDone ? AnyShapeStyle(.tint) : AnyShapeStyle(.tint.opacity(0.10)), in: .circle)
                        Text(step.name).font(Theme.font(10.5, .medium)).foregroundStyle(isDone ? Theme.ink : Theme.muted).lineLimit(1).minimumScaleFactor(0.8)
                    }
                    .frame(width: 60).accessibilityElement(children: .ignore).accessibilityLabel("\(step.name), \(isDone ? "done" : "not yet")")
                    if index < steps.count - 1 { Rectangle().fill(index + 1 < reached ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.line)).frame(height: 2).padding(.top, 18).padding(.horizontal, -8) }
                }
            }
        }
        .frame(maxWidth: .infinity).padding(.vertical, 6)
    }
}

struct TrackScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @Environment(\.openURL) private var openURL
    let number: String
    @State private var answer: OrderAnswer?
    @State private var camera = MapCameraPosition.automatic

    var body: some View {
        Map(position: $camera) {
            if let p = answer?.tracking?.shop { Marker(answer?.order.shop?.name ?? "Shop", systemImage: "storefront", coordinate: point(p)).tint(.orange) }
            if let p = answer?.tracking?.destination { Marker("You", systemImage: "house.fill", coordinate: point(p)).tint(.green) }
            if let p = answer?.tracking?.driver { Marker(answer?.order.driver?.name ?? "Driver", systemImage: "scooter", coordinate: point(p)).tint(.blue) }
        }
        .safeAreaInset(edge: .bottom, spacing: 0) {
            VStack(spacing: 14) {
                if let answer {
                    if let driver = answer.order.driver {
                        HStack {
                            InitialAvatar(name: driver.name)
                            VStack(alignment: .leading) { Text(driver.name).font(Theme.font(.headline)); if let phone = driver.phone { Text(phone).font(Theme.font(.footnote)) } }
                            Spacer()
                            if let chat = answer.chats.first(where: { $0.kind == "driver" }) { CircleButton(label: "Chat with the driver", icon: "ellipsis.message.fill", isSolid: true) { nav.push(.chat(id: chat.id, title: chat.title)) } }
                            if let phone = driver.phone, let url = PhoneNumber.link(phone) { CircleButton(label: "Call the driver", icon: "phone.fill", isSolid: true) { openURL(url) } }
                        }
                    }
                    OrderSteps(order: answer.order)
                    if answer.tracking == nil { Text("The map shows your order once a driver has it.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                } else { ProgressView().frame(minHeight: 120) }
            }
            .padding(18).readableWidth()
            .background {
                // To every edge, also beside a cutout.
                UnevenRoundedRectangle(topLeadingRadius: 28, topTrailingRadius: 28, style: .continuous).fill(.white)
                    .shadow(color: .black.opacity(0.10), radius: 14, y: -4).ignoresSafeArea(edges: [.horizontal, .bottom])
            }
        }
        .page("Track your order", answer?.order.shop?.name)
        .onAppear { if answer == nil { answer = session.kept["order/\(number)"]?.value as? OrderAnswer } }
        .task { await reload(isFirst: answer == nil) }
        .modifier(OrderRefresh(number: number, isRunning: answer?.order.isRunning ?? true) { await reload(isFirst: false) })
    }
    private func point(_ p: Tracking.Point) -> CLLocationCoordinate2D { CLLocationCoordinate2D(latitude: p.latitude, longitude: p.longitude) }
    private func reload(isFirst: Bool) async {
        let visit = session.visit
        do { let fresh: OrderAnswer = try await session.api.get("orders/\(number)"); withAnimation { answer = fresh }; session.keep("order/\(number)", fresh, key: number, visit: visit) } catch { if isFirst { session.show(error) } }
    }
}

private struct ReviewForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let number: String
    let done: () async -> Void
    @State private var rating = 0
    @State private var comment = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        ScrollView {
            VStack(spacing: 18) {
                ScreenTitle("Rate your order")
                Text("Your stars help others choose.").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
                HStack(spacing: 6) {
                    ForEach(1...5, id: \.self) { n in
                        Button { rating = n } label: { Image(systemName: n <= rating ? "star.fill" : "star").font(.system(size: 36)).foregroundStyle(n <= rating ? Theme.star : Theme.line).frame(width: 46, height: 46) }.buttonStyle(PressableStyle(scale: 0.85)).accessibilityLabel("\(n) stars")
                    }
                }
                .sensoryFeedback(.selection, trigger: rating)
                FormField(title: "How was it?", prompt: "Tell others about the food", lines: 6, text: $comment)
                Text("A review cannot be changed later.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                FormProblem(text: problem)
                PrimaryButton(title: "Send review", isBusy: isBusy) {
                    guard rating > 0 else { problem = "Choose how many stars."; return }
                    isBusy = true
                    Task {
                        do {
                            var body: [String: Any] = ["rating": rating]
                            if !comment.isEmpty { body["comment"] = String(comment.prefix(1000)) }
                            try await session.api.call("POST", "orders/\(number)/review", body)
                            await done()
                            dismiss()
                        } catch { problem = error.localizedDescription }
                        isBusy = false
                    }
                }
            }
            .padding(20)
        }
    }
}
