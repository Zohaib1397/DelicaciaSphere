//
//  PartnerScreens.swift
//  Delicacia Partner
//
//  Joining, waiting for the admin, and what the shop's and the driver's side share.
//

import AudioToolbox
import SwiftUI

/// The form for a new shop or driver.
struct ApplyForm: View {
    @Environment(AppSession.self) private var session
    @Binding var showsSignup: Bool
    @State private var kind = "vendor"
    @State private var name = ""
    @State private var email = ""
    @State private var phone = ""
    @State private var password = ""
    @State private var shop = ""
    @State private var address = ""
    @State private var vehicle = "bike"
    @State private var plate = ""
    @State private var licence = ""
    @State private var agrees = false
    @State private var problem: String?
    @State private var isBusy = false

    var body: some View {
        VStack(spacing: 12) {
            FormTitle(text: "Work with us", note: "We look at every application ourselves")
            PillPicker(options: [("vendor", "I have a shop"), ("driver", "I deliver")], selection: $kind)
            FormField(title: "Full name", prompt: "Ayesha Khan", icon: "person", text: $name).textContentType(.name)
            FormField(title: "Email address", prompt: "you@example.com", icon: "envelope", text: $email).keyboardType(.emailAddress).autocorrectionDisabled().textInputAutocapitalization(.never)
            FormField(title: "Phone number", prompt: "3XX XXXXXXX", prefix: "+92", text: $phone).keyboardType(.phonePad)
            if kind == "vendor" {
                FormField(title: "Shop name", prompt: "Biryani Darbar", icon: "storefront", text: $shop)
                FormField(title: "Shop address", prompt: "Area and road", lines: 3, text: $address)
            } else {
                PillPicker(options: [("bike", "Bike"), ("car", "Car"), ("van", "Van")], selection: $vehicle)
                FormField(title: "Number plate", prompt: "ABC-123", icon: "number", text: $plate)
                FormField(title: "Driving licence number", icon: "person.text.rectangle", text: $licence)
            }
            FormField(title: "Password", prompt: "Your password", icon: "lock", isSecret: true, text: $password).textContentType(.newPassword).textInputAutocapitalization(.never)
            Text("At least 8 characters, with letters and numbers.").font(Theme.font(.caption)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
            Toggle("I agree to the terms & conditions", isOn: $agrees).foregroundStyle(Theme.muted)
            FormProblem(text: problem)
            PrimaryButton(title: "Send application", isBusy: isBusy, action: submit)
            Button("Already have an account? Login") { withAnimation { showsSignup = false } }.padding(.top, 8)
        }
        .font(Theme.font(.subheadline))
    }

    private func submit() {
        guard !isBusy else { return }
        guard agrees else { problem = "Please agree to the terms & conditions."; return }
        isBusy = true
        problem = nil
        var body: [String: Any] = ["full_name": name, "email": email.trimmingCharacters(in: .whitespaces), "phone_number": PhoneNumber.local(phone), "password": password]
        if kind == "vendor" { body["shop_name"] = shop; body["address"] = address } else { body["vehicle_type"] = vehicle; body["vehicle_number"] = plate; body["licence_number"] = licence }
        Task {
            do { try await session.apply(as: kind, body) } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

/// While an admin has not decided yet, or after a no.
struct WaitingScreen: View {
    @Environment(AppSession.self) private var session
    @State private var answer: Application?
    @State private var problem: String?
    @State private var isBusy = false
    private var isRejected: Bool { answer?.status == "rejected" }

    var body: some View {
        ZStack {
            DoodleBackground()
            VStack(spacing: 14) {
                Motion(name: isRejected ? "question" : "shop").frame(width: 170, height: 170)
                Text(isRejected ? "Not approved this time" : "We are looking at it").font(Theme.title(24)).foregroundStyle(Theme.ink)
                Text(isRejected ? answer?.reason ?? "Our team can tell you more." : "Our team checks every application. We will send you a notification and an email.").font(Theme.font(.body)).foregroundStyle(Theme.muted)
                FormProblem(text: problem)
                if !isRejected { PrimaryButton(title: "Check again", isBusy: isBusy) { isBusy = true; Task { await check(); isBusy = false } } }
                SoftButton(title: "Log out") { Task { await session.logout() } }
            }
            .multilineTextAlignment(.center).padding(24).readableWidth(480)
        }
        .task { while !Task.isCancelled { await check(); try? await Task.sleep(for: .seconds(30)) } }
    }
    private func check() async {
        do {
            let new: Application = try await session.api.get("application")
            answer = new
            problem = nil
            if new.status == "approved" { try await session.checkApproval() }
        } catch is CancellationError {} catch { problem = error.localizedDescription }
    }
}

/// Rings while something waits for an answer.
struct Ringing: ViewModifier {
    let ids: [Int]
    func body(content: Content) -> some View {
        content.task(id: ids) {
            #if DEBUG
            if Demo.isOn { return }
            #endif
            for _ in 0..<(ids.isEmpty ? 0 : 8) where !Task.isCancelled {
                AudioServicesPlayAlertSound(1007)
                try? await Task.sleep(for: .seconds(6))
            }
        }
    }
}

/// Loads again on a live event, and now and then without one.
struct KeepFresh: ViewModifier {
    @Environment(AppSession.self) private var session
    let channel: String?
    var isOn = true
    var seconds = 15
    let reload: () async -> Void
    func body(content: Content) -> some View {
        content
            .task(id: channel) { if let channel { await session.live.listen(channel) { _ in Task { await reload() } } } }
            .task(id: isOn) {
                while isOn, !Task.isCancelled {
                    try? await Task.sleep(for: .seconds(session.config?.live == nil ? seconds : 60))
                    if !Task.isCancelled { await reload() }
                }
            }
    }
}

struct PartnerTop: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    let name: String
    var isOpen: Bool?
    var body: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 0) { Text("Hello there!").font(Theme.font(.caption)).foregroundStyle(Theme.muted); Text(name).font(Theme.title(20)).foregroundStyle(Theme.ink).lineLimit(1) }
            Spacer(minLength: 0)
            if let isOpen { OpenTag(isOpen: isOpen) }
            CircleButton(label: "Notifications", icon: "bell") { nav.push(.notifications) }.symbolEffect(.wiggle, value: session.unread.notifications)
                .overlay(alignment: .topTrailing) { if session.unread.notifications > 0 { Badge(count: session.unread.notifications).offset(x: 4, y: -4) } }
        }
    }
}

/// A list that loads page by page, and is kept while the person looks at something else.
struct PagedList<Item: Codable & Identifiable, Row: View, Header: View>: View {
    @Environment(AppSession.self) private var session
    let name: String
    let empty: (icon: String, title: String, text: String)
    let fetch: (Int) async throws -> PagedAnswer<Item>
    var channel: String?
    @ViewBuilder let header: () -> Header
    @ViewBuilder let row: (Item, Pages<Item>) -> Row
    @State private var pages = Pages<Item>()
    @State private var problem: String?

    var body: some View {
        LazyVStack(alignment: .leading, spacing: 14) {
            header()
            if let items = pages.items {
                ForEach(items) { row($0, pages) }
                if pages.hasMore { ProgressView().frame(maxWidth: .infinity).padding().id(items.count).onAppear { Task { try? await pages.loadMore(fetch) } } }
                else if items.isEmpty { EmptyState(icon: empty.icon, title: empty.title, text: empty.text) }
            } else if let problem { EmptyState(icon: "wifi.exclamationmark", title: "That did not load", text: problem, button: "Try again") { Task { await refresh() } } }
            else { Skeleton() }
        }
        .task(id: name) {
            pages = session.kept[name]?.value as? Pages<Item> ?? Pages()
            await refresh()
        }
        .modifier(KeepFresh(channel: channel, isOn: false, reload: refresh))
    }
    private func refresh() async {
        let visit = session.visit, pages = pages, name = name
        problem = nil
        do { try await pages.refresh(fetch); session.keep(name, pages, visit: visit) } catch is CancellationError {} catch { problem = error.localizedDescription }
    }
}
