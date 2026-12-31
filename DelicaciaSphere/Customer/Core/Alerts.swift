//
//  Alerts.swift
//  DelicaciaSphere
//
//  The phone's notifications. They come as pushes through Firebase (Push.swift). Until the first push arrives
//  the app also asks our own server: on a live event while it is open, and now and then in the background when
//  iOS allows. So nobody misses news where Firebase does not work.
//

import BackgroundTasks
import UserNotifications

@MainActor
final class Alerts: NSObject, UNUserNotificationCenterDelegate {
    nonisolated static let taskId = "BackCAPS.DelicaciaSphere.alerts"
    static let shared = Alerts()

    /// Opens the order or chat a tapped notification is about.
    var onOpen: ((Route) -> Void)? { didSet { openWaiting() } }
    private var waiting: Route?
    /// Shown from our server already, so the push with the same words is not shown again.
    private var fromServer: Set<[String]> = []

    /// Once a push has arrived, the pushes are enough.
    private var pushArrives: Bool {
        get { UserDefaults.standard.bool(forKey: "pushArrives") }
        set { UserDefaults.standard.set(newValue, forKey: "pushArrives") }
    }
    private var isChecking = false

    private var lastSeen: Int? {
        get { UserDefaults.standard.object(forKey: "lastAlert") as? Int }
        set { UserDefaults.standard.set(newValue, forKey: "lastAlert") }
    }

    func start() { UNUserNotificationCenter.current().delegate = self }

    /// Asked when the app first opens, never in the middle of an order. iPhone shows the question only once.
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
        guard seen != nil, !new.isEmpty else { return }
        if !pushArrives { pushArrives = await UNUserNotificationCenter.current().deliveredNotifications().contains { $0.request.trigger is UNPushNotificationTrigger } }
        guard !pushArrives else { return }
        for item in new.sorted(by: { $0.id < $1.id }) where !item.isRead {
            let content = UNMutableNotificationContent()
            content.title = item.title
            content.body = item.body ?? ""
            content.sound = .default
            fromServer.insert([content.title, content.body])
            if let number = item.orderNumber { content.userInfo = ["order_number": number]; content.threadIdentifier = number }
            try? await UNUserNotificationCenter.current().add(UNNotificationRequest(identifier: "alert-\(item.id)", content: content, trigger: nil))
        }
    }

    /// After signing out the next person starts fresh.
    func forget() {
        lastSeen = nil
        pushArrives = false
        fromServer = []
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

    // Not the `async` versions: they answer iOS on a background thread, and iOS then stops the app.

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, willPresent notification: UNNotification, withCompletionHandler done: @escaping (UNNotificationPresentationOptions) -> Void) {
        let content = notification.request.content
        let isPush = notification.request.trigger is UNPushNotificationTrigger
        let words = [content.title, content.body]
        DispatchQueue.main.async {
            if isPush { self.pushArrives = true }
            let isRepeat = isPush && self.fromServer.remove(words) != nil
            done(isRepeat ? [] : [.banner, .sound, .list])
        }
    }

    nonisolated func userNotificationCenter(_ center: UNUserNotificationCenter, didReceive response: UNNotificationResponse, withCompletionHandler done: @escaping () -> Void) {
        let content = response.notification.request.content
        let isPush = response.notification.request.trigger is UNPushNotificationTrigger
        let chat = (content.userInfo["conversation_id"] as? String).flatMap(Int.init)
        let order = content.userInfo["order_number"] as? String
        let title = content.title.replacingOccurrences(of: "Message from ", with: "")
        DispatchQueue.main.async {
            if isPush { self.pushArrives = true }
            self.waiting = chat.map { .chat(id: $0, title: title) } ?? order.map { .order($0) }
            self.openWaiting()
            done()
        }
    }

    private func openWaiting() {
        guard let route = waiting, let onOpen else { return }
        waiting = nil
        onOpen(route)
    }
}
