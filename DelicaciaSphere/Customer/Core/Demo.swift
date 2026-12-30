//
//  Demo.swift
//  DelicaciaSphere
//
//  The offline demo of debug builds. Launch with `--demo` to see every screen with sample data,
//  or `--demo order` to open one. Nothing is sent to the server, so no order is placed.
//

#if DEBUG
import Foundation

enum Demo {
    static let isOn = ProcessInfo.processInfo.arguments.contains("--demo")
    /// The word after `--demo`: the screen to open.
    static var screen: String? {
        let arguments = ProcessInfo.processInfo.arguments
        guard let at = arguments.firstIndex(of: "--demo"), arguments.indices.contains(at + 1) else { return nil }
        return arguments[at + 1]
    }

    private static let answers = (try? JSONSerialization.jsonObject(with: Data(demoAnswers.utf8))) as? [String: Any] ?? [:]

    /// The exact path, or the pattern with `*` in place of one part of it.
    static func answer(_ method: String, _ path: String) throws -> Data {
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
