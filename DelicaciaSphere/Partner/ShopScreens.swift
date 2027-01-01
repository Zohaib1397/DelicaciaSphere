//
//  ShopScreens.swift
//  Delicacia Partner
//

import Charts
import SwiftUI

struct ShopHomeTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var home: ShopHome?
    @State private var report: SalesReport?
    @State private var rating: RatingSummary?
    @State private var period = "today"

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                PartnerTop(name: home?.shop.name ?? session.user?.fullName ?? "", isOpen: home?.shop.isOpen)
                Loader(key: session.reloadKey, name: "shop-home", alwaysAsks: true, value: $home, load: load) { content($0) }
                if let report { SalesCard(report: report, period: $period) }
                if let rating {
                    Button { nav.push(.shopReviews) } label: {
                        HStack(spacing: 10) {
                            Image(systemName: "star.fill").font(.system(size: 24)).foregroundStyle(Theme.star)
                            Text(rating.average ?? "–").font(Theme.title(24)).foregroundStyle(Theme.ink)
                            Text("\(rating.count) reviews").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                            Spacer(); Text("See all").font(Theme.font(13, .medium)).foregroundStyle(.tint)
                        }
                        .card()
                    }
                    .buttonStyle(PressableStyle())
                }
                if let best = report?.bestSellers, !best.isEmpty {
                    VStack(alignment: .leading, spacing: 10) { Heading("Best sellers"); ForEach(best.prefix(5), id: \.name) { item in HStack { Text(item.name).foregroundStyle(Theme.ink).lineLimit(1); Spacer(); Text("\(item.count) sold").foregroundStyle(Theme.muted) }.font(Theme.font(.subheadline)) } }.card()
                }
            }
            .padding(16).readableWidth()
        }
        .refreshable { await reload(); await loadReport() }
        .task(id: period) { await loadReport() }
        .task { if let answer: ShopReviews = try? await session.api.get("vendor/reviews") { rating = answer.rating } }
        .modifier(KeepFresh(channel: session.user.map { "private-shop.\($0.id)" }, reload: reload))
        .modifier(Ringing(ids: home?.newOrders.map(\.id) ?? []))
    }

    @ViewBuilder private func content(_ home: ShopHome) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            ForEach(warnings(home), id: \.text) { warning in
                Button { if let page = warning.page { nav.push(page) } } label: {
                    HStack(spacing: 10) {
                        Image(systemName: "info.circle.fill").foregroundStyle(warning.isUrgent ? Theme.danger : Theme.amber)
                        Text(warning.text).foregroundStyle(Theme.ink).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                        if warning.page != nil { Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(Theme.muted) }
                    }
                    .font(Theme.font(.subheadline)).padding(14).background((warning.isUrgent ? Theme.danger : Theme.amber).opacity(0.10), in: .rect(cornerRadius: 16))
                }
                .buttonStyle(PressableStyle()).disabled(warning.page == nil)
            }
            if !home.newOrders.isEmpty {
                Heading("New orders", note: "Accept or reject them soon. The customer is waiting.")
                ForEach(home.newOrders) { NewOrderCard(order: $0, done: reload) }
            }
            if let counts = home.orderCounts {
                HStack(spacing: 12) { count("Order requests", counts.pending); count("Running orders", counts.accepted + counts.ready) }
            }
        }
    }
    private func count(_ label: String, _ number: Int) -> some View {
        Button { nav.show(.orders, []) } label: {
            VStack(spacing: 2) { Text(String(format: "%02d", number)).font(Theme.title(36)).foregroundStyle(number > 0 ? Theme.ink : Theme.muted).contentTransition(.numericText()); Text(label).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                .frame(maxWidth: .infinity).card()
        }
        .buttonStyle(PressableStyle())
    }
    /// What keeps the shop from getting orders, the most urgent first.
    private func warnings(_ home: ShopHome) -> [(text: String, isUrgent: Bool, page: Route?)] {
        var list: [(text: String, isUrgent: Bool, page: Route?)] = []
        if let dues = home.dues {
            if dues.isLocked { list.append(("Your shop is locked until you pay \(Show.money(dues.amount)). You can still finish the orders you have.", true, .payments)) }
            else if dues.state == "due" { list.append((dues.hasWaiting == true ? "Your receipt is waiting for approval." : "\(Show.money(dues.amount)) is due" + (dues.payBy.map { " by \(Show.lastDay($0, session.config?.timezone))" } ?? "") + ".", false, .payments)) }
        }
        if home.standing.isOverLimit { list.append(("You owe \(Show.money(home.standing.owes)), so you get no new orders until you pay.", true, .payments)) }
        else if home.standing.isNearLimit { list.append(("You owe \(Show.money(home.standing.owes)), close to your limit.", false, .payments)) }
        if !home.shop.hasLocation { list.append(("Pin your shop on the map, so customers can find you.", false, .shopProfile)) }
        if !home.shop.hasHours { list.append(("Set your opening hours.", false, .shopProfile)) }
        if home.shop.orderTypes.isEmpty, !home.standing.isOverLimit, home.dues?.isLocked != true { list.append(("Your shop takes no orders now. Turn on delivery, pickup or dine-in.", true, .shopDelivery)) }
        if home.shop.missingDrivers != nil { list.append(("Delivery is on, but no driver is available.", false, .shopDelivery)) }
        if home.menu.products == 0 { list.append(("Add your first dish, so customers can order.", false, .dishEdit(nil))) }
        return list
    }
    private func load() async throws -> ShopHome { try await session.api.get("vendor") }
    private func reload() async { if let new = try? await load() { withAnimation { home = new } } }
    private func loadReport() async {
        if report == nil { report = session.kept["report"]?.value as? SalesReport }
        let visit = session.visit
        if let new: SalesReport = try? await session.api.get("vendor/report", ["period": period]) { withAnimation { report = new }; session.keep("report", new, visit: visit) }
    }
}

private struct NewOrderCard: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let order: ShopHome.NewOrder
    let done: () async -> Void
    @State private var problem: String?
    @State private var isBusy = false
    @State private var rejects = false
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button { nav.push(.order(order.orderNumber)) } label: {
                HStack { VStack(alignment: .leading) { Text(order.orderNumber).font(Theme.font(.headline)).foregroundStyle(Theme.ink); Text(order.type).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }; Spacer(); MoneyText(amount: order.totalPrice, size: 17).foregroundStyle(Theme.ink) }.contentShape(.rect)
            }
            .buttonStyle(.plain)
            FormProblem(text: problem)
            HStack(spacing: 8) {
                PrimaryButton(title: "Approve", isBusy: isBusy) {
                    guard !isBusy else { return }
                    isBusy = true
                    Task { do { try await session.api.call("PUT", "vendor/orders/\(order.orderNumber)/status", ["step": "accept"]) } catch { problem = error.localizedDescription }; await done(); isBusy = false }
                }
                SoftButton(title: "Reject", isRed: true) { rejects = true }.disabled(isBusy)
            }
        }
        .card().sheet(isPresented: $rejects) { RejectForm(number: order.orderNumber, done: done).presentationDetents([.medium]) }
    }
}

private struct RejectForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let number: String
    let done: () async -> Void
    @State private var reason = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        VStack(spacing: 14) {
            ScreenTitle("Reject this order?")
            FormField(title: "Reason (the customer will see this)", prompt: "Sorry, we have run out of chicken", lines: 3, text: $reason)
            FormProblem(text: problem)
            SoftButton(title: "Reject order", isRed: true) {
                guard !reason.trimmingCharacters(in: .whitespaces).isEmpty else { problem = "Write a reason."; return }
                isBusy = true
                Task { do { try await session.api.call("PUT", "vendor/orders/\(number)/reject", ["reason": reason]); await done(); dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
            }
            .disabled(isBusy)
            Button("Keep the order") { dismiss() }
        }
        .padding(20).frame(maxHeight: .infinity, alignment: .top).background(Theme.canvas)
    }
}

private struct SalesCard: View {
    let report: SalesReport
    @Binding var period: String
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading) {
                    Text("Total sales").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                    Text(Show.money(String(format: "%.2f", report.totals.sales))).font(Theme.title(26)).foregroundStyle(Theme.ink)
                    Text("\(report.period.previousLabel): \(Show.money(String(format: "%.2f", report.previous.sales)))").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                }
                Spacer()
                VStack(alignment: .trailing) { Text("\(report.totals.orders)").font(Theme.font(.headline)).foregroundStyle(Theme.ink); Text("orders").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
            }
            ScrollView(.horizontal) { HStack(spacing: 8) { ForEach(report.periods.filter { $0.value != "custom" }, id: \.value) { p in ChipButton(title: p.label, isSoft: p.value != period) { period = p.value } } } }.scrollIndicators(.hidden)
            Chart(Array(report.series.enumerated()), id: \.offset) { index, point in
                AreaMark(x: .value("Time", index), y: .value("Sales", point.sales)).foregroundStyle(LinearGradient(colors: [.accentColor.opacity(0.22), .clear], startPoint: .top, endPoint: .bottom)).interpolationMethod(.monotone)
                LineMark(x: .value("Time", index), y: .value("Sales", point.sales)).lineStyle(StrokeStyle(lineWidth: 2.5, lineCap: .round)).interpolationMethod(.monotone)
            }
            .foregroundStyle(.tint).chartYAxis(.hidden)
            .chartXAxis { AxisMarks(values: .automatic(desiredCount: 6)) { mark in AxisValueLabel { if let i = mark.as(Int.self), report.series.indices.contains(i) { Text(report.series[i].shortLabel).font(Theme.font(10)) } } } }
            .frame(height: 150)
        }
        .card()
    }
}

struct OrdersTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var tab = "pending"
    @State private var counts = OrderCounts()
    var body: some View {
        ScrollView {
            PagedList(name: "shop-orders/\(tab)", empty: ("takeoutbag.and.cup.and.straw", "Nothing here", tab == "pending" ? "New orders show up here by themselves." : "No orders in this list."), fetch: fetch, channel: session.user.map { "private-shop.\($0.id)" }) {
                ScreenTitle("Orders")
                ScrollView(.horizontal) {
                    HStack(spacing: 8) {
                        ForEach([("pending", "New", counts.pending), ("accepted", "Accepted", counts.accepted), ("ready", "Ready", counts.ready), ("history", "Completed", 0), ("cancelled", "Cancelled", 0)], id: \.0) { value, label, count in
                            ChipButton(title: count > 0 ? "\(label) (\(count))" : label, isSoft: tab != value) { tab = value }
                        }
                    }
                }
                .scrollIndicators(.hidden)
            } row: { (order: ShopOrder, _) in
                Button { nav.push(.order(order.orderNumber)) } label: {
                    VStack(alignment: .leading, spacing: 6) {
                        HStack { Text(order.customerName ?? order.orderNumber).font(Theme.font(.headline)).foregroundStyle(Theme.ink).lineLimit(1); Spacer(); StatusTag(status: order.status) }
                        Text(order.itemSummary ?? "").font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(2).multilineTextAlignment(.leading)
                        HStack { MoneyText(amount: order.totalPrice).foregroundStyle(Theme.ink); Spacer(); Text("\(order.deliveryType.label) · \(Show.when(order.createdAt))").font(Theme.font(.caption)).foregroundStyle(Theme.muted) }
                        if order.isDriverLate == true { Fact(icon: "exclamationmark.triangle.fill", text: "No driver has taken it yet", color: Theme.danger) }
                    }
                    .card()
                }
                .buttonStyle(PressableStyle())
            }
            .padding(16).readableWidth()
        }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<ShopOrder> {
        let answer: ShopOrders = try await session.api.get("vendor/orders", ["tab": tab, "page": "\(page)"])
        counts = answer.counts
        return PagedAnswer(data: answer.data, meta: answer.meta)
    }
}

struct ShopOrderScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @Environment(\.openURL) private var openURL
    let number: String
    @State private var answer: ShopOrderAnswer?
    @State private var problem: String?
    @State private var isBusy = false
    @State private var rejects = false
    @State private var assigns = false
    @State private var receipt = false
    @State private var finishes: String?

    var body: some View {
        ScrollView {
            Loader(key: number, name: "shop-order/\(number)", alwaysAsks: true, value: $answer, load: load) { details($0) }.padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).refreshable { await reload() }
        .page("Order", number) { if let status = answer?.order.status { StatusTag(status: status) } }
        .bottomBar { if let answer, !answer.actions.isEmpty { steps(answer) } }
        .modifier(KeepFresh(channel: "private-order.\(number)", isOn: answer?.actions.isEmpty == false, reload: reload))
        .sheet(isPresented: $receipt) { NavigationStack { ReceiptView(path: "vendor/orders/\(number)/receipt", title: "Receipt \(number)", printName: "receipt-\(number)") } }
        .sheet(isPresented: $rejects) { RejectForm(number: number, done: reload).presentationDetents([.medium]) }
        .alert("Has the customer paid \(Show.money(answer?.order.totalPrice ?? "0"))?", isPresented: Binding(get: { finishes != nil }, set: { if !$0 { finishes = nil } }), presenting: finishes) { name in
            Button("Yes, paid") { step(name) }
            Button("Not yet", role: .cancel) {}
        } message: { _ in Text("This closes the order and records the cash as paid. It cannot be undone.") }
        .confirmationDialog("Choose a driver", isPresented: $assigns, titleVisibility: .visible) {
            ForEach(answer?.drivers ?? []) { d in Button(d.name + (d.isOnline ? " · online" : " · offline") + (d.hasJob ? " · on a job" : "")) { run { try await session.api.call("PUT", "vendor/orders/\(number)/driver", ["driver_id": d.id]) } } }
        } message: { if answer?.drivers.isEmpty != false { Text("No approved drivers can take this order yet.") } }
    }

    /// The server lists the steps possible now; the app only names them.
    @ViewBuilder private func steps(_ answer: ShopOrderAnswer) -> some View {
        let order = answer.order, can = Set(answer.actions), kind = order.deliveryType.value, isSelf = order.isSelfDelivery == true
        FormProblem(text: problem)
        if can.contains("accept") { PrimaryButton(title: "Accept order", icon: "checkmark", isBusy: isBusy) { step("accept") } }
        if can.contains("prepare") { PrimaryButton(title: "Start preparing", icon: "flame", isBusy: isBusy) { step("prepare") } }
        if can.contains("ready") { PrimaryButton(title: kind == "delivery" ? (isSelf ? "Food is ready" : "Ready for the driver") : kind == "dine_in" ? "Mark served" : "Ready to collect", isBusy: isBusy) { step("ready") } }
        if can.contains("complete") { PrimaryButton(title: kind == "dine_in" ? "Mark completed" : "Mark collected", isBusy: isBusy) { finishes = "complete" } }
        if can.contains("hand_over") { PrimaryButton(title: "Delivered", isBusy: isBusy) { finishes = "hand_over" } }
        if can.contains("set_off") {
            if isSelf { PrimaryButton(title: "Out for delivery", icon: "scooter", isBusy: isBusy) { step("set_off") } } else { SoftButton(title: "No driver free? Deliver it yourself") { step("set_off") }.disabled(isBusy) }
        }
        if can.contains("assign") { SoftButton(title: order.driver == nil ? "Choose a driver" : "Change driver", icon: "scooter") { assigns = true } }
        if can.contains("reject") { SoftButton(title: "Reject order", isRed: true) { rejects = true }.disabled(isBusy) }
    }

    @ViewBuilder private func details(_ answer: ShopOrderAnswer) -> some View {
        let order = answer.order
        VStack(alignment: .leading, spacing: 14) {
            if order.needsDriver == true, order.status.value == "ready" {
                Text(order.isDriverLate == true ? "No driver has taken this job yet, and the customer is waiting." : "Waiting for a driver to take this job.").font(Theme.font(.subheadline)).foregroundStyle(order.isDriverLate == true ? Theme.danger : Theme.muted).frame(maxWidth: .infinity, alignment: .leading).card()
            }
            if let reason = order.cancelReason { FormProblem(text: reason).card() }
            VStack(alignment: .leading, spacing: 14) {
                Heading("Items")
                ForEach(order.items ?? []) { item in
                    HStack(alignment: .top, spacing: 12) {
                        DishPhoto(url: item.imageUrl, name: item.title, size: 54)
                        VStack(alignment: .leading, spacing: 2) {
                            Text("\(item.quantity) × \(item.title)").font(Theme.font(14.5, .semibold)).foregroundStyle(Theme.ink)
                            if !item.details.isEmpty { Text(item.details).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                            if let note = item.note { Fact(icon: "text.bubble", text: note) }
                        }
                        Spacer(minLength: 8); MoneyText(amount: item.totalPrice, size: 14).foregroundStyle(Theme.ink)
                    }
                }
            }
            .card()
            VStack(alignment: .leading, spacing: 10) {
                Heading(order.deliveryType.label)
                if let name = order.customerName { line("person", name) }
                if let address = order.deliveryAddress { line("mappin.and.ellipse", address) }
                if let table = order.tableNumber { line("table.furniture", "Table \(table)") }
                if let info = order.additionalInfo { line("text.bubble", info) }
                line("calendar", Show.when(order.createdAt))
                if let driver = order.driver { line("scooter", "Driver: \(driver.name)") }
                HStack(spacing: 8) {
                    if let url = order.customerPhone.flatMap(PhoneNumber.link) { ChipButton(title: "Call customer", icon: "phone.fill", isSoft: true) { openURL(url) } }
                    if let url = order.driver?.phone.flatMap(PhoneNumber.link) { ChipButton(title: "Call driver", icon: "phone.fill", isSoft: true) { openURL(url) } }
                }
            }
            .frame(maxWidth: .infinity, alignment: .leading).card()
            SoftButton(title: "Receipt", icon: "doc.text") { receipt = true }
            ForEach(answer.chats) { chat in SoftButton(title: "Chat with \(chat.title)", icon: "bubble.left.and.bubble.right") { nav.push(.chat(id: chat.id, title: chat.title)) } }
            VStack(alignment: .leading, spacing: 10) {
                Heading("Customer pays")
                if let v = order.subtotal { BillRow(title: "Subtotal", amount: v) }
                if let v = order.offerDiscount, !Show.isZero(v) { BillRow(title: "Offers", amount: v, isMinus: true) }
                if let v = order.promoDiscount, !Show.isZero(v) { BillRow(title: "Promo code", amount: v, isMinus: true) }
                if let v = order.deliveryCost, !Show.isZero(v) { BillRow(title: "Delivery", amount: v) }
                if let v = order.incomeTax, !Show.isZero(v) { BillRow(title: "Income tax", amount: v) }
                if let v = order.serviceCharge, !Show.isZero(v) { BillRow(title: "Service charge", amount: v) }
                Divider(); BillRow(title: "Total", amount: order.totalPrice, isTotal: true)
            }
            .card()
            if let split = answer.split {
                VStack(alignment: .leading, spacing: 10) {
                    Heading("Your shop", note: split.isFinal ? nil : "Final once the order is completed")
                    BillRow(title: "Commission" + (split.shop.commissionPercent.map { " (\($0)%)" } ?? ""), amount: split.shop.commission, isTaken: true)
                    Divider(); BillRow(title: "You keep", amount: split.shop.keeps, isTotal: true)
                }
                .card()
            }
        }
    }
    private func line(_ icon: String, _ text: String) -> some View {
        HStack(alignment: .top, spacing: 8) { Image(systemName: icon).foregroundStyle(.tint).frame(width: 20); Text(text).foregroundStyle(Theme.muted) }.font(Theme.font(.subheadline))
    }
    private func load() async throws -> ShopOrderAnswer { try await session.api.get("vendor/orders/\(number)") }
    private func reload() async { if let new = try? await load() { withAnimation { answer = new } } }
    private func step(_ name: String) { run { try await session.api.call("PUT", "vendor/orders/\(number)/status", ["step": name]) } }
    private func run(_ work: @escaping () async throws -> Void) {
        guard !isBusy else { return }
        isBusy = true
        problem = nil
        Task { do { try await work() } catch { problem = error.localizedDescription }; await reload(); isBusy = false }
    }
}

struct MenuTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var filter = ""
    @State private var text = ""
    @State private var search = ""
    @State private var busy: Int?
    var body: some View {
        ScrollView {
            PagedList(name: "menu/\(filter)/\(search)", empty: ("magnifyingglass", "No dishes here", "Try another word or list."), fetch: fetch) {
                ScreenTitle("Your menu items")
                PrimaryButton(title: "Add a dish", icon: "plus") { nav.push(.dishEdit(nil)) }
                HStack(spacing: 8) { ChipButton(title: "Offers", icon: "tag.fill", isSoft: true) { nav.push(.offers) }; ChipButton(title: "Sizes and extras", icon: "slider.horizontal.3", isSoft: true) { nav.push(.extras) } }
                FormField(title: "Search", prompt: "Search your dishes", icon: "magnifyingglass", text: $text).autocorrectionDisabled()
                PillPicker(options: [("", "All"), ("active", "On menu"), ("hidden", "Hidden"), ("archived", "Archived")], selection: $filter)
            } row: { (product: ShopProduct, pages) in
                HStack(spacing: 12) {
                    Button { nav.push(.dishEdit(product.id)) } label: { HStack(spacing: 12) {
                    DishPhoto(url: product.imageUrl, name: product.title, size: 60).opacity(product.isActive ? 1 : 0.5)
                    VStack(alignment: .leading, spacing: 2) {
                        Text(product.title).font(Theme.font(.headline)).foregroundStyle(Theme.ink).lineLimit(1)
                        Text([product.category?.name, "\(product.preparationTimeMins) min"].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(1)
                        HStack(spacing: 4) { if (product.sizesCount ?? 0) > 0 { Text("From").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }; MoneyText(amount: product.basePrice, size: 14).foregroundStyle(Theme.ink) }
                    }
                    Spacer(minLength: 0)
                    }.contentShape(.rect) }.buttonStyle(.plain).accessibilityLabel("Change \(product.title)")
                    if !product.isArchived { Toggle("\(product.title) on the menu", isOn: Binding(get: { product.isActive }, set: { show(product, $0, pages) })).labelsHidden().disabled(busy == product.id) }
                }
                .card()
            }
            .padding(16).readableWidth()
        }
        .scrollDismissesKeyboard(.immediately)
        .task(id: text) { try? await Task.sleep(for: .milliseconds(350)); if !Task.isCancelled { search = text.trimmingCharacters(in: .whitespaces) } }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<ShopProduct> {
        var query = ["page": "\(page)"]
        if !filter.isEmpty { query["status"] = filter }
        if !search.isEmpty { query["search"] = search }
        return try await session.api.get("vendor/products", query)
    }
    private func show(_ product: ShopProduct, _ isOn: Bool, _ pages: Pages<ShopProduct>) {
        busy = product.id
        Task {
            do { let answer: ShopProductAnswer = try await session.api.put("vendor/products/\(product.id)/status", ["is_active": isOn]); if let at = pages.items?.firstIndex(where: { $0.id == product.id }) { pages.items?[at].isActive = answer.product.isActive } } catch { session.show(error) }
            busy = nil
        }
    }
}

struct ShopReviewsScreen: View {
    @Environment(AppSession.self) private var session
    @State private var show = "all"
    @State private var rating: RatingSummary?
    @State private var answering: ShopReview?
    @State private var answered: Pages<ShopReview>?
    var body: some View {
        ScrollView {
            PagedList(name: "shop-reviews/\(show)", empty: ("star", "No reviews here", "What customers say about your food shows up here."), fetch: fetch) {
                if let rating { RatingBars(rating: rating).card() }
                PillPicker(options: [("all", "All"), ("unanswered", "Not answered"), ("low", "Low")], selection: $show)
            } row: { (review: ShopReview, pages) in
                VStack(alignment: .leading, spacing: 8) {
                    ReviewRow(review: Review(id: review.id, customerName: review.customerName ?? "Customer", rating: review.rating, comment: review.comment, reply: review.reply, createdAt: review.createdAt))
                    ChipButton(title: review.reply == nil ? "Reply" : "Change reply", isSoft: true) { answered = pages; answering = review }
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .page("Reviews")
        .sheet(item: $answering) { review in ReplyForm(review: review) { new in if let at = answered?.items?.firstIndex(where: { $0.id == new.id }) { answered?.items?[at] = new } }.presentationDetents([.medium]) }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<ShopReview> {
        let answer: ShopReviews = try await session.api.get("vendor/reviews", ["show": show, "page": "\(page)"])
        rating = answer.rating
        return PagedAnswer(data: answer.data, meta: answer.meta)
    }
}

private struct ReplyForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let review: ShopReview
    let done: (ShopReview) -> Void
    @State private var reply = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        VStack(spacing: 14) {
            ScreenTitle("Your reply")
            Text("To \(review.customerName ?? "the customer")").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
            FormField(title: "Everyone can read it", prompt: "Thank you for your order", lines: 4, text: $reply)
            FormProblem(text: problem)
            PrimaryButton(title: "Send", isBusy: isBusy) {
                isBusy = true
                Task { do { let answer: ShopReviewAnswer = try await session.api.put("vendor/reviews/\(review.id)/reply", ["reply": reply]); done(answer.review); dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
            }
            .disabled(isBusy || reply.trimmingCharacters(in: .whitespaces).isEmpty)
        }
        .padding(20).frame(maxHeight: .infinity, alignment: .top).background(Theme.canvas).onAppear { reply = review.reply ?? "" }
    }
}
