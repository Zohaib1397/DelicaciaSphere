//
//  DriverScreens.swift
//  Delicacia Partner
//

import MapKit
import SwiftUI

struct DriverHomeTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var home: DriverHome?
    @State private var hidden: Set<Int> = []
    @State private var problem: String?
    @State private var isBusy = false
    private var offers: [DriverJob] { home.map { $0.isOnline && $0.currentJob == nil ? $0.offers.filter { !hidden.contains($0.id) } : [] } ?? [] }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 18) {
                PartnerTop(name: session.user?.fullName ?? "")
                Loader(key: session.reloadKey, name: "driver", alwaysAsks: true, value: $home, load: load) { content($0) }
            }
            .padding(16).readableWidth()
        }
        .refreshable { await reload() }
        .modifier(KeepFresh(channel: session.user.map { "private-user.\($0.id)" }, isOn: home?.isOnline == true, seconds: 10, reload: reload))
        .modifier(Ringing(ids: offers.filter { $0.missingBalance == nil }.map(\.id)))
    }

    @ViewBuilder private func content(_ home: DriverHome) -> some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack(spacing: 12) {
                IconCircle(icon: "power", color: home.isOnline ? Theme.success : Theme.muted)
                VStack(alignment: .leading) {
                    Text(home.isOnline ? "You are online" : "You are offline").font(Theme.font(.headline)).foregroundStyle(Theme.ink)
                    Text(home.isOnline ? "New jobs show up here by themselves." : home.isSystemDriver ? "Go online to get jobs from shops near you." : "Go online to get jobs from your shop.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                }
                Spacer(minLength: 0)
                Toggle("Online", isOn: Binding(get: { home.isOnline }, set: { on in run { try await session.api.call("PUT", "driver/online", ["is_online": on]) } })).labelsHidden().disabled(isBusy)
            }
            .card()
            FormProblem(text: problem)
            if let job = home.currentJob {
                Heading("Your current job")
                JobCard(job: job) { PrimaryButton(title: "Open job", icon: "location.fill") { nav.push(.job(job.orderNumber)) } }
            } else if !home.isOnline { EmptyState(icon: "takeoutbag.and.cup.and.straw", title: "You are offline", text: "Go online to see delivery jobs.") }
            else if offers.isEmpty { EmptyState(icon: "storefront", title: "Waiting for jobs", text: "New jobs show up here when a shop has an order ready.") }
            else {
                Heading("New jobs")
                ForEach(offers) { offer in
                    JobCard(job: offer) {
                        if let missing = offer.missingBalance { FormProblem(text: "You need \(Show.money(String(format: "%.2f", missing))) more in your wallet to take this job.") }
                        HStack(spacing: 8) {
                            PrimaryButton(title: "Accept", isBusy: isBusy) { run { let _: JobAnswer = try await session.api.post("driver/jobs/\(offer.orderNumber)/accept"); nav.push(.job(offer.orderNumber)) } }.disabled(offer.missingBalance != nil)
                            SoftButton(title: "Not now", isRed: true) { withAnimation { _ = hidden.insert(offer.id) } }
                        }
                    }
                }
            }
        }
    }
    private func load() async throws -> DriverHome { try await session.api.get("driver") }
    private func reload() async { if let new = try? await load() { withAnimation { home = new } } }
    private func run(_ work: @escaping () async throws -> Void) {
        guard !isBusy else { return }
        isBusy = true
        problem = nil
        Task { do { try await work() } catch { problem = error.localizedDescription }; await reload(); isBusy = false }
    }
}

struct IconCircle: View {
    let icon: String
    var color: Color?
    var body: some View {
        Image(systemName: icon).font(.system(size: 16, weight: .semibold)).foregroundStyle(color.map { AnyShapeStyle($0) } ?? AnyShapeStyle(.tint))
            .frame(width: 42, height: 42).background((color.map { AnyShapeStyle($0.opacity(0.10)) } ?? AnyShapeStyle(.tint.opacity(0.10))), in: .circle)
    }
}

/// Collect from the shop, bring to the customer, take the cash.
struct JobCard<Actions: View>: View {
    let job: DriverJob
    @ViewBuilder var actions: () -> Actions
    var body: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                VStack(alignment: .leading) { Text(job.orderNumber).font(Theme.font(.headline)).foregroundStyle(Theme.ink); Text("\(job.itemCount) \(job.itemCount == 1 ? "item" : "items")").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                Spacer(); StatusTag(status: job.status)
            }
            StopRow(icon: "storefront.fill", label: "Collect from", stop: job.shop)
            StopRow(icon: "mappin", label: "Bring to", stop: job.customer)
            if let note = job.note { Fact(icon: "info.circle", text: note) }
            HStack { Text("Collect in cash").font(Theme.font(.footnote)).foregroundStyle(Theme.muted); Spacer(); MoneyText(amount: job.totalPrice, size: 16) }.padding(12).background(.tint.opacity(0.08), in: .rect(cornerRadius: 12))
            actions()
        }
        .card()
    }
}

struct StopRow: View {
    @Environment(\.openURL) private var openURL
    let icon: String
    let label: String
    let stop: DriverJob.Stop
    var hasButtons = false
    var body: some View {
        HStack(spacing: 12) {
            IconCircle(icon: icon)
            VStack(alignment: .leading, spacing: 1) {
                Text(label).font(Theme.font(.caption)).foregroundStyle(Theme.muted)
                Text(stop.name ?? "").font(Theme.font(.headline)).foregroundStyle(Theme.ink)
                if let address = stop.address { Text(address).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
            }
            Spacer(minLength: 0)
            if hasButtons {
                if let phone = stop.call, let url = PhoneNumber.link(phone) { CircleButton(label: "Call \(stop.name ?? "")", icon: "phone") { openURL(url) } }
                if let url = stop.directionsUrl.flatMap(URL.init) { CircleButton(label: "Directions to \(stop.name ?? "")", icon: "location.fill", isSolid: true) { openURL(url) } }
            }
        }
    }
}

struct JobScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let number: String
    @State private var answer: JobAnswer?
    @State private var problem: String?
    @State private var isBusy = false
    @State private var asks = false
    @State private var mayLocate = true
    @State private var locator = Locator()

    var body: some View {
        ScrollView {
            Loader(key: number, name: "job/\(number)", alwaysAsks: true, value: $answer, load: load) { details($0) }.padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).refreshable { await reload() }
        .page("Your job", "Order \(number)") { if let status = answer?.job.status { StatusTag(status: status) } }
        .bottomBar {
            if let job = answer?.job, job.isRunning {
                FormProblem(text: problem)
                if job.status.value == "ready" { PrimaryButton(title: "I have picked it up", icon: "takeoutbag.and.cup.and.straw", isBusy: isBusy) { step("picked-up") } }
                else { PrimaryButton(title: "Confirm order delivered", icon: "checkmark", isBusy: isBusy) { asks = true } }
            }
        }
        .modifier(KeepFresh(channel: "private-order.\(number)", isOn: answer?.job.isRunning ?? true, seconds: 10, reload: reload))
        // The customer sees the driver on the map only while the order is on its way.
        .task(id: answer?.sharesLocation == true) {
            #if DEBUG
            if Demo.isOn { return }
            #endif
            while answer?.sharesLocation == true, !Task.isCancelled {
                if let here = await locator.find() { mayLocate = true; try? await session.api.call("POST", "driver/jobs/\(number)/location", ["latitude": here.latitude, "longitude": here.longitude]) } else { mayLocate = false }
                try? await Task.sleep(for: .seconds(15))
            }
        }
        .alert("Did you collect \(Show.money(answer?.job.totalPrice ?? "0"))?", isPresented: $asks) {
            Button("Yes, delivered") { step("delivered") }
            Button("Not yet", role: .cancel) {}
        } message: { Text("Confirm only after you hand over the order and have the cash. This cannot be undone.") }
    }

    @ViewBuilder private func details(_ answer: JobAnswer) -> some View {
        let job = answer.job, isOnWay = job.status.value == "picked_up"
        VStack(alignment: .leading, spacing: 14) {
            if job.isRunning {
                if job.shop.latitude != nil || job.customer.latitude != nil {
                    Map {
                        if let p = point(job.shop) { Marker(job.shop.name ?? "Shop", systemImage: "storefront", coordinate: p).tint(.orange) }
                        if let p = point(job.customer) { Marker(job.customer.name ?? "Customer", systemImage: "house.fill", coordinate: p).tint(.green) }
                        UserAnnotation()
                    }
                    .frame(height: 230).clipShape(.rect(cornerRadius: 18))
                }
                VStack(spacing: 4) {
                    Motion(name: isOnWay ? "riding" : "orders").frame(width: 100, height: 100)
                    Text(isOnWay ? "Bring it to \(job.customer.name ?? "the customer")" : "Collect it from \(job.shop.name ?? "the shop")").font(Theme.font(17, .semibold)).foregroundStyle(Theme.ink)
                    if answer.sharesLocation { Text(mayLocate ? "The customer can see where you are." : "Allow your location, so the customer can follow you.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                }
                .frame(maxWidth: .infinity).card()
            }
            VStack(spacing: 14) { StopRow(icon: "storefront.fill", label: "Collect from", stop: job.shop, hasButtons: true); Divider(); StopRow(icon: "mappin", label: "Bring to", stop: job.customer, hasButtons: true) }.card()
            if let note = job.note { Fact(icon: "info.circle", text: note).frame(maxWidth: .infinity, alignment: .leading).card() }
            BillRow(title: job.status.value == "delivered" ? "Collected in cash" : "Collect in cash", amount: job.totalPrice, isTotal: true).card()
            ForEach(answer.chats) { chat in SoftButton(title: "Chat with \(chat.title)", icon: "bubble.left.and.bubble.right") { nav.push(.chat(id: chat.id, title: chat.title)) } }
            if job.isRunning { Text("Once you take a job you cannot drop it. If something goes wrong, call the shop or our support team.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
        }
    }
    private func point(_ stop: DriverJob.Stop) -> CLLocationCoordinate2D? { stop.latitude.flatMap { lat in stop.longitude.map { CLLocationCoordinate2D(latitude: lat, longitude: $0) } } }
    private func load() async throws -> JobAnswer { try await session.api.get("driver/jobs/\(number)") }
    private func reload() async { if let new = try? await load() { withAnimation { answer = new } } }
    private func step(_ path: String) {
        guard !isBusy else { return }
        isBusy = true
        problem = nil
        Task { do { let _: JobAnswer = try await session.api.put("driver/jobs/\(number)/\(path)") } catch { problem = error.localizedDescription }; await reload(); isBusy = false }
    }
}

struct JobsTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    var body: some View {
        ScrollView {
            PagedList(name: "jobs", empty: ("takeoutbag.and.cup.and.straw", "No jobs yet", "The orders you deliver show up here."), fetch: { try await session.api.get("driver/jobs", ["page": "\($0)"]) }) { ScreenTitle("My jobs") } row: { (job: DriverJob, _) in
                Button { nav.push(.job(job.orderNumber)) } label: { JobCard(job: job) { Text(Show.when(job.deliveredAt ?? job.createdAt)).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) } }.buttonStyle(PressableStyle())
            }
            .padding(16).readableWidth()
        }
    }
}

struct WalletScreen: View {
    @Environment(AppSession.self) private var session
    @State private var wallet: DriverWallet?
    var body: some View {
        ScrollView {
            PagedList(name: "wallet", empty: ("info.circle", "Nothing here yet", "What you earn and pay shows up here."), fetch: fetch) {
                if let wallet {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Balance").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                        Text(Show.money(wallet.standing.balance)).font(Theme.title(30)).foregroundStyle(Theme.ink)
                        BillRow(title: "Held for your job", amount: wallet.standing.held); BillRow(title: "Free to use", amount: wallet.standing.available)
                        if wallet.needsBalance { Text("Your wallet must cover the cash you collect. Our team can add money to it.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                    }
                    .card()
                }
            } row: { (entry: WalletEntry, _) in WalletRow(entry: entry) }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .page("Wallet").onAppear { if wallet == nil { wallet = session.kept["driver-wallet"]?.value as? DriverWallet } }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<WalletEntry> {
        let visit = session.visit
        let answer: DriverWallet = try await session.api.get("driver/wallet", ["page": "\(page)"])
        wallet = answer
        session.keep("driver-wallet", answer, visit: visit)
        return PagedAnswer(data: answer.data, meta: answer.meta)
    }
}

struct WalletRow: View {
    let entry: WalletEntry
    var body: some View {
        let isOut = entry.amount.hasPrefix("-")
        HStack {
            VStack(alignment: .leading) { Text(entry.label).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink); Text([entry.orderNumber, entry.note, Show.when(entry.createdAt)].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
            Spacer()
            VStack(alignment: .trailing) { Text(isOut ? Show.money(entry.amount) : "+ " + Show.money(entry.amount)).font(Theme.font(15, .semibold)).foregroundStyle(isOut ? Theme.danger : Theme.success); Text(Show.money(entry.balanceAfter)).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
        }
        .card()
    }
}
