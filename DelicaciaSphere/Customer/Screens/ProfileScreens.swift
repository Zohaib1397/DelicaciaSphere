//
//  ProfileScreens.swift
//  DelicaciaSphere
//

import PhotosUI
import SwiftUI

struct ProfileTab: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var asksLogout = false
    @State private var isBusy = false

    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                ScreenTitle("Profile")
                if let user = session.user {
                    HStack(spacing: 14) {
                        UserPicture(user: user, size: 64)
                        VStack(alignment: .leading, spacing: 1) {
                            Text(user.fullName).font(Theme.font(.title3)).foregroundStyle(Theme.ink).lineLimit(1)
                            Text(user.email).font(Theme.font(.footnote)).foregroundStyle(Theme.muted).lineLimit(1)
                        }
                    }
                    .card()
                    if session.needsEmailVerification { VerifyEmailBanner() }
                    group { row("Personal info", "person.fill", Theme.teal, .personalInfo); if !session.isPartner { row("Addresses", "mappin.and.ellipse", Color(hex: 0x4361EE), .addresses) } }
                } else {
                    VStack(spacing: 10) {
                        Image("Logo").resizable().scaledToFit().frame(width: 110).accessibilityHidden(true)
                        Text("You are ordering as a guest").font(Theme.font(.title3)).foregroundStyle(Theme.ink)
                        Text("Sign in to save addresses and favorites, chat and review. Your bucket and orders come with you.")
                            .font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).padding(.bottom, 6)
                        PrimaryButton(title: "Login or Signup") { session.phase = .welcome }
                    }
                    .multilineTextAlignment(.center).card()
                }
                group {
                    if session.isPartner { if session.isShop { row("Shop profile", "storefront.fill", Color(hex: 0x4361EE), .shopProfile); row("Orders and delivery", "scooter", Theme.success, .shopDelivery); row("Offers", "tag.fill", Theme.danger, .offers); row("Sizes and extras", "slider.horizontal.3", Color(hex: 0x6D4AFF), .extras); row("My drivers", "person.2.fill", Theme.teal, .ownDrivers); row("Payments", "banknote.fill", Theme.amber, .payments); row("Account", "wallet.bifold.fill", Theme.success, .shopAccount); row("Reviews", "star.fill", Theme.amber, .shopReviews) } else { row("Wallet", "wallet.bifold.fill", Theme.amber, .wallet) } }
                    else { row("My orders", "list.clipboard.fill", Theme.amber, .orders); if session.isSignedIn { row("Favorites", "heart.fill", Theme.danger, .favorites) } }
                    if session.isSignedIn { row("Notifications", "bell.fill", Color(hex: 0x6D4AFF), .notifications, badge: session.unread.notifications) }
                    row("Help", "questionmark.circle.fill", Theme.success, .help)
                }
                if session.isSignedIn {
                    group {
                        Button { asksLogout = true } label: { label("Log out", "rectangle.portrait.and.arrow.right", Theme.danger) }.buttonStyle(.plain).disabled(isBusy)
                    }
                }
            }
            .padding(16).readableWidth()
        }
        .task { await session.refreshUnread() }
        .alert("Log out on this phone?", isPresented: $asksLogout) {
            Button("Log out", role: .destructive) { isBusy = true; Task { await session.logout(); isBusy = false } }
        }
    }

    private func group<Content: View>(@ViewBuilder _ content: () -> Content) -> some View {
        VStack(spacing: 0, content: content).padding(.vertical, 5).cardBackground()
    }
    private func row(_ title: String, _ icon: String, _ color: Color, _ route: Route, badge: Int = 0) -> some View {
        Button { nav.push(route) } label: { label(title, icon, color, badge: badge) }.buttonStyle(.plain)
    }
    private func label(_ title: String, _ icon: String, _ color: Color, badge: Int = 0) -> some View {
        HStack(spacing: 14) {
            Image(systemName: icon).font(.system(size: 15, weight: .semibold)).foregroundStyle(color).frame(width: 38, height: 38).background(color.opacity(0.10), in: .circle)
            Text(title).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink)
            Spacer()
            if badge > 0 { Badge(count: badge) }
            Image(systemName: "chevron.right").font(.system(size: 13, weight: .semibold)).foregroundStyle(Theme.muted)
        }
        .padding(.horizontal, 14).padding(.vertical, 7).contentShape(.rect)
    }
}

struct InitialAvatar: View {
    let name: String
    var size: CGFloat = 46
    var body: some View {
        Text(name.split(separator: " ").prefix(2).compactMap(\.first).map(String.init).joined().uppercased())
            .font(Theme.font(size * 0.34, .semibold)).foregroundStyle(.tint).frame(width: size, height: size).background(.tint.opacity(0.12), in: .circle).accessibilityHidden(true)
    }
}

struct PersonalInfoScreen: View {
    @Environment(AppSession.self) private var session
    @State private var name = ""
    @State private var phone = ""
    @State private var picked: PhotosPickerItem?
    @State private var problem: String?
    @State private var isBusy = false
    @State private var isSendingPicture = false
    @State private var showsPassword = false
    @State private var showsDelete = false
    @State private var showsEmail = false

    private var hasChanges: Bool {
        guard let user = session.user else { return false }
        return name.trimmingCharacters(in: .whitespaces) != user.fullName || PhoneNumber.local(phone) != PhoneNumber.local(user.phoneNumber ?? "")
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                if let user = session.user {
                    picture(user)
                    FormField(title: "Full name", prompt: "Ayesha Khan", icon: "person", text: $name).textContentType(.name)
                    FormField(title: "Phone number", prompt: "3XX XXXXXXX", prefix: "+92", text: $phone).keyboardType(.phonePad).textContentType(.telephoneNumber)
                    HStack(spacing: 14) {
                        Image(systemName: "envelope.fill").foregroundStyle(.tint).frame(width: 40, height: 40).background(.tint.opacity(0.10), in: .circle)
                        VStack(alignment: .leading, spacing: 0) {
                            Text("Email address").font(Theme.font(.caption)).foregroundStyle(Theme.muted)
                            Text(user.email).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink).textSelection(.enabled)
                        }
                    }
                    .card()
                    if session.needsEmailVerification { SoftButton(title: "Correct my email", icon: "pencil") { showsEmail = true } }
                    SoftButton(title: "Change password", icon: "lock") { showsPassword = true }
                    // Shops and drivers ask our team, because money may still be owed.
                    if !session.isPartner { SoftButton(title: "Delete my account", icon: "trash", isRed: true) { showsDelete = true } }
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).scrollDismissesKeyboard(.interactively)
        .page("Personal info")
        .bottomBar { FormProblem(text: problem); PrimaryButton(title: "Save changes", isBusy: isBusy, action: save).disabled(!hasChanges) }
        .onAppear(perform: fill)
        .onChange(of: picked) { _, item in if let item { send(item) } }
        .sheet(isPresented: $showsPassword) { NewPasswordForm() }
        .sheet(isPresented: $showsDelete) {
            PasswordForm(title: "Delete account?", message: "Your login, addresses, favorites and chats are removed for good. This cannot be undone.", button: "Delete for good") { _, password in
                try await session.deleteAccount(password: password)
            }
        }
        .sheet(isPresented: $showsEmail) {
            PasswordForm(title: "Correct my email", message: "We will send a new link to this address.", button: "Send the link", asksEmail: true) { email, password in
                let answer: MessageAnswer = try await session.api.put("auth/email", ["email": email, "current_password": password])
                session.notice = answer.message
                if let me: MeAnswer = try? await session.api.get("auth/me") { session.user = me.user }
            }
        }
    }

    private func picture(_ user: AccountUser) -> some View {
        VStack(spacing: 10) {
            PhotosPicker(selection: $picked, matching: .images) {
                UserPicture(user: user, size: 104)
                    .overlay { if isSendingPicture { ProgressView().tint(.white).frame(maxWidth: .infinity, maxHeight: .infinity).background(.black.opacity(0.35), in: .circle) } }
                    .overlay(alignment: .bottomTrailing) {
                        Image(systemName: "camera.fill").font(.system(size: 14)).foregroundStyle(.white).frame(width: 34, height: 34).background(.tint, in: .circle).overlay { Circle().stroke(.white, lineWidth: 2.5) }
                    }
            }
            .buttonStyle(PressableStyle()).disabled(isSendingPicture).accessibilityLabel("Change my picture")
            if user.avatarUrl != nil { ChipButton(title: "Remove picture", isSoft: true, action: removePicture).disabled(isSendingPicture) }
        }
        .frame(maxWidth: .infinity).padding(.vertical, 6)
    }

    private func fill() {
        guard name.isEmpty, let user = session.user else { return }
        name = user.fullName
        phone = String(PhoneNumber.local(user.phoneNumber ?? "").dropFirst())
    }

    private func save() {
        isBusy = true
        problem = nil
        Task {
            do {
                let answer: UserAnswer = try await session.api.put("account/profile", ["full_name": name.trimmingCharacters(in: .whitespaces), "phone_number": PhoneNumber.local(phone)])
                session.user = answer.user
                session.notice = "Your changes are saved."
            } catch { problem = AccountProblem.text(error) }
            isBusy = false
        }
    }

    private func send(_ item: PhotosPickerItem) {
        isSendingPicture = true
        problem = nil
        Task {
            do {
                guard let data = try await item.loadTransferable(type: Data.self), let jpeg = UIImage(data: data)?.squareJPEG(side: 800) else { throw APIError(status: 0, message: "This picture could not be opened. Choose another one.") }
                let answer: UserAnswer = try await session.api.upload("account/avatar", field: "image", jpeg: jpeg)
                session.user = answer.user
            } catch { problem = AccountProblem.text(error) }
            picked = nil
            isSendingPicture = false
        }
    }

    private func removePicture() {
        isSendingPicture = true
        Task {
            do { let answer: UserAnswer = try await session.api.delete("account/avatar"); session.user = answer.user } catch { problem = AccountProblem.text(error) }
            isSendingPicture = false
        }
    }
}

enum AccountProblem {
    static func text(_ error: Error) -> String {
        (error as? APIError)?.isMissing == true ? "This is not ready on the server yet. Please write to our support team in Chats." : error.localizedDescription
    }
}

struct UserPicture: View {
    let user: AccountUser
    let size: CGFloat
    var body: some View {
        if user.avatarUrl == nil { InitialAvatar(name: user.fullName, size: size) } else { RemoteImage(url: user.avatarUrl, name: user.fullName).frame(width: size, height: size).clipShape(.circle) }
    }
}

extension UIImage {
    /// The whole picture, at most this many pixels on its long side.
    func wideJPEG(most: CGFloat) -> Data? {
        let long = max(size.width, size.height)
        guard long > 0 else { return nil }
        let scale = min(1, most / long), new = CGSize(width: size.width * scale, height: size.height * scale)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: new, format: format).jpegData(withCompressionQuality: 0.85) { page in
            // A JPEG has no clear parts; without this they turn black.
            UIColor.white.setFill()
            page.fill(CGRect(origin: .zero, size: page.format.bounds.size))
            draw(in: CGRect(origin: .zero, size: new))
        }
    }
    /// Like the whole picture, but one with a clear background keeps it.
    func clearPicture() -> Data? {
        guard let alpha = cgImage?.alphaInfo, ![.none, .noneSkipFirst, .noneSkipLast].contains(alpha) else { return wideJPEG(most: 1600) }
        let scale = min(1, 1200 / max(size.width, size.height, 1)), new = CGSize(width: size.width * scale, height: size.height * scale)
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        format.opaque = false
        return UIGraphicsImageRenderer(size: new, format: format).pngData { _ in draw(in: CGRect(origin: .zero, size: new)) }
    }
    /// The middle of the picture, small enough to send quickly.
    func squareJPEG(side: CGFloat) -> Data? {
        let short = min(size.width, size.height)
        guard short > 0 else { return nil }
        let scale = side / short
        let format = UIGraphicsImageRendererFormat()
        format.scale = 1
        return UIGraphicsImageRenderer(size: CGSize(width: side, height: side), format: format).jpegData(withCompressionQuality: 0.85) { page in
            // A JPEG has no clear parts; without this they turn black.
            UIColor.white.setFill()
            page.fill(CGRect(origin: .zero, size: page.format.bounds.size))
            draw(in: CGRect(x: (side - size.width * scale) / 2, y: (side - size.height * scale) / 2, width: size.width * scale, height: size.height * scale))
        }
    }
}

private struct NewPasswordForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    @State private var old = ""
    @State private var new = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                ScreenTitle("Change password")
                Text("Your other phones and browsers will have to sign in again.").font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
                FormField(title: "Password now", prompt: "The one you use today", icon: "lock", isSecret: true, text: $old).textContentType(.password).textInputAutocapitalization(.never)
                FormField(title: "New password", prompt: "At least 8 letters and numbers", icon: "lock.rotation", isSecret: true, text: $new).textContentType(.newPassword).textInputAutocapitalization(.never)
                FormProblem(text: problem)
                PrimaryButton(title: "Save password", isBusy: isBusy) {
                    isBusy = true
                    problem = nil
                    Task {
                        do {
                            try await session.api.call("PUT", "account/password", ["current_password": old, "password": new])
                            session.notice = "Your password is changed."
                            dismiss()
                        } catch { problem = AccountProblem.text(error) }
                        isBusy = false
                    }
                }
                .disabled(old.isEmpty || new.isEmpty)
                Button("Close") { dismiss() }.font(Theme.font(14, .medium))
            }
            .padding(20)
        }
        .background(Theme.canvas).presentationDetents([.medium, .large])
    }
}

/// Questions the admin answers on the website, and the way to our team.
struct HelpScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var faqs: [Faq]?
    @State private var open: Int?
    var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                Loader(key: 0, name: "faqs", value: $faqs, load: load) { faqs in
                    if faqs.isEmpty { EmptyState(icon: "questionmark.bubble", title: "No questions here yet", text: "Our team is happy to help you in a chat.") }
                    ForEach(faqs) { faq in
                        Button { withAnimation(.snappy) { open = open == faq.id ? nil : faq.id } } label: {
                            VStack(alignment: .leading, spacing: 8) {
                                HStack {
                                    Text(faq.question).font(Theme.font(15, .medium)).foregroundStyle(Theme.ink)
                                    Spacer()
                                    Image(systemName: "chevron.down").font(.system(size: 12, weight: .bold)).foregroundStyle(Theme.muted).rotationEffect(.degrees(open == faq.id ? 180 : 0))
                                }
                                if open == faq.id { Text(faq.answer).font(Theme.font(.subheadline)).foregroundStyle(Theme.muted) }
                            }
                            .multilineTextAlignment(.leading).card().contentShape(.rect)
                        }
                        .buttonStyle(.plain).accessibilityHint(open == faq.id ? "Hides the answer" : "Shows the answer")
                    }
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("Help", "Answers to common questions")
        .bottomBar { SoftButton(title: "Chat with our team", icon: "headphones") { nav.show(.chat, []) } }
    }
    private func load() async throws -> [Faq] {
        do { let answer: ListAnswer<Faq> = try await session.api.get("faqs"); return answer.data } catch let error as APIError where error.isMissing { return [] }
    }
}

private struct PasswordForm: View {
    @Environment(\.dismiss) private var dismiss
    let title: String
    let message: String
    let button: String
    var asksEmail = false
    let action: (_ email: String, _ password: String) async throws -> Void
    @State private var email = ""
    @State private var password = ""
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        VStack(spacing: 14) {
            ScreenTitle(title)
            Text(message).font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
            if asksEmail { FormField(title: "Email address", prompt: "you@example.com", icon: "envelope", text: $email).keyboardType(.emailAddress).textInputAutocapitalization(.never) }
            FormField(title: "Your password", icon: "lock", isSecret: true, text: $password).textInputAutocapitalization(.never)
            FormProblem(text: problem)
            SoftButton(title: button, isRed: !asksEmail) {
                isBusy = true
                Task { do { try await action(email, password); dismiss() } catch { problem = error.localizedDescription }; isBusy = false }
            }
            .disabled(isBusy || password.isEmpty || (asksEmail && email.isEmpty))
            Button("Close") { dismiss() }
        }
        .padding(20).frame(maxHeight: .infinity, alignment: .top).background(Theme.canvas).presentationDetents([.medium, .large])
    }
}

struct FavoritesScreen: View {
    @Environment(AppSession.self) private var session
    @State private var dishes: [DishCard]?
    var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                Loader(key: session.reloadKey, name: "favorites", alwaysAsks: true, value: $dishes, load: load) { dishes in
                    let shown = dishes.filter { session.favoriteIds.contains($0.id) }
                    if shown.isEmpty { EmptyState(icon: "heart", title: "No favorites yet", text: "Tap the heart on a dish to keep it here.") }
                    DishGrid(dishes: shown)
                }
            }
            .padding(.horizontal, 16).padding(.vertical, 6)
        }
        .scrollIndicators(.hidden).page("Favorites", "Dishes you marked with a heart")
    }
    private func load() async throws -> [DishCard] {
        let answer: ListAnswer<DishCard> = try await session.api.get("favorites")
        session.favoriteIds = Set(answer.data.map(\.id))
        return answer.data
    }
}

struct NotificationsScreen: View {
    @Environment(AppSession.self) private var session
    @Environment(Navigator.self) private var nav
    @State private var list: [AppNotification]?
    var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                if session.isSignedIn {
                    Loader(key: 0, name: "notifications", alwaysAsks: true, value: $list, load: load) { list in
                        if list.isEmpty { EmptyState(icon: "bell", title: "Nothing new", text: "News about your orders shows up here.") }
                        ForEach(list) { item in
                            Button { if let number = item.orderNumber { nav.push(.order(number)) } } label: {
                                HStack(alignment: .top, spacing: 12) {
                                    Image(systemName: item.orderNumber == nil ? "bell.fill" : "takeoutbag.and.cup.and.straw.fill").foregroundStyle(.tint).frame(width: 40, height: 40).background(.tint.opacity(0.14), in: .circle)
                                    VStack(alignment: .leading, spacing: 3) {
                                        Text(item.title).font(Theme.font(.headline))
                                        if let body = item.body { Text(body).font(Theme.font(.footnote)).foregroundStyle(Theme.muted) }
                                        Text(Show.when(item.createdAt)).font(Theme.font(.caption2)).foregroundStyle(Theme.muted)
                                    }
                                    .multilineTextAlignment(.leading)
                                    Spacer(minLength: 0)
                                    if !item.isRead { Circle().fill(.red).frame(width: 8, height: 8).accessibilityLabel("New") }
                                }
                                .card().contentShape(.rect)
                            }
                            .buttonStyle(PressableStyle())
                        }
                    }
                } else { SignInPrompt(message: "Get news about your orders here.") }
            }
            .padding(.horizontal, 16).padding(.vertical, 6).readableWidth()
        }
        .scrollIndicators(.hidden).page("Notifications")
        .refreshable { list = (try? await load()) ?? list }
    }
    private func load() async throws -> [AppNotification] {
        let answer: ListAnswer<AppNotification> = try await session.api.get("notifications")
        if answer.data.contains(where: { !$0.isRead }) { try? await session.api.call("PUT", "notifications/read"); session.unread.notifications = 0 }
        return answer.data
    }
}
