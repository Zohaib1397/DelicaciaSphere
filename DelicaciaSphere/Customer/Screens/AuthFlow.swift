//
//  AuthFlow.swift
//  DelicaciaSphere
//

import SwiftUI

struct AuthFlow: View {
    @Environment(AppSession.self) private var session
    @State private var showsSignup = false
    var body: some View {
        ZStack {
            DoodleBackground()
            ScrollView {
                VStack(spacing: 12) {
                    Image("Logo").resizable().scaledToFit().frame(maxWidth: showsSignup ? 120 : 180)
                        .shadow(color: .black.opacity(0.18), radius: 16, y: 6)
                        .accessibilityLabel("Delicacia Sphere")
                    if showsSignup, session.isPartner { ApplyForm(showsSignup: $showsSignup) }
                    else if showsSignup {
                        SignupForm(showsSignup: $showsSignup).transition(.move(edge: .trailing).combined(with: .opacity))
                    } else {
                        LoginForm(showsSignup: $showsSignup).transition(.move(edge: .leading).combined(with: .opacity))
                    }
                }
                .padding().readableWidth(480)
            }
            .scrollBounceBehavior(.basedOnSize)
            .scrollDismissesKeyboard(.interactively)
        }
    }
}

struct FormTitle: View {
    let text: String
    let note: String
    var body: some View {
        VStack(spacing: 2) {
            Text(text).font(Theme.title(28)).foregroundStyle(Theme.ink).accessibilityAddTraits(.isHeader)
            Text(note).font(Theme.font(.subheadline)).foregroundStyle(Theme.muted).multilineTextAlignment(.center)
        }
        .padding(.bottom, 6)
    }
}

private struct LoginForm: View {
    @Environment(AppSession.self) private var session
    @Binding var showsSignup: Bool
    @State private var login = ""
    @State private var password = ""
    @State private var problem: String?
    @State private var isBusy = false
    @State private var showsForgot = false

    var body: some View {
        VStack(spacing: 12) {
            FormTitle(text: "Welcome back", note: session.isPartner ? "Log in to your shop or your deliveries" : "Log in to order your favorites")
            FormField(title: "Email or phone number", prompt: "you@example.com or 0300 1234567", icon: "envelope", text: $login)
                .textContentType(.username).autocorrectionDisabled().textInputAutocapitalization(.never)
            FormField(title: "Password", prompt: "Your password", icon: "lock", isSecret: true, text: $password)
                .textContentType(.password).textInputAutocapitalization(.never).onSubmit(submit)
            FormProblem(text: problem)
            Button("Forgot password?") { showsForgot = true }.foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .trailing)
            PrimaryButton(title: "Login", isBusy: isBusy, action: submit)
            if session.isPartner { SoftButton(title: "Join as a shop or driver") { withAnimation { showsSignup = true } } } else {
                SoftButton(title: "Continue as Guest") { session.continueAsGuest() }
                HStack(spacing: 4) {
                    Text("Don't have an account?").foregroundStyle(Theme.muted)
                    Button { withAnimation { showsSignup = true } } label: { Text("Signup").fontWeight(.semibold) }
                }
                .padding(.top, 8)
            }
        }
        .font(Theme.font(.subheadline))
        .sheet(isPresented: $showsForgot) { ForgotPassword(email: login.contains("@") ? login : "").presentationDetents([.medium]) }
    }

    private func submit() {
        guard !isBusy else { return }
        guard !login.isEmpty, !password.isEmpty else { problem = "Enter your email or phone number, and your password."; return }
        isBusy = true
        problem = nil
        Task {
            do { try await session.login(login.trimmingCharacters(in: .whitespaces), password) } catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

private struct SignupForm: View {
    @Environment(AppSession.self) private var session
    @Environment(\.openURL) private var openURL
    @Binding var showsSignup: Bool
    @State private var name = ""
    @State private var email = ""
    @State private var phone = ""
    @State private var password = ""
    @State private var agrees = false
    @State private var problem: String?
    @State private var isBusy = false

    var body: some View {
        VStack(spacing: 12) {
            FormTitle(text: "Create your account", note: "It takes less than a minute")
            FormField(title: "Full name", prompt: "Ayesha Khan", icon: "person", text: $name).textContentType(.name)
            FormField(title: "Email address", prompt: "you@example.com", icon: "envelope", text: $email)
                .textContentType(.emailAddress).keyboardType(.emailAddress).autocorrectionDisabled().textInputAutocapitalization(.never)
            FormField(title: "Phone number", prompt: "3XX XXXXXXX", prefix: "+92", text: $phone).keyboardType(.phonePad).textContentType(.telephoneNumber)
            FormField(title: "Password", prompt: "Your password", icon: "lock", isSecret: true, text: $password)
                .textContentType(.newPassword).textInputAutocapitalization(.never)
            Text("At least 8 characters, with letters and numbers.").font(Theme.font(.caption)).foregroundStyle(Theme.muted).frame(maxWidth: .infinity, alignment: .leading)
            HStack {
                Button { agrees.toggle() } label: {
                    Image(systemName: agrees ? "checkmark.square.fill" : "square").font(.system(size: 21)).foregroundStyle(agrees ? AnyShapeStyle(.tint) : AnyShapeStyle(Theme.muted)).frame(width: 32, height: 40).contentTransition(.symbolEffect(.replace))
                }
                .accessibilityLabel("I agree to the terms and conditions").accessibilityAddTraits(agrees ? .isSelected : [])
                Text("I agree to the terms & conditions").foregroundStyle(Theme.muted)
                Spacer()
            }
            FormProblem(text: problem)
            PrimaryButton(title: "Signup", isBusy: isBusy, action: submit)
            HStack(spacing: 4) {
                Text("Already have an account?").foregroundStyle(Theme.muted)
                Button { withAnimation { showsSignup = false } } label: { Text("Login").fontWeight(.semibold) }
            }
            .padding(.top, 8)
        }
        .font(Theme.font(.subheadline))
    }

    private func submit() {
        guard !isBusy else { return }
        guard agrees else { problem = "Please agree to the terms & conditions."; return }
        isBusy = true
        problem = nil
        Task {
            do { try await session.register(name: name, email: email.trimmingCharacters(in: .whitespaces), phone: PhoneNumber.local(phone), password: password) }
            catch { problem = error.localizedDescription }
            isBusy = false
        }
    }
}

enum PhoneNumber {
    /// "300 1234567", "+92 300 1234567" and "0300-1234567" all become "03001234567", as the API wants it.
    static func local(_ text: String) -> String {
        var digits = text.filter(\.isASCII).filter(\.isNumber)
        if digits.hasPrefix("0092") { digits.removeFirst(4) } else if digits.hasPrefix("92"), digits.count == 12 { digits.removeFirst(2) }
        if digits.hasPrefix("0") { digits.removeFirst() }
        return digits.isEmpty ? "" : "0" + digits
    }
}

private struct ForgotPassword: View {
    @Environment(AppSession.self) private var session
    @Environment(\.dismiss) private var dismiss
    @State var email: String
    @State private var problem: String?
    @State private var isBusy = false
    var body: some View {
        VStack(spacing: 14) {
            FormTitle(text: "Forgot password?", note: "We will email you a link to set a new one.")
            FormField(title: "Email address", prompt: "you@example.com", icon: "envelope", text: $email)
                .keyboardType(.emailAddress).autocorrectionDisabled().textInputAutocapitalization(.never)
            FormProblem(text: problem)
            PrimaryButton(title: "Send the link", isBusy: isBusy) {
                isBusy = true
                Task {
                    do {
                        let answer: MessageAnswer = try await session.api.post("auth/forgot-password", ["email": email])
                        session.notice = answer.message
                        dismiss()
                    } catch { problem = error.localizedDescription }
                    isBusy = false
                }
            }
        }
        .padding(24)
        .frame(maxHeight: .infinity)
        .background(Theme.canvas)
    }
}
