//
//  MoneyScreens.swift
//  Delicacia Partner
//
//  The shop's own drivers, what it pays the platform, and its statements.
//

import PDFKit
import PhotosUI
import SwiftUI

/// Said after a lost connection, when the server may have counted it already. The lists are loaded again first.
private let checkFirst = "The connection was lost, so this may have been saved already. Look at the list below before you send it again."
private func isLost(_ error: Error) -> Bool { (error as? APIError)?.status == 0 || error is CancellationError }
private func plain(_ money: String) -> String { money.hasPrefix("-") ? String(money.dropFirst()) : money }

// MARK: Own drivers

struct OwnDriversScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @Environment(\.openURL) private var openURL
    @State private var answer: OwnDrivers?
    @State private var adds = false
    @State private var turnsOff: OwnDriver?
    @State private var collects: OwnDriver?
    @State private var problem: String?
    @State private var isBusy = false

    var body: some View {
        ScrollView {
            Loader(key: 0, name: "own-drivers", alwaysAsks: true, value: $answer, load: load) { content($0) }.padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("My drivers", "They deliver only your shop's orders").refreshable { await reload() }
        .bottomBar { if answer?.isAllowed == true { PrimaryButton(title: "Add a driver", icon: "plus") { adds = true } } }
        .sheet(isPresented: $adds) { NavigationStack { AddDriverForm { answer = $0; session.notice = "We emailed them a link to set their password. An admin approves them first." } } }
        .sheet(item: $collects) { driver in
            CollectCashForm(driver: driver) { amount in
                do { answer = try await session.api.post("vendor/drivers/\(driver.id)/cash", ["amount": amount]); session.notice = "\(Show.money(amount)) from \(driver.name) is recorded." }
                catch { guard isLost(error) else { throw error }; await reload(); problem = checkFirst }
            }
            .presentationDetents([.medium])
        }
        .alert("Turn off \(turnsOff?.name ?? "")?", isPresented: Binding(get: { turnsOff != nil }, set: { if !$0 { turnsOff = nil } }), presenting: turnsOff) { driver in
            Button("Turn off", role: .destructive) { turn(driver, false) }
            Button("Keep them on", role: .cancel) {}
        } message: { _ in Text("They are logged out and get no new jobs. You can turn them on again later.") }
    }

    @ViewBuilder private func content(_ answer: OwnDrivers) -> some View {
        VStack(alignment: .leading, spacing: 14) {
            if !answer.isAllowed { NoticeCard(text: "Shops' own drivers are turned off by the admin, so these drivers cannot take jobs right now.") }
            else if !answer.isUsingOwnDrivers { NoticeCard(text: "Your shop does not use its own drivers yet, so they get no jobs. Turn them on in Orders and delivery.") { nav.push(.shopDelivery) } }
            FormProblem(text: problem)
            if answer.drivers.isEmpty { EmptyState(icon: "person.2", title: "No drivers yet", text: "Drivers you add show up here.") }
            ForEach(answer.drivers) { driver in
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 12) {
                        InitialAvatar(name: driver.name)
                        VStack(alignment: .leading) { Text(driver.name).font(Theme.font(.headline)).foregroundStyle(Theme.ink); Text([driver.phoneNumber, driver.vehicle].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                        Spacer(minLength: 0)
                        Toggle("\(driver.name) is turned on", isOn: Binding(get: { driver.isActive }, set: { if $0 { turn(driver, true) } else { turnsOff = driver } })).labelsHidden().disabled(isBusy)
                    }
                    HStack(spacing: 6) {
                        Tag(text: driver.status == "approved" ? "Approved" : driver.status == "rejected" ? "Not approved" : "Waiting for approval", color: driver.status == "approved" ? Theme.success : driver.status == "rejected" ? Theme.danger : Theme.amber)
                        if !driver.isActive { Tag(text: "Turned off", color: Theme.danger) } else if driver.status == "approved" { Tag(text: driver.isOnline ? "Online" : "Offline", color: driver.isOnline ? Theme.teal : Theme.muted) }
                        Spacer(minLength: 0)
                        if let url = driver.phoneNumber.flatMap(PhoneNumber.link) { ChipButton(title: "Call", icon: "phone.fill", isSoft: true) { openURL(url) } }
                    }
                    if let reason = driver.rejectionReason { FormProblem(text: reason) }
                    if !Show.isZero(driver.cash) {
                        HStack { VStack(alignment: .leading) { Text("Has your cash").font(Theme.font(.footnote)).foregroundStyle(Theme.muted); MoneyText(amount: driver.cash, size: 16).foregroundStyle(Theme.ink) }; Spacer(); ChipButton(title: "Collect cash") { collects = driver }.disabled(isBusy) }
                            .padding(12).background(.tint.opacity(0.08), in: .rect(cornerRadius: 12))
                    }
                }
                .card()
            }
        }
    }
    private func load() async throws -> OwnDrivers { try await session.api.get("vendor/drivers") }
    private func reload() async { if let new = try? await load() { withAnimation { answer = new } } }
    private func turn(_ driver: OwnDriver, _ isOn: Bool) {
        isBusy = true
        problem = nil
        Task { do { answer = try await session.api.put("vendor/drivers/\(driver.id)/status", ["is_active": isOn]) } catch { problem = error.localizedDescription }; isBusy = false }
    }
}

private struct NoticeCard: View {
    let text: String
    var action: (() -> Void)?
    var body: some View {
        Button { action?() } label: {
            HStack(spacing: 10) {
                Image(systemName: "info.circle.fill").foregroundStyle(Theme.amber)
                Text(text).foregroundStyle(Theme.ink).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading)
                if action != nil { Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(Theme.muted) }
            }
            .font(Theme.font(.subheadline)).padding(14).background(Theme.amber.opacity(0.10), in: .rect(cornerRadius: 16))
        }
        .buttonStyle(PressableStyle()).disabled(action == nil)
    }
}

private struct CollectCashForm: View {
    @Environment(\.dismiss) private var dismiss
    let driver: OwnDriver
    let save: (String) async throws -> Void
    @State private var amount = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        VStack(spacing: 14) {
            ScreenTitle("Collect cash")
            Text("\(driver.name) has \(Show.money(driver.cash)) of your cash. What you got is taken off it.").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
            FormField(title: "Amount you got", prefix: "Rs.", text: $amount.amount).keyboardType(.decimalPad)
            FormProblem(text: problem)
            PrimaryButton(title: "Yes, I have \(Show.money(amount.isEmpty ? "0" : amount))", isBusy: isBusy) {
                guard !isBusy else { return }
                isBusy = true
                Task { do { try await save(amount); dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
            }
            .disabled(isBusy || (Double(amount) ?? 0) <= 0)
            Button("Not yet") { dismiss() }
        }
        .padding(20).frame(maxHeight: .infinity, alignment: .top).background(Theme.canvas).interactiveDismissDisabled(isBusy).onAppear { amount = driver.cash }
    }
}

private struct AddDriverForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    let added: (OwnDrivers) -> Void
    @State private var name = ""
    @State private var email = ""
    @State private var phone = ""
    @State private var vehicle = "bike"
    @State private var plate = ""
    @State private var licence = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 12) {
                FormField(title: "Full name", prompt: "Hassaan Awan", icon: "person", text: $name)
                FormField(title: "Email address", prompt: "driver@example.com", icon: "envelope", text: $email).keyboardType(.emailAddress).autocorrectionDisabled().textInputAutocapitalization(.never)
                FormField(title: "Phone number", prompt: "3XX XXXXXXX", prefix: "+92", text: $phone).keyboardType(.phonePad)
                PillPicker(options: [("bike", "Bike"), ("car", "Car"), ("van", "Van")], selection: $vehicle)
                FormField(title: "Number plate", prompt: "ABC-123", icon: "number", text: $plate)
                FormField(title: "Driving licence number", icon: "person.text.rectangle", text: $licence)
                Text("An admin approves them before they can take jobs.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
                FormProblem(text: problem)
                PrimaryButton(title: "Add driver", isBusy: isBusy) {
                    guard !isBusy else { return }
                    isBusy = true
                    problem = nil
                    Task {
                        do { added(try await session.api.post("vendor/drivers", ["full_name": name, "email": email.trimmingCharacters(in: .whitespaces), "phone_number": PhoneNumber.local(phone), "vehicle_type": vehicle, "vehicle_number": plate, "licence_number": licence])); dismiss() } catch { problem = error.localizedDescription }
                        isBusy = false
                    }
                }
            }
            .padding(16)
        }
        .scrollDismissesKeyboard(.interactively).page("Add a driver", "We email them a link to set their password", isSheet: true)
    }
}

// MARK: Payments to the platform

struct PaymentsScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var answer: ShopPayments?
    @State private var problem: String?
    @State private var receipt: ShopPayment?
    @State private var round = 0
    var body: some View {
        ScrollView {
            PagedList(name: "payments", empty: ("banknote", "No payments yet", "The receipts you send show up here."), fetch: fetch) {
                if let answer {
                    if !answer.unfinishedOrders.isEmpty { unfinished(answer.unfinishedOrders) }
                    DuesCard(answer: answer)
                    FormProblem(text: problem)
                    if answer.mayPay { PayCard(answer: answer, send: send).id(answer.dues?.amount) }
                    if !answer.data.isEmpty { Heading("Your payments") }
                }
            } row: { (payment: ShopPayment, _) in
                VStack(alignment: .leading, spacing: 8) {
                    HStack { VStack(alignment: .leading) { MoneyText(amount: payment.amount, size: 16).foregroundStyle(Theme.ink); Text([payment.paidTo, Show.when(payment.createdAt)].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }; Spacer(); Tag(text: payment.statusLabel, color: payment.status == "approved" ? Theme.success : payment.status == "rejected" ? Theme.danger : Theme.amber) }
                    if let note = payment.note { if payment.status == "rejected" { FormProblem(text: note) } else { Text(note).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) } }
                    if payment.hasReceipt { ChipButton(title: "See receipt", icon: "doc.text", isSoft: true) { receipt = payment } }
                }
                .frame(maxWidth: .infinity, alignment: .leading).card()
            }
            .id(round).padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively).page("Payments", "What you pay the platform")
        .onAppear { if answer == nil { answer = session.kept["payments-top"]?.value as? ShopPayments } }
        .sheet(item: $receipt) { payment in NavigationStack { ReceiptView(path: "vendor/payments/\(payment.id)/receipt", title: "Your receipt") } }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<ShopPayment> {
        let visit = session.visit
        let new: ShopPayments = try await session.api.get("vendor/payments", ["page": "\(page)"])
        if page == 1 { answer = new; session.keep("payments-top", new, visit: visit) }
        return PagedAnswer(data: new.data, meta: new.meta)
    }
    private func send(_ body: [String: Any], _ file: Data) async throws {
        problem = nil
        do { answer = try await session.api.save("vendor/payments", body, pictures: ["receipt": file]); session.notice = "Your receipt is sent. An admin checks it, and we tell you." }
        catch { guard isLost(error) else { throw error }; problem = checkFirst }
        round += 1 // The list is loaded again.
    }
    private func unfinished(_ orders: [ShopPayments.Unfinished]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Heading("Orders to finish", note: "You can still finish these while your shop is locked.")
            ForEach(orders, id: \.orderNumber) { order in
                Button { nav.push(.order(order.orderNumber)) } label: {
                    HStack { VStack(alignment: .leading) { Text(order.orderNumber).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink); Text([order.customerName, order.status].compactMap { $0 }.joined(separator: " · ")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }; Spacer(); MoneyText(amount: order.totalPrice, size: 14).foregroundStyle(Theme.ink); Image(systemName: "chevron.right").font(.system(size: 13)).foregroundStyle(Theme.muted) }.contentShape(.rect)
                }
                .buttonStyle(.plain)
            }
        }
        .card()
    }
}

private struct DuesCard: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let answer: ShopPayments
    var body: some View {
        let zone = session.config?.timezone, waiting = "Your receipt is waiting for approval."
        VStack(alignment: .leading, spacing: 10) {
            if let dues = answer.dues {
                let isWaiting = dues.hasWaiting == true
                if let plan = answer.plan {
                    big("To pay now", plan.isEarly ? "0" : dues.amount, isWaiting ? waiting : plan.isEarly && dues.payBy != nil ? "Next payment: \(Show.money(dues.amount)) by \(Show.lastDay(dues.payBy, zone))." : nil)
                    Divider()
                    HStack { Text("Your plan").foregroundStyle(Theme.muted); Spacer(); Text(dues.state == "free" ? "Free" : "\(Show.money(plan.price)) / \(plan.unit)").foregroundStyle(Theme.ink) }.font(Theme.font(.subheadline))
                    if let ends = plan.endsAt { note("This \(plan.unit) runs until \(Show.lastDay(ends, zone)).") } else if dues.isLocked { note("A new \(plan.unit) starts when your payment is approved.") }
                } else if let statement = answer.statement {
                    big("To pay now", dues.amount, isWaiting ? waiting : "For \(statement.days)")
                    if dues.isLocked { FormProblem(text: "The time to pay is over. Your shop opens when your payment is approved.") }
                    else if let by = dues.payBy { DateLine(text: "Pay by \(Show.lastDay(by, zone)). It must be approved by then.") }
                    SoftButton(title: "See the statement", icon: "doc.text") { nav.push(.statement(statement.id)) }
                } else if isWaiting || !Show.isZero(dues.amount) { big("You owe so far", dues.amount, isWaiting ? waiting : "You get a statement at the next closing. You can also pay now.") }
                else { nothing("What you owe for new orders shows up here.") }
            } else { nothing("The platform is free for shops right now.") }
        }
        .frame(maxWidth: .infinity, alignment: .leading).card()
    }
    @ViewBuilder private func big(_ label: String, _ amount: String, _ text: String?) -> some View {
        note(label)
        Text(Show.money(amount)).font(Theme.title(30)).foregroundStyle(Theme.ink)
        if let text { note(text) }
    }
    @ViewBuilder private func nothing(_ text: String) -> some View { Text("Nothing to pay").font(Theme.font(.title3)).foregroundStyle(Theme.ink); note(text) }
    private func note(_ text: String) -> some View { Text(text).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
}

private struct DateLine: View {
    let text: String
    var body: some View { Label { Text(text).foregroundStyle(Theme.muted) } icon: { Image(systemName: "calendar").foregroundStyle(Theme.amber) }.font(Theme.font(.footnote)) }
}

/// The shop sends the money itself, then its receipt.
private struct PayCard: View {
    @Environment(AppSession.self) private var session
    let answer: ShopPayments
    let send: ([String: Any], Data) async throws -> Void
    @State private var account: Int?
    @State private var amount = ""
    @State private var number = ""
    @State private var file: Data?
    @State private var picked: PhotosPickerItem?
    @State private var picksFile = false
    @State private var problem: String?
    @State private var isBusy = false
    private var due: String { answer.dues?.amount ?? "" }

    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            Heading(answer.mayPayPart ? "Pay what you owe" : "Pay \(Show.money(due))", note: answer.mayPayPart ? "Before the closing you can pay all of it or a part." : nil)
            if answer.accounts.isEmpty { Text("There is no account to pay to right now. Ask our team in a chat.").font(Theme.font(.subheadline)).foregroundStyle(Theme.ink) } else {
                Text("1. Send the money to one of these accounts, and choose the one you used.").font(Theme.font(.subheadline)).foregroundStyle(Theme.ink)
                ForEach(answer.accounts) { row($0) }
                Text("2. Add your receipt: a screenshot, a photo or a PDF.").font(Theme.font(.subheadline)).foregroundStyle(Theme.ink)
                if let file { if file.isPDF { Fact(icon: "doc.fill", text: "Your PDF is added", color: Theme.success) } else if let image = UIImage(data: file) { Image(uiImage: image).resizable().scaledToFit().frame(maxWidth: .infinity, maxHeight: 240).clipShape(.rect(cornerRadius: 14)).accessibilityLabel("Your receipt") } }
                HStack(spacing: 8) {
                    PhotosPicker(selection: $picked, matching: .images) { Label(file == nil ? "Choose a picture" : "Another picture", systemImage: "camera.fill").font(Theme.font(13, .medium)).foregroundStyle(.tint).padding(.horizontal, 14).frame(minHeight: 36).background(.tint.opacity(0.10), in: .capsule) }.buttonStyle(PressableStyle())
                    ChipButton(title: "Choose a PDF", icon: "doc.fill", isSoft: true) { picksFile = true }
                }
                if answer.mayPayPart { FormField(title: "Amount you sent", prefix: "Rs.", text: $amount.amount).keyboardType(.decimalPad) }
                FormField(title: "Transaction number (optional)", prompt: "It is on your receipt", text: $number).autocorrectionDisabled()
                FormProblem(text: problem)
                PrimaryButton(title: "Send receipt", isBusy: isBusy, action: submit)
            }
        }
        .frame(maxWidth: .infinity, alignment: .leading).card()
        .onAppear { if amount.isEmpty { amount = due }; if account == nil, answer.accounts.count == 1 { account = answer.accounts[0].id } }
        .onChange(of: picked) { _, item in
            guard let item else { return }
            Task { if let data = try? await item.loadTransferable(type: Data.self), let jpeg = UIImage(data: data)?.wideJPEG(most: 2000) { file = jpeg; problem = nil } else { problem = "This picture could not be opened. Choose another one." }; picked = nil }
        }
        .fileImporter(isPresented: $picksFile, allowedContentTypes: [.pdf]) { result in
            guard case .success(let url) = result else { return }
            let isOpen = url.startAccessingSecurityScopedResource()
            defer { if isOpen { url.stopAccessingSecurityScopedResource() } }
            guard let data = try? Data(contentsOf: url), data.isPDF else { problem = "This file could not be opened. Choose another one."; return }
            if data.count > 5 * 1024 * 1024 { problem = "The receipt can be up to 5 MB." } else { file = data; problem = nil }
        }
    }
    private func row(_ one: PaymentAccount) -> some View {
        let isOn = account == one.id
        return HStack(spacing: 10) {
            Button { account = one.id } label: {
                HStack(spacing: 10) {
                    Image(systemName: isOn ? "largecircle.fill.circle" : "circle").foregroundStyle(isOn ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.muted))
                    VStack(alignment: .leading, spacing: 1) { Text(one.title).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink); Text(one.accountNumber).font(Theme.font(17, .bold)).foregroundStyle(Theme.ink); Text([one.accountName, one.note].compactMap { $0 }.joined(separator: "\n")).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }.multilineTextAlignment(.leading)
                    Spacer(minLength: 0)
                }
                .contentShape(.rect)
            }
            .buttonStyle(.plain).accessibilityAddTraits(isOn ? .isSelected : [])
            ChipButton(title: "Copy", isSoft: true) { UIPasteboard.general.string = one.accountNumber; session.notice = "The number is copied." }
        }
        .padding(12).overlay { RoundedRectangle(cornerRadius: 14).stroke(isOn ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.line), lineWidth: isOn ? 1.5 : 0.8) }
    }
    private func submit() {
        guard !isBusy else { return }
        guard let account else { problem = "Choose the account you paid to."; return }
        guard let file else { problem = "Add a picture or PDF of your receipt."; return }
        guard (Double(amount) ?? 0) > 0 else { problem = "Enter the amount you sent."; return }
        isBusy = true
        problem = nil
        let words = number.trimmingCharacters(in: .whitespaces)
        Task { do { try await send(["payment_account_id": account, "amount": answer.mayPayPart ? amount : due, "transaction_number": words.isEmpty ? NSNull() : String(words.prefix(100))], file) } catch { problem = error.localizedDescription }; isBusy = false }
    }
}

/// A private picture or PDF. With a `printName` it can be printed or saved from the phone's share window.
struct ReceiptView: View {
    @Environment(AppSession.self) private var session
    let path: String
    let title: String
    var printName: String?
    @State private var file: Data?
    @State private var saved: URL?
    var body: some View {
        Group {
            if let file, file.isPDF { PDFPage(data: file) } else {
                ScrollView { Loader(key: path, value: $file, load: { try await session.api.file(path) }) { data in if let image = UIImage(data: data) { Image(uiImage: image).resizable().scaledToFit() } else { FormProblem(text: "This file could not be opened.") } }.padding(16) }
            }
        }
        .page(title, isSheet: true)
        .bottomBar { if let saved { ShareLink(item: saved) { PrimaryLabel(title: "Print or save", icon: "printer.fill") }.buttonStyle(PressableStyle()) } }
        .onChange(of: file) { _, data in
            guard let printName, let data, data.isPDF else { return }
            let url = URL.temporaryDirectory.appending(path: "\(printName).pdf")
            if (try? data.write(to: url, options: .completeFileProtection)) != nil { saved = url }
        }
        // It names the customer, so no copy stays behind.
        .onDisappear { if let saved { try? FileManager.default.removeItem(at: saved) } }
    }
}
private struct PDFPage: UIViewRepresentable {
    let data: Data
    func makeUIView(context: Context) -> PDFView { let view = PDFView(); view.autoScales = true; view.document = PDFDocument(data: data); return view }
    func updateUIView(_ view: PDFView, context: Context) {}
}

// MARK: Account and statements

struct ShopAccountScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var wallet: ShopWallet?
    var body: some View {
        ScrollView {
            PagedList(name: "shop-entries", empty: ("doc.text", "Nothing here yet", "Your completed orders and payments show up here."), fetch: fetch) { if let wallet { top(wallet) } } row: { (entry: WalletEntry, _) in EntryRow(entry: entry) }
                .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("Account", "Every completed order is added here").onAppear { if wallet == nil { wallet = session.kept["shop-wallet"]?.value as? ShopWallet } }
    }
    private func top(_ w: ShopWallet) -> some View {
        let owes = w.standing.balance.hasPrefix("-")
        return VStack(alignment: .leading, spacing: 10) {
            Text(owes ? "You owe the platform" : "The platform owes you").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            Text(Show.money(plain(w.standing.balance))).font(Theme.title(30)).foregroundStyle(Theme.ink)
            Text(owes ? w.standing.limit.map { "New orders stop at \(Show.money($0))." } ?? "Commission and charges on orders you took the cash for." : "From orders where a platform driver took the cash.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            if w.takesCommission { percent("Commission on the food price", w.commissionPercent) }
            if w.deliverySharePercent > 0 { percent("Platform's part of delivery", w.deliverySharePercent) }
            HStack(spacing: 8) { ChipButton(title: "Statements", icon: "doc.text", isSoft: true) { nav.push(.statements) }; ChipButton(title: "Payments", icon: "banknote", isSoft: true) { nav.push(.payments) } }
        }
        .frame(maxWidth: .infinity, alignment: .leading).card()
    }
    private func percent(_ label: String, _ value: Double) -> some View { HStack { Text(label).foregroundStyle(Theme.muted); Spacer(); Text("\(value.formatted())%").foregroundStyle(Theme.ink) }.font(Theme.font(.subheadline)) }
    private func fetch(_ page: Int) async throws -> PagedAnswer<WalletEntry> {
        let visit = session.visit
        let new: ShopWallet = try await session.api.get("vendor/wallet", ["page": "\(page)"])
        wallet = new
        session.keep("shop-wallet", new, visit: visit)
        return PagedAnswer(data: new.data, meta: new.meta)
    }
}

private struct EntryRow: View {
    @Environment(Navigator.self) private var nav
    let entry: WalletEntry
    var body: some View { Button { if let number = entry.orderNumber { nav.push(.order(number)) } } label: { WalletRow(entry: entry) }.buttonStyle(PressableStyle()).disabled(entry.orderNumber == nil) }
}

private struct StatementTag: View {
    let statement: Statement
    var body: some View { Tag(text: statement.isOverdue ? "Overdue" : statement.statusLabel, color: statement.isOverdue ? Theme.danger : statement.status == "settled" ? Theme.success : statement.status == "open" ? Theme.amber : Theme.muted) }
}

struct StatementsScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var isOn = true
    var body: some View {
        ScrollView {
            PagedList(name: "statements", empty: ("doc.text", "No statements yet", isOn ? "You get one at each closing, when you had completed orders or payments." : "The platform makes no statements right now. Your balance is on the Account page."), fetch: fetch) { } row: { (s: Statement, _) in
                Button { nav.push(.statement(s.id)) } label: {
                    HStack {
                        VStack(alignment: .leading, spacing: 4) { Text(s.days).font(Theme.font(.headline)).foregroundStyle(Theme.ink).multilineTextAlignment(.leading); if let due = s.dueAt { Text("Pay by \(Show.lastDay(due, session.config?.timezone))").font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }; StatementTag(statement: s) }
                        Spacer(minLength: 8)
                        VStack(alignment: .trailing) { Text(Show.isZero(s.closingBalance) ? "Nothing to pay" : s.isOwed ? "You pay" : "Platform pays you").font(Theme.font(.footnote)).foregroundStyle(Theme.muted); MoneyText(amount: plain(s.closingBalance), size: 16).foregroundStyle(Theme.ink) }
                    }
                    .card()
                }
                .buttonStyle(PressableStyle())
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("Statements", "What you and the platform pay each other")
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<Statement> {
        let new: Statements = try await session.api.get("vendor/statements", ["page": "\(page)"])
        isOn = new.isOn
        return PagedAnswer(data: new.data, meta: new.meta)
    }
}

struct StatementScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let id: Int
    @State private var answer: StatementAnswer?
    var body: some View {
        ScrollView {
            PagedList(name: "statement-entries/\(id)", empty: ("doc.text", "No entries", "Nothing was added in these days."), fetch: fetch) { if let answer { top(answer); if !answer.data.isEmpty { Heading("What it is made of") } } } row: { (entry: WalletEntry, _) in EntryRow(entry: entry) }
                .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("Statement", answer?.statement.days) { if let answer { StatementTag(statement: answer.statement) } }
        .onAppear { if answer == nil { answer = session.kept["statement/\(id)"]?.value as? StatementAnswer } }
    }
    private func fetch(_ page: Int) async throws -> PagedAnswer<WalletEntry> {
        let visit = session.visit
        let new: StatementAnswer = try await session.api.get("vendor/statements/\(id)", ["page": "\(page)"])
        if page == 1 { answer = new; session.keep("statement/\(id)", new, visit: visit) }
        return PagedAnswer(data: new.data, meta: new.meta)
    }
    private func top(_ a: StatementAnswer) -> some View {
        let s = a.statement, zone = session.config?.timezone, isPaid = s.status == "settled"
        return VStack(alignment: .leading, spacing: 10) {
            Text(s.opensAt != nil ? "\(Show.when(s.opensAt)) to \(Show.when(s.closesAt))" : "Everything up to \(Show.when(s.closesAt))").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            line("Open from before", s.openingBalance)
            ForEach(a.lines, id: \.label) { line($0.label, $0.amount) }
            Divider()
            BillRow(title: Show.isZero(s.closingBalance) ? "Nothing to pay" : s.isOwed ? (isPaid ? "You paid" : "You pay") : isPaid ? "The platform paid you" : "The platform pays you", amount: plain(s.closingBalance), isTotal: true)
            if s.status == "open", s.remaining != s.closingBalance { BillRow(title: "Still to pay", amount: plain(s.remaining)) }
            if s.isOverdue { FormProblem(text: "The last date to pay was \(Show.lastDay(s.dueAt, zone)). Your shop is locked until it is paid.") } else if let due = s.dueAt { DateLine(text: "Pay by \(Show.lastDay(due, zone)), or your shop is locked.") }
            Text(s.isOverdue ? "No new statement is made until then." : s.status == "open" ? (s.dueAt != nil ? "Not paid yet." : "Not paid yet. If it stays unpaid, it moves into the next statement.") : isPaid ? "Settled. Nothing is left to pay." : "This amount moved into a later statement, so it is not paid from here.").font(Theme.font(.footnote)).foregroundStyle(Theme.muted)
            if s.isOwed, s.status == "open" { PrimaryButton(title: "Go to payments", icon: "banknote") { nav.push(.payments) } }
        }
        .frame(maxWidth: .infinity, alignment: .leading).card()
    }
    private func line(_ label: String, _ amount: String) -> some View { HStack { Text(label).foregroundStyle(Theme.muted); Spacer(); Text(Show.money(amount)).foregroundStyle(Theme.ink) }.font(Theme.font(.subheadline)) }
}
