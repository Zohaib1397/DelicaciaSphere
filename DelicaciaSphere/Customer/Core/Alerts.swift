//
//  Alerts.swift
//  DelicaciaSphere
//
//  Alerts from our own server, without Firebase (ADR 0031). While the app is open, a live event says there is
//  something new. In the background iOS lets the app look now and then. Either way the app asks the API for the
//  messages after the last one it showed, and shows them as notifications.
//

import BackgroundTasks
import UserNotifications

@MainActor
final class Alerts: NSObject, UNUserNotificationCenterDelegate {
    nonisolated static let taskId = "BackCAPS.DelicaciaSphere.alerts"
    static let shared = Alerts()

    /// Opens the order a tapped notification is about.
    var onOpenOrder: ((String) -> Void)? { didSet { openWaiting() } }
    private var waitingOrder: String?
    private var isChecking = false

    private var lastSeen: Int? {
        get { UserDefaults.standard.object(forKey: "lastAlert") as? Int }
        set { UserDefaults.standard.set(newValue, forKey: "lastAlert") }
    }

    func start() { UNUserNotificationCenter.current().delegate = self }

    /// Asked once the customer has an order to hear about, not when the app first opens.
    func askPermission() async { _ = try? await UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) }

    /// Shows what arrived since last time. The first time only remembers where the list stands.
    func check(_ api: API) async {
        guard api.token != nil, !isChecking else { return }
        isChecking = true
        defer { isChecking = false }
        let seen = lastSeen
        guard let answer: ListAnswer<AppNotification> = try? await api.get("notifications", seen.map { ["after": "\($0)"] } ?? [:]) else { return }
        // A server without `after` answers with the whole list, so older ones are dropped here too.
        let new = answer.data.filter { $0.id > seen ?? 0 }
        if let newest = answer.data.map(\.id).max() { lastSeen = max(newest, seen ?? 0) } else if seen == nil { lastSeen = 0 }
        guard seen != nil else { return }
        for item in new.sorted(by: { $0.id < $1.id }) where !item.isRead {
            let content = UNMutableNotificationContent()
            content.title = item.title
            content.body = item.body ?? ""
            content.sound = .default
            if let number = item.orderNumber { content.userInfo = ["order": number]; content.threadIdentifier = number }
            try? await UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "alert-\(item.id)", content: content, trigger: nil))
        }
    }

    /// After signing out the next person starts fresh.
    func forget() {
        lastSeen = nil
        UNUserNotificationCenter.current().removeAllDeliveredNotifications()
    }

    // MARK: Background

    /// iOS decides when; asking for the earliest useful time.
    nonisolated static func schedule() {
        let request = BGAppRefreshTaskRequest(identifier: taskId)
        request.earliestBeginDate = Date(timeIntervalSinceNow: 15 * 60)
        try? BGTaskScheduler.shared.submit(request)
    }

    /// Runs without the app's screens, so it signs in with the saved token itself.
    static func checkInBackground() async {
        schedule()
        let api = API()
        api.token = Keychain.read("token")
        await shared.check(api)
    }

    // MARK: Taps

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification) async -> UNNotificationPresentationOptions { [.banner, .sound, .list] }

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse) async {
        guard let number = response.notification.request.content.userInfo["order"] as? String else { return }
        await MainActor.run { waitingOrder = number; openWaiting() }
    }

    private func openWaiting() {
        guard let number = waitingOrder, let onOpenOrder else { return }
        waitingOrder = nil
        onOpenOrder(number)
    }
}
