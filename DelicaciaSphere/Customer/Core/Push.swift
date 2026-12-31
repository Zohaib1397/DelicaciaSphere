//
//  Push.swift
//  DelicaciaSphere
//
//  Tells our server where to send this phone's pushes. Firebase is used for nothing else.
//

import FirebaseCore
import FirebaseMessaging
import UIKit

@MainActor
final class Push {
    static let shared = Push()
    private var api: API?

    private var address: String? {
        get { UserDefaults.standard.string(forKey: "pushAddress") }
        set { UserDefaults.standard.set(newValue, forKey: "pushAddress") }
    }

    /// Without GoogleService-Info.plist there is no push, and the app asks our own server for alerts instead.
    func start() {
        // Both apps carry the file, but it belongs to one of them.
        guard let file = Bundle.main.url(forResource: "GoogleService-Info", withExtension: "plist"), NSDictionary(contentsOf: file)?["BUNDLE_ID"] as? String == Bundle.main.bundleIdentifier else { return }
        FirebaseApp.configure()
    }

    /// After signing in, and again on every start, so the server knows the phone is still in use.
    func register(_ api: API) {
        guard FirebaseApp.app() != nil else { return }
        self.api = api
        UIApplication.shared.registerForRemoteNotifications()
    }

    /// Apple gave the phone its address. Firebase turns it into the one our server uses.
    func received(_ apple: Data) async {
        guard FirebaseApp.app() != nil else { return }
        Messaging.messaging().apnsToken = apple
        // Newer Firebase prefers `register`, but that gives an installation id, and our server sends to tokens.
        guard let api, let new = try? await Messaging.messaging().token() else { return }
        await send(api, new)
    }

    private func send(_ api: API, _ new: String) async {
        guard let signedInAs = api.token else { return }
        do { try await api.call("POST", "push/devices", ["token": new, "platform": "ios", "label": UIDevice.current.model]) } catch { return }
        address = new
        // Signed out while this was on its way.
        if api.token != signedInAs { await forget(api) }
    }

    /// After signing out. The server needs no login for this, only the address.
    func forget(_ api: API) async {
        guard let old = address else { return }
        do { try await api.call("DELETE", "push/devices", ["token": old]); address = nil } catch {}
    }
}

final class AppDelegate: NSObject, UIApplicationDelegate {
    func application(_ application: UIApplication, didFinishLaunchingWithOptions options: [UIApplication.LaunchOptionsKey: Any]? = nil) -> Bool {
        Alerts.shared.start()
        Push.shared.start()
        return true
    }

    func application(_ application: UIApplication, didRegisterForRemoteNotificationsWithDeviceToken token: Data) {
        Task { await Push.shared.received(token) }
    }
}
