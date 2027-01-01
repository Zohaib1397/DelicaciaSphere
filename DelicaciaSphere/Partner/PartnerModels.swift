//
//  PartnerModels.swift
//  Delicacia Partner
//

import Foundation

struct Application: Codable { let status: String; let reason: String? }

// MARK: The shop

struct ShopHome: Codable {
    struct Shop: Codable { let name: String; let isOpen: Bool; let hasLocation: Bool; let hasHours: Bool; let orderTypes: [String]; let missingDrivers: String? }
    struct NewOrder: Codable, Identifiable { let id: Int; let orderNumber: String; let type: String; let totalPrice: String }
    struct Menu: Codable { let products: Int }
    struct Standing: Codable { let balance: String; let owes: String; let limit: String?; let isNearLimit: Bool; let isOverLimit: Bool }
    let shop: Shop
    let dues: ShopDues?
    let standing: Standing
    let menu: Menu
    let orderCounts: OrderCounts?
    let newOrders: [NewOrder]
}
struct OrderCounts: Codable { var pending = 0; var accepted = 0; var ready = 0 }

struct SalesReport: Codable {
    struct Period: Codable { let value: String; let label: String; let previousLabel: String }
    struct Totals: Codable { let sales: Double; let orders: Int }
    struct Point: Codable { let label: String; let shortLabel: String; let sales: Double }
    struct Rank: Codable { let name: String; let count: Int }
    let period: Period
    let periods: [ValueLabel]
    let totals: Totals
    let previous: Totals
    let series: [Point]
    let bestSellers: [Rank]
}

struct ShopOrder: Codable, Identifiable {
    let orderNumber: String
    let status: ValueLabel
    let deliveryType: ValueLabel
    let needsDriver: Bool?
    let isSelfDelivery: Bool?
    let isDriverLate: Bool?
    let customerName: String?
    let customerPhone: String?
    let itemSummary: String?
    let totalPrice: String
    let createdAt: String?
    // Details only
    let deliveryAddress: String?
    let tableNumber: String?
    let cancelReason: String?
    let additionalInfo: String?
    let driver: Order.Driver?
    let subtotal: String?
    let offerDiscount: String?
    let promoDiscount: String?
    let deliveryCost: String?
    let incomeTax: String?
    let serviceCharge: String?
    let items: [Order.Item]?
    var id: String { orderNumber }
}
struct ShopOrders: Codable { let counts: OrderCounts; let data: [ShopOrder]; let meta: PageMeta }
struct ShopOrderAnswer: Codable {
    struct Choice: Codable, Identifiable { let id: Int; let name: String; let isOnline: Bool; let hasJob: Bool }
    struct Split: Codable { let isFinal: Bool; let shop: Share }
    struct Share: Codable { let commission: String; let commissionPercent: String?; let keeps: String }
    let order: ShopOrder
    let actions: [String]
    let drivers: [Choice]
    let split: Split?
    let chats: [ChatThread]
}

struct ShopProduct: Codable, Identifiable {
    let id: Int
    let title: String
    let description: String?
    let imageUrl: String?
    let basePrice: String
    let preparationTimeMins: Int
    let isFreeDelivery: Bool
    var isActive: Bool
    let isArchived: Bool
    let vendorCategoryId: Int?
    let category: NamedChoice?
    let sizesCount: Int?
    let sizes: [PricedChoice]?
    let toppings: [PricedChoice]?
    let ingredientIds: [Int]?
    let drinkIds: [Int]?
}
struct ShopProductAnswer: Codable { let product: ShopProduct }
struct ShopExtra: Codable, Identifiable {
    let id: Int
    let name: String
    var isGlobal: Bool?
    var isActive: Bool?
    var imageUrl: String?
    var defaultPrice: String?
    var price: String?
    var volume: String?
    var drinkType: String?
    var title: String { [name, volume].compactMap { $0 }.joined(separator: " ") }
}
/// What a dish can be made of. Only what is switched on.
struct ProductChoices: Codable {
    let categories: [NamedChoice]
    var vendorCategories: [NamedChoice]
    var sizes: [ShopExtra]
    var ingredients: [ShopExtra]
    var toppings: [ShopExtra]
    var drinks: [ShopExtra]
}
struct ShopCategoryAnswer: Codable { let category: NamedChoice }
struct ShopExtraAnswer: Codable { let item: ShopExtra }

/// A banner of the shop, as its form needs it. Times are the platform's own clock, "2027-01-05T18:00".
struct ShopOffer: Codable, Identifiable, Hashable {
    var id = 0
    var type = "offer"
    var title = ""
    var subtitle: String?
    var style = "color"
    var pictureFit = "fill"
    var colorFrom: String?
    var colorTo: String?
    var gradientAngle = 135
    var textColor = "light"
    var textAlign = "left"
    var shadeStrength = "medium"
    var shadeColor: String?
    var imageUrl: String?
    var discountPercent: String?
    var targetType: String?
    var targetId: Int?
    var targetUrl: String?
    var sortOrder = 0
    var validFrom: String?
    var validTo: String?
    var hasEnded = false
    var isActive = true

    var banner: Banner {
        Banner(id: id, title: title, subtitle: subtitle, bannerImageUrl: imageUrl, discountPercent: discountPercent, href: "#", isExternal: targetType == "url", type: type, style: style, pictureFit: pictureFit, colorFrom: colorFrom, colorTo: colorTo,
               gradientAngle: gradientAngle, textColor: textColor, textAlign: textAlign, shadeStrength: shadeStrength, shadeColor: shadeColor)
    }
    func problem(hasPicture: Bool) -> String? {
        if title.trimmingCharacters(in: .whitespaces).isEmpty { return style == "picture" ? "Enter a name for this banner." : "Enter a title." }
        if style != "color", !hasPicture { return "Choose a picture for this banner." }
        if style == "color", colorFrom != nil, Theme.color(colorFrom) == nil || (colorTo != nil && Theme.color(colorTo) == nil) { return "Write a color like #c2410c." }
        if style == "background", shadeColor != nil, Theme.color(shadeColor) == nil { return "Write a color like #c2410c." }
        if type == "offer", let percent = discountPercent, !percent.isEmpty, !(1...100).contains(Double(percent) ?? 0) { return "Enter a discount from 1 to 100 percent." }
        if targetType == "product" || targetType == "category", targetId == nil { return "Choose what the banner points at." }
        if targetType == "url", targetUrl?.hasPrefix("https://") != true { return "Enter a web page address that starts with https://." }
        if let validFrom, let validTo, validTo < validFrom { return "The end must come after the start." }
        return nil
    }
    func body(removesPicture: Bool) -> [String: Any] {
        let isColor = style == "color", pointsAt = targetType == "product" || targetType == "category"
        let words = { (text: String?) -> Any in let t = (text ?? "").trimmingCharacters(in: .whitespaces); return t.isEmpty ? NSNull() : t }
        return ["type": type, "title": title.trimmingCharacters(in: .whitespaces), "subtitle": words(subtitle), "style": style, "picture_fit": pictureFit, "color_from": words(isColor ? colorFrom : nil), "color_to": words(isColor ? colorTo : nil), "gradient_angle": gradientAngle,
                "text_color": textColor, "text_align": textAlign, "shade_strength": shadeStrength, "shade_color": words(style == "background" ? shadeColor : nil), "discount_percent": words(type == "offer" ? discountPercent : nil),
                "target_type": words(targetType), "target_id": pointsAt ? targetId ?? NSNull() : NSNull(), "target_url": words(targetType == "url" ? targetUrl : nil), "valid_from": words(validFrom), "valid_to": words(validTo),
                "sort_order": sortOrder, "is_active": isActive, "remove_image": removesPicture] as [String: Any]
    }
}
struct ShopOfferAnswer: Codable { let offer: ShopOffer }
struct OfferTargets: Codable { let products: [NamedChoice]; let categories: [NamedChoice] }

struct ShopSettings: Codable {
    struct Day: Codable, Hashable { let day: String; var isOpen: Bool; var opens: String; var closes: String }
    struct Profile: Codable, Hashable {
        var shopName: String
        let logoUrl: String?
        let coverUrl: String?
        var phoneNumber: String?
        var address: String?
        var latitude: String?
        var longitude: String?
        var openingHours: [Day]
    }
    struct Mode: Codable, Identifiable { let value: String; let label: String; let isChosen: Bool; let isAllowed: Bool; let hint: String?; var id: String { value } }
    struct Kind: Codable { let value: String; let isOn: Bool; let isAllowed: Bool }
    struct Amounts: Codable, Hashable { let deliveryFlatCharge: String?; let deliveryBaseKm: String?; let deliveryBaseCharge: String?; let deliveryPerKmCharge: String? }
    struct Rates: Codable, Hashable { let type: String; let flatCharge: Double?; let baseKm: Double?; let baseCharge: Double?; let perKmCharge: Double? }
    struct Charge: Codable, Hashable { let type: String; let mayUseOwn: Bool; let amounts: Amounts; let platform: Rates }
    struct Delivery: Codable {
        let choices: [Mode]
        let orderTypes: [Kind]
        let takesOrders: Bool
        let isOverLimit: Bool
        let radiusKm: String?
        let defaultRadiusKm: Double
        let charge: Charge
        let hasPin: Bool
        let missingDrivers: String?
        var chosen: Mode? { choices.first { $0.isChosen && $0.isAllowed } }
    }
    let shop: Profile
    let delivery: Delivery
}

struct ShopReview: Codable, Identifiable { let id: Int; let customerName: String?; let rating: Int; let comment: String?; let reply: String?; let createdAt: String? }
struct ShopReviews: Codable { let rating: RatingSummary; let data: [ShopReview]; let meta: PageMeta }
struct ShopReviewAnswer: Codable { let review: ShopReview }

struct ShopDues: Codable { let kind: String; let state: String; let isLocked: Bool; let amount: String; let payBy: String?; let hasWaiting: Bool? }

struct OwnDriver: Codable, Identifiable { let id: Int; let name: String; let phoneNumber: String?; let vehicle: String?; let status: String; let rejectionReason: String?; let isActive: Bool; let isOnline: Bool; let cash: String }
struct OwnDrivers: Codable { let drivers: [OwnDriver]; let isAllowed: Bool; let isUsingOwnDrivers: Bool }

struct PaymentAccount: Codable, Identifiable { let id: Int; let typeLabel: String; let accountName: String; let accountNumber: String; let bankName: String?; let note: String?; var title: String { bankName ?? typeLabel } }
struct ShopPayment: Codable, Identifiable { let id: Int; let amount: String; let paidTo: String?; let hasReceipt: Bool; let status: String; let statusLabel: String; let note: String?; let createdAt: String? }
struct ShopPayments: Codable {
    struct Plan: Codable { let unit: String; let price: String; let endsAt: String?; let isEarly: Bool }
    struct Unfinished: Codable { let orderNumber: String; let status: String; let customerName: String?; let totalPrice: String }
    let dues: ShopDues?
    let plan: Plan?
    let statement: Statement?
    let accounts: [PaymentAccount]
    let unfinishedOrders: [Unfinished]
    let data: [ShopPayment]
    let meta: PageMeta
    /// Without a statement yet, the shop may pay a part of what it owes so far.
    var mayPayPart: Bool { dues?.kind == "commission" && statement == nil }
    var mayPay: Bool { dues != nil && dues?.hasWaiting != true && !Show.isZero(dues?.amount) }
}
struct Statement: Codable, Identifiable {
    let id: Int
    let from: String?
    let date: String
    let opensAt: String?
    let closesAt: String?
    let dueAt: String?
    let isOverdue: Bool
    let openingBalance: String
    let closingBalance: String
    let remaining: String
    let status: String
    let statusLabel: String
    var days: String { from != nil && from != date ? "\(Show.day(from)) to \(Show.day(date))" : Show.day(date) }
    /// Below zero when the shop owes the platform.
    var isOwed: Bool { closingBalance.hasPrefix("-") }
}
struct Statements: Codable { let isOn: Bool; let data: [Statement]; let meta: PageMeta }
struct StatementAnswer: Codable { struct Line: Codable { let label: String; let amount: String }; let statement: Statement; let lines: [Line]; let data: [WalletEntry]; let meta: PageMeta }
struct ShopWallet: Codable { let standing: ShopHome.Standing; let takesCommission: Bool; let commissionPercent: Double; let deliverySharePercent: Double; let data: [WalletEntry]; let meta: PageMeta }

// MARK: The driver

struct DriverHome: Codable { let isOnline: Bool; let isSystemDriver: Bool; let currentJob: DriverJob?; let offers: [DriverJob] }
struct DriverJob: Codable, Identifiable {
    struct Stop: Codable {
        let name: String?
        let phoneNumber: String?
        let phone: String?
        let address: String?
        let latitude: Double?
        let longitude: Double?
        let directionsUrl: String?
        var call: String? { phone ?? phoneNumber }
    }
    let id: Int
    let orderNumber: String
    let status: ValueLabel
    let itemCount: Int
    let totalPrice: String
    let note: String?
    let shop: Stop
    let customer: Stop
    let createdAt: String?
    let deliveredAt: String?
    let missingBalance: Double?
    var isRunning: Bool { ["ready", "picked_up"].contains(status.value) }
}
struct JobAnswer: Codable { let job: DriverJob; let sharesLocation: Bool; let chats: [ChatThread] }
struct DriverWallet: Codable {
    struct Balance: Codable { let balance: String; let held: String; let available: String }
    let standing: Balance
    let needsBalance: Bool
    let data: [WalletEntry]
    let meta: PageMeta
}
struct WalletEntry: Codable, Identifiable { let id: Int; let label: String; let amount: String; let balanceAfter: String; let orderNumber: String?; let note: String?; let createdAt: String? }
