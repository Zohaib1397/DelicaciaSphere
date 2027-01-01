//
//  APIModels.swift
//  DelicaciaSphere
//
//  What the Delicacia Sphere API answers. Money is text with two decimals and is
//  only ever shown, never added up in the app.
//

import Foundation

struct AppConfig: Codable {
    struct Live: Codable { let key: String; let host: String; let port: Int; let useTls: Bool }
    struct Push: Codable { let isOn: Bool }
    let timezone: String
    let currency: String
    let colorScheme: String
    let live: Live?
    var push: Push?
}

struct AccountUser: Codable, Identifiable {
    let id: Int
    let fullName: String
    let email: String
    let isEmailVerified: Bool?
    let phoneNumber: String?
    let avatarUrl: String?
    let role: String
}

struct AuthToken: Codable { let token: String; let user: AccountUser }
struct MeAnswer: Codable { let user: AccountUser; let needsEmailVerification: Bool?; var isApproved: Bool? }
struct GuestAnswer: Codable { let guestToken: String }
struct MessageAnswer: Codable { let message: String }
struct ListAnswer<T: Codable>: Codable { let data: [T] }

struct PageMeta: Codable { let currentPage: Int; let lastPage: Int }
struct PagedAnswer<T: Codable>: Codable { let data: [T]; let meta: PageMeta }

struct MenuCategory: Codable, Identifiable, Hashable { let id: Int; let name: String; let imageUrl: String? }

struct ShopCard: Codable, Identifiable, Hashable {
    let id: Int
    let name: String
    let slug: String
    let logoUrl: String?
    let coverUrl: String?
    let address: String?
    let isOpen: Bool
    let rating: String?
    let reviewCount: Int
    let fromPrice: String?
    let distanceKm: Double?
    let isTooFar: Bool
    let takesPickup: Bool
}

struct DishCard: Codable, Identifiable, Hashable {
    struct Shop: Codable, Hashable { let name: String; let slug: String; let distanceKm: Double?; let isTooFar: Bool? }
    let id: Int
    let title: String
    let imageUrl: String?
    let price: String
    let hasSizes: Bool
    let preparationTimeMins: Int?
    let shop: Shop
}

/// An offer or promotion in one of three styles: only a picture, a picture behind the words, or colors behind them.
struct Banner: Codable, Identifiable, Hashable {
    let id: Int
    var title: String
    var subtitle: String?
    var bannerImageUrl: String?
    var discountPercent: String?
    var href: String?
    var isExternal: Bool?
    var type: String?
    var style: String?
    var pictureFit: String?
    var colorFrom: String?
    var colorTo: String?
    var gradientAngle: Int?
    var textColor: String?
    var textAlign: String?
    var shadeStrength: String?
    var shadeColor: String?
}

struct HomeAnswer: Codable {
    let categories: [MenuCategory]
    let offers: [Banner]
    let shops: [ShopCard]
    let dishes: [DishCard]
    let favoriteIds: [Int]
}

struct SearchResults: Codable { let shops: [ShopCard]; let dishes: [DishCard]; let favoriteIds: [Int]? }

struct PricedChoice: Codable, Identifiable, Hashable { let id: Int; let name: String; let price: String }
struct NamedChoice: Codable, Identifiable, Hashable { let id: Int; let name: String }
struct MenuDrink: Codable, Identifiable, Hashable { let id: Int; let name: String; let volume: String?; let price: String; let imageUrl: String? }

struct MenuProduct: Codable, Identifiable, Hashable {
    let id: Int
    let title: String
    let description: String?
    let imageUrl: String?
    let price: String
    let offerPercent: String?
    let preparationTimeMins: Int?
    let isFreeDelivery: Bool
    let sizes: [PricedChoice]
    let toppings: [PricedChoice]
    let ingredients: [NamedChoice]
    let drinks: [MenuDrink]
}

struct ValueLabel: Codable, Hashable { let value: String; let label: String }

struct ShopDetail: Codable {
    struct Hours: Codable, Hashable { let day: String; let isOpen: Bool; let opens: String?; let closes: String? }
    let id: Int
    let name: String
    let slug: String
    let logoUrl: String?
    let coverUrl: String?
    let address: String?
    let phoneNumber: String?
    let isOpen: Bool
    let openingHours: [Hours]
    let orderTypes: [ValueLabel]
    let distanceKm: Double?
    let isTooFar: Bool
}

struct RatingSummary: Codable { let average: String?; let count: Int; let stars: [String: Int]? }

struct Review: Codable, Identifiable {
    let id: Int
    let customerName: String
    let rating: Int
    let comment: String?
    let reply: String?
    let createdAt: String?
}

struct ShopAnswer: Codable {
    struct MenuSection: Codable, Identifiable { let key: String; let title: String; let products: [MenuProduct]; var id: String { key } }
    let shop: ShopDetail
    let sections: [MenuSection]
    let offers: [Banner]
    let drinks: [MenuDrink]
    let rating: RatingSummary
    let reviews: [Review]
    let favoriteIds: [Int]
}

struct ReviewsAnswer: Codable { let data: [Review]; let rating: RatingSummary; let meta: PageMeta }

struct BucketLine: Codable, Identifiable {
    struct Drink: Codable, Hashable { let id: Int; let name: String; let quantity: Int; let price: String }
    struct Offer: Codable { let title: String?; let percent: String?; let amount: String? }
    let id: Int
    let kind: String
    let title: String
    let imageUrl: String?
    let sizeName: String?
    let quantity: Int
    let unitPrice: String
    let toppings: [PricedChoice]
    let drinks: [Drink]
    let leftOut: [NamedChoice]
    let note: String?
    let total: String
    let isAvailable: Bool
    let problem: String?
    let offer: Offer?

    /// "Large, Extra Cheese, no Onion, 1x Cola"
    var details: String {
        var parts: [String] = []
        if let sizeName { parts.append(sizeName) }
        parts += toppings.map(\.name)
        parts += leftOut.map { "no \($0.name)" }
        parts += drinks.map { "\($0.quantity)x \($0.name)" }
        return parts.joined(separator: ", ")
    }
}

struct Bucket: Codable {
    struct Shop: Codable { let id: Int; let name: String; let slug: String; let isOpen: Bool; let isTooFar: Bool? }
    struct Promo: Codable { let code: String; let problem: String? }
    let shop: Shop?
    let deliveryType: String
    let orderTypes: [String]
    let lines: [BucketLine]
    let promo: Promo?
    let subtotal: String
    let offerDiscount: String
    let discount: String
    let deliveryCost: String
    let isFreeDelivery: Bool
    let isDeliveryEstimate: Bool
    let incomeTax: String
    let serviceCharge: String
    let total: String
    let minOrderAmount: String
    let problems: [String]
    let canCheckout: Bool
    let itemCount: Int
}
struct BucketAnswer: Codable { let bucket: Bucket }

struct Address: Codable, Identifiable, Hashable {
    let id: Int
    let label: String
    let addressDetails: String
    let houseApartmentNo: String?
    let street: String?
    let postalCode: String?
    let latitude: Double?
    let longitude: Double?
    let isDefault: Bool
}
struct AddressAnswer: Codable { let address: Address }

struct CheckoutInfo: Codable {
    struct Customer: Codable { let name: String?; let phone: String? }
    struct ShopArea: Codable { let latitude: Double; let longitude: Double; let radiusKm: Double }
    let bucket: Bucket
    let addresses: [Address]
    let customer: Customer?
    let shopArea: ShopArea?
    let needsPin: Bool
}

struct Order: Codable, Identifiable {
    struct Shop: Codable { let name: String; let slug: String?; let phoneNumber: String?; let address: String? }
    struct Driver: Codable { let id: Int; let name: String; let phone: String? }
    struct Step: Codable, Identifiable { let id: Int; let status: String; let label: String; let note: String?; let at: String? }
    struct Item: Codable, Identifiable {
        let id: Int
        let title: String
        let imageUrl: String?
        let sizeName: String?
        let quantity: Int
        let totalPrice: String
        let note: String?
        let toppings: [Extra]?
        let drinks: [Extra]?
        let leftOut: [String]?

        var details: String {
            var parts: [String] = []
            if let sizeName { parts.append(sizeName) }
            parts += (toppings ?? []).compactMap(\.name)
            parts += (leftOut ?? []).map { "no \($0)" }
            parts += (drinks ?? []).compactMap { d in d.name.map { "\(d.quantity ?? 1)x \($0)" } }
            return parts.joined(separator: ", ")
        }
    }
    struct Extra: Codable { let name: String?; let quantity: Int? }

    let orderNumber: String
    let status: ValueLabel
    let deliveryType: ValueLabel
    let needsDriver: Bool?
    let shop: Shop?
    let itemCount: Int?
    let itemSummary: String?
    let totalPrice: String
    let createdAt: String?
    // Details only
    let deliveryAddress: String?
    let tableNumber: String?
    let cancelReason: String?
    let additionalInfo: String?
    let estimatedDeliveryMins: Int?
    let driver: Driver?
    let timeline: [Step]?
    let subtotal: String?
    let offerDiscount: String?
    let promoDiscount: String?
    let deliveryCost: String?
    let incomeTax: String?
    let serviceCharge: String?
    let review: Review?
    let items: [Item]?

    var id: String { orderNumber }
    var isRunning: Bool { !["delivered", "cancelled"].contains(status.value) }
}

struct ChatThread: Codable, Identifiable, Hashable {
    let id: Int
    let kind: String?
    let title: String
    let unread: Int?
    let canWrite: Bool?
    let notice: String?
    // Only in the list of all chats
    var orderNumber: String?
    var lastMessage: String?
    var lastMessageAt: String?
}

struct Faq: Codable, Identifiable, Hashable { let id: Int; let question: String; let answer: String }
struct UserAnswer: Codable { let user: AccountUser }

struct Tracking: Codable {
    struct Point: Codable { let latitude: Double; let longitude: Double }
    let driver: Point?
    let shop: Point?
    let destination: Point?
}

struct OrderAnswer: Codable {
    let order: Order
    let canCancel: Bool
    let canReview: Bool
    let chats: [ChatThread]
    let tracking: Tracking?
}
struct OrderOnly: Codable { let order: Order }

struct SupportAnswer: Codable {
    struct Conversation: Codable { let id: Int; let title: String }
    let conversation: Conversation
}
struct ChatMessage: Codable, Identifiable { let id: Int; let text: String; let isMine: Bool; let from: String; let sentAt: String }
struct MessagesAnswer: Codable { let messages: [ChatMessage]; let hasOlder: Bool; let title: String; let notice: String? }

struct AppNotification: Codable, Identifiable {
    let id: Int
    let title: String
    let body: String?
    let type: String?
    let orderNumber: String?
    let isRead: Bool
    let createdAt: String?
}
struct UnreadCounts: Codable { var notifications: Int; var chats: Int }
struct MapAddressAnswer: Codable { let address: String? }

// MARK: - Showing values

enum Show {
    /// "1250.00" -> "Rs. 1,250"
    static func money(_ text: String) -> String {
        if text.hasPrefix("-"), !isZero(text) { return "– " + money(String(text.dropFirst())) }
        guard let value = Decimal(string: text, locale: Locale(identifier: "en_US_POSIX")) else { return "Rs. \(text)" }
        let f = NumberFormatter()
        f.locale = Locale(identifier: "en_US")
        f.numberStyle = .decimal
        f.minimumFractionDigits = text.hasSuffix(".00") || !text.contains(".") ? 0 : 2
        f.maximumFractionDigits = 2
        return "Rs. " + (f.string(from: value as NSDecimalNumber) ?? text)
    }

    static func isZero(_ text: String?) -> Bool {
        guard let text, let value = Decimal(string: text) else { return true }
        return value == 0
    }

    static func date(_ iso: String?) -> Date? {
        guard let iso else { return nil }
        let f = ISO8601DateFormatter()
        if let d = f.date(from: iso) { return d }
        f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return f.date(from: iso)
    }

    /// A plain date such as 2026-12-31.
    static func day(_ date: String?) -> String {
        let parts = (date ?? "").split(separator: "-").compactMap { Int($0) }
        guard parts.count == 3, let d = Calendar(identifier: .gregorian).date(from: DateComponents(year: parts[0], month: parts[1], day: parts[2])) else { return "" }
        return d.formatted(.dateTime.day().month(.abbreviated).year())
    }
    /// The last whole day before a time limit, which the server gives as the midnight after it.
    static func lastDay(_ iso: String?, _ zone: String?) -> String {
        guard let d = date(iso) else { return "" }
        var style = Date.FormatStyle.dateTime.day().month(.abbreviated).year()
        style.timeZone = zone.flatMap { TimeZone(identifier: $0) } ?? .current
        return d.addingTimeInterval(-1).formatted(style)
    }
    static func when(_ iso: String?) -> String {
        guard let d = date(iso) else { return "" }
        return Calendar.current.isDateInToday(d)
            ? d.formatted(date: .omitted, time: .shortened)
            : d.formatted(.dateTime.day().month(.abbreviated).hour().minute())
    }

    static func distance(_ km: Double?) -> String? { km.map { String(format: "%.1f km", $0) } }

    static func deliveryType(_ value: String) -> String {
        switch value {
        case "delivery": "Home delivery"
        case "dine_in": "Dine in"
        case "pickup": "Takeaway"
        default: value.capitalized
        }
    }

    /// Pictures name their smaller copies in `?copies=400,800,1200`: `name-400.webp` beside `name.jpg`.
    static func image(_ url: String?, width: Int) -> URL? {
        guard let url else { return nil }
        guard var parts = URLComponents(string: url),
              let copies = parts.queryItems?.first(where: { $0.name == "copies" })?.value else { return URL(string: url) }
        let widths = copies.split(separator: ",").compactMap { Int($0) }.sorted()
        guard let best = widths.first(where: { $0 >= width }) ?? widths.last,
              let dot = parts.path.lastIndex(of: ".") else { return URL(string: url) }
        parts.path = parts.path[..<dot] + "-\(best).webp"
        parts.queryItems = nil
        return parts.url
    }
}
