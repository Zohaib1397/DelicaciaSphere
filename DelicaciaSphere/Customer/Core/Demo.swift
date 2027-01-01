//
//  Demo.swift
//  DelicaciaSphere
//
//  The offline demo of debug builds. Launch with `--demo` to see every screen with sample data,
//  or `--demo order` to open one. Nothing is sent to the server, so no order is placed.
//

#if DEBUG
import UIKit

enum Demo {
    static let isOn = ProcessInfo.processInfo.arguments.contains("--demo")
    /// The word after `--demo`: the screen to open.
    static var screen: String? {
        let arguments = ProcessInfo.processInfo.arguments
        guard let at = arguments.firstIndex(of: "--demo"), arguments.indices.contains(at + 1) else { return nil }
        return arguments[at + 1]
    }

    private static let answers: [String: Any] = {
        let read = { (text: String) in (try? JSONSerialization.jsonObject(with: Data(text.utf8))) as? [String: Any] ?? [:] }
        // The Partner app's demo is a shop, or a driver with `--driver`.
        let arguments = ProcessInfo.processInfo.arguments
        guard Bundle.main.bundleIdentifier?.hasSuffix("Partner") == true || arguments.contains("--partner") else { return read(demoAnswers) }
        return read(partnerAnswers)[arguments.contains("--driver") ? "driver" : "shop"] as? [String: Any] ?? [:]
    }()

    /// The exact path, or the pattern with `*` in place of one part of it.
    static func answer(_ method: String, _ path: String) throws -> Data {
        if path.hasSuffix("/receipt") {
            return UIGraphicsPDFRenderer(bounds: CGRect(x: 0, y: 0, width: 595, height: 842)).pdfData { $0.beginPage(); ("Sample receipt" as NSString).draw(at: CGPoint(x: 60, y: 60), withAttributes: [.font: UIFont.boldSystemFont(ofSize: 32)]) }
        }
        let parts = path.split(separator: "/")
        let match = answers["\(method) \(path)"] ?? answers.first { key, _ in
            guard key.hasPrefix(method + " ") else { return false }
            let pattern = key.dropFirst(method.count + 1).split(separator: "/")
            let isOpenEnded = pattern.last == "*" && method != "GET"
            return (pattern.count == parts.count || (isOpenEnded && parts.count > pattern.count)) && zip(pattern, parts).allSatisfy { $0 == "*" || $0 == $1 }
        }?.value
        guard let match else { return Data("{}".utf8) }
        return try JSONSerialization.data(withJSONObject: match)
    }

    /// Where `--demo <screen>` leads.
    static func route(_ screen: String?) -> (AppTab, [Route]) {
        switch screen {
        case "shop-orders": (.orders, [])
        case "shop-order", "job": (.home, [.order("DS-10482")])
        case "menu": (.menu, [])
        case "dish-edit": (.menu, [.dishEdit(17)])
        case "shop-profile": (.profile, [.shopProfile])
        case "shop-delivery": (.profile, [.shopDelivery])
        case "offers": (.menu, [.offers])
        case "offer-new": (.menu, [.offerEdit(nil)])
        case "extras": (.menu, [.extras])
        case "own-drivers": (.profile, [.ownDrivers])
        case "payments": (.profile, [.payments])
        case "shop-account": (.profile, [.shopAccount])
        case "statements": (.profile, [.statements])
        case "statement": (.profile, [.statement(5)])
        case "shop-reviews": (.home, [.shopReviews])
        case "jobs": (.jobs, [])
        case "wallet": (.profile, [.wallet])
        case "chats": (.chat, [])
        case "bucket": (.bucket, [])
        case "profile": (.profile, [])
        case "shop": (.home, [.shop("biryani-darbar-8")])
        case "dish": (.home, [.dish(shop: "biryani-darbar-8", id: 17)])
        case "shops": (.home, [.shops])
        case "reviews": (.home, [.reviews(slug: "biryani-darbar-8", name: "Biryani Darbar")])
        case "search": (.home, [.search])
        case "checkout": (.bucket, [.checkout])
        case "orders": (.profile, [.orders])
        case "order": (.profile, [.order("DS-10482")])
        case "review": (.profile, [.order("DS-10391")])
        case "track": (.profile, [.track("DS-10482")])
        case "chat": (.chat, [.chat(id: 31, title: "Hassaan Awan")])
        case "addresses": (.profile, [.addresses])
        case "favorites": (.profile, [.favorites])
        case "notifications": (.home, [.notifications])
        case "info": (.profile, [.personalInfo])
        case "help": (.profile, [.help])
        default: (.home, [])
        }
    }
}
#endif
