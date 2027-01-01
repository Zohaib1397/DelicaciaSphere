package com.backcaps.delicaciasphere.partner

import com.backcaps.delicaciasphere.core.*
import kotlinx.serialization.Serializable

@Serializable data class Application(val status: String, val reason: String? = null)

// The shop

@Serializable data class ShopHome(val shop: Shop, val dues: Dues? = null, val standing: Standing, val menu: Menu, val orderCounts: OrderCounts? = null, val newOrders: List<NewOrder> = emptyList()) {
    @Serializable data class Shop(val name: String, val logoUrl: String? = null, val isOpen: Boolean, val hasLocation: Boolean, val hasHours: Boolean, val orderTypes: List<String> = emptyList(), val missingDrivers: String? = null)
    @Serializable data class Menu(val products: Int, val activeProducts: Int, val offers: Int, val activeOffers: Int)
    @Serializable data class NewOrder(val id: Int, val orderNumber: String, val type: String, val totalPrice: String)
}
@Serializable data class OrderCounts(val pending: Int = 0, val accepted: Int = 0, val ready: Int = 0)
@Serializable data class Dues(val kind: String, val state: String, val isLocked: Boolean, val amount: String, val payBy: String? = null, val hasWaiting: Boolean = false)
@Serializable data class Standing(val balance: String, val owes: String, val limit: String? = null, val isNearLimit: Boolean = false, val isOverLimit: Boolean = false)

@Serializable data class Report(val period: Period, val periods: List<ValueLabel>, val totals: Totals, val previous: Totals, val series: List<Point>, val bestSellers: List<Rank> = emptyList()) {
    @Serializable data class Period(val value: String, val label: String, val previousLabel: String)
    @Serializable data class Totals(val sales: Double, val orders: Int, val average: Double, val customers: Int)
    @Serializable data class Point(val label: String, val shortLabel: String, val sales: Double, val orders: Int)
    @Serializable data class Rank(val name: String, val count: Int, val sales: Double)
}

@Serializable data class ShopOrder(
    val orderNumber: String, val status: ValueLabel, val deliveryType: ValueLabel, val needsDriver: Boolean = false, val isSelfDelivery: Boolean = false, val isDriverLate: Boolean = false,
    val customerName: String? = null, val customerPhone: String? = null, val itemCount: Int = 0, val itemSummary: String? = null, val totalPrice: String, val createdAt: String? = null,
    val deliveryAddress: String? = null, val tableNumber: String? = null, val cancelReason: String? = null, val additionalInfo: String? = null, val driver: Order.Driver? = null,
    val subtotal: String? = null, val offerDiscount: String? = null, val promoDiscount: String? = null, val deliveryCost: String? = null, val incomeTax: String? = null, val serviceCharge: String? = null,
    val items: List<Order.Item> = emptyList(),
)
@Serializable data class ShopOrders(val counts: OrderCounts = OrderCounts(), val data: List<ShopOrder>, val meta: PageMeta)
@Serializable data class ShopOrderAnswer(val order: ShopOrder, val actions: List<String> = emptyList(), val drivers: List<Choice> = emptyList(), val split: Split? = null, val chats: List<ChatThread> = emptyList()) {
    @Serializable data class Choice(val id: Int, val name: String, val isOnline: Boolean = false, val hasJob: Boolean = false)
    @Serializable data class Split(val isFinal: Boolean, val shop: Share)
    @Serializable data class Share(val food: String, val offer: String, val tax: String, val commission: String, val commissionPercent: String? = null, val delivery: String, val deliveryShare: String, val keeps: String)
}

@Serializable data class ShopProduct(
    val id: Int, val title: String, val description: String? = null, val imageUrl: String? = null, val basePrice: String, val preparationTimeMins: Int = 15, val isFreeDelivery: Boolean = false,
    val isActive: Boolean, val isArchived: Boolean = false, val vendorCategoryId: Int? = null, val category: IdName? = null, val sizesCount: Int = 0,
    val sizes: List<PricedChoice> = emptyList(), val toppings: List<PricedChoice> = emptyList(), val ingredientIds: List<Int> = emptyList(), val drinkIds: List<Int> = emptyList(),
)
@Serializable data class ShopProductAnswer(val product: ShopProduct)
@Serializable data class IdName(val id: Int, val name: String)
@Serializable data class ShopExtra(val id: Int, val name: String, val isGlobal: Boolean = true, val isActive: Boolean = true, val imageUrl: String? = null, val drinkType: String? = null, val defaultPrice: String? = null, val price: String? = null, val volume: String? = null) {
    val title get() = listOfNotNull(name, volume).joinToString(" ")
}
/** What a dish can be made of. Only what is switched on. */
@Serializable data class ProductChoices(val categories: List<IdName>, val vendorCategories: List<IdName> = emptyList(), val sizes: List<ShopExtra> = emptyList(), val ingredients: List<ShopExtra> = emptyList(), val toppings: List<ShopExtra> = emptyList(), val drinks: List<ShopExtra> = emptyList())
@Serializable data class ShopCategoryAnswer(val category: IdName)
@Serializable data class ShopExtraAnswer(val item: ShopExtra)

/** A banner of the shop, as its form needs it. Times are the platform's own clock, "2027-01-05T18:00". */
@Serializable data class ShopOffer(
    val id: Int, val type: String, val title: String, val subtitle: String? = null, val style: String = "color", val pictureFit: String = "fill", val colorFrom: String? = null, val colorTo: String? = null, val gradientAngle: Int = 135,
    val textColor: String = "light", val textAlign: String = "left", val shadeStrength: String = "medium", val shadeColor: String? = null, val imageUrl: String? = null, val discountPercent: String? = null,
    val targetType: String? = null, val targetId: Int? = null, val targetUrl: String? = null, val sortOrder: Int = 0, val validFrom: String? = null, val validTo: String? = null, val hasEnded: Boolean = false, val isActive: Boolean = true,
) {
    fun banner() = Banner(id, title, subtitle, imageUrl, "#", targetType == "url", type, style, pictureFit, colorFrom, colorTo, gradientAngle, textColor, textAlign, shadeStrength, shadeColor, discountPercent)
}
@Serializable data class ShopOfferAnswer(val offer: ShopOffer)
@Serializable data class OfferTargets(val products: List<IdName> = emptyList(), val categories: List<IdName> = emptyList())

@Serializable data class ShopSettings(val shop: Profile, val delivery: Delivery) {
    @Serializable data class Profile(val shopName: String, val logoUrl: String? = null, val coverUrl: String? = null, val phoneNumber: String? = null, val address: String? = null, val latitude: String? = null, val longitude: String? = null, val openingHours: List<Day> = emptyList())
    @Serializable data class Day(val day: String, val isOpen: Boolean, val opens: String, val closes: String)
    @Serializable data class Delivery(
        val choices: List<Mode>, val orderTypes: List<Type>, val takesOrders: Boolean, val isOverLimit: Boolean = false, val radiusKm: String? = null, val defaultRadiusKm: Double, val charge: Charge,
        val hasPin: Boolean, val missingDrivers: String? = null,
    ) { val chosen get() = choices.find { it.isChosen && it.isAllowed } }
    @Serializable data class Mode(val value: String, val label: String, val isChosen: Boolean, val isAllowed: Boolean, val isLocked: Boolean = false, val hint: String? = null)
    @Serializable data class Type(val value: String, val isOn: Boolean, val isAllowed: Boolean)
    @Serializable data class Charge(val type: String, val mayUseOwn: Boolean, val amounts: Amounts = Amounts(), val platform: Rates)
    @Serializable data class Amounts(val deliveryFlatCharge: String? = null, val deliveryBaseKm: String? = null, val deliveryBaseCharge: String? = null, val deliveryPerKmCharge: String? = null)
    @Serializable data class Rates(val type: String, val flatCharge: Double = 0.0, val baseKm: Double = 0.0, val baseCharge: Double = 0.0, val perKmCharge: Double = 0.0)
}

@Serializable data class ShopReview(val id: Int, val customerName: String? = null, val orderNumber: String? = null, val rating: Int, val comment: String? = null, val reply: String? = null, val createdAt: String? = null)
@Serializable data class ShopReviews(val rating: RatingSummary, val data: List<ShopReview>, val meta: PageMeta)
@Serializable data class ShopReviewAnswer(val review: ShopReview)

@Serializable data class OwnDriver(val id: Int, val name: String, val email: String? = null, val phoneNumber: String? = null, val vehicle: String? = null, val status: String, val rejectionReason: String? = null, val isActive: Boolean, val isOnline: Boolean = false, val cash: String = "0.00")
@Serializable data class OwnDrivers(val drivers: List<OwnDriver>, val isAllowed: Boolean, val isUsingOwnDrivers: Boolean)

@Serializable data class PaymentAccount(val id: Int, val typeLabel: String, val accountName: String, val accountNumber: String, val bankName: String? = null, val note: String? = null) { val title get() = bankName ?: typeLabel }
@Serializable data class ShopPayment(val id: Int, val amount: String, val paidTo: String? = null, val transactionNumber: String? = null, val hasReceipt: Boolean = false, val status: String, val statusLabel: String, val note: String? = null, val createdAt: String? = null)
@Serializable data class ShopPayments(val dues: Dues? = null, val plan: Plan? = null, val statement: Statement? = null, val accounts: List<PaymentAccount> = emptyList(), val unfinishedOrders: List<Unfinished> = emptyList(), val data: List<ShopPayment> = emptyList(), val meta: PageMeta) {
    @Serializable data class Plan(val unit: String, val price: String, val stateLabel: String? = null, val endsAt: String? = null, val periodCount: Int = 1, val isEarly: Boolean = false)
    @Serializable data class Unfinished(val orderNumber: String, val status: String, val customerName: String? = null, val totalPrice: String)
    /** Without a statement yet, the shop may pay a part of what it owes so far. */
    val mayPayPart get() = dues?.kind == "commission" && statement == null
    val mayPay get() = dues != null && !dues.hasWaiting && !Show.isZero(dues.amount)
}
@Serializable data class Statement(val id: Int, val from: String? = null, val date: String, val opensAt: String? = null, val closesAt: String? = null, val dueAt: String? = null, val isOverdue: Boolean = false, val openingBalance: String, val closingBalance: String, val remaining: String, val status: String, val statusLabel: String, val settledAt: String? = null) {
    val days get() = if (from != null && from != date) "${Show.day(from)} to ${Show.day(date)}" else Show.day(date)
    /** Below zero when the shop owes the platform. */
    val isOwed get() = closingBalance.startsWith("-")
}
@Serializable data class Statements(val isOn: Boolean, val data: List<Statement>, val meta: PageMeta)
@Serializable data class StatementAnswer(val statement: Statement, val lines: List<Line>, val data: List<WalletEntry> = emptyList(), val meta: PageMeta) { @Serializable data class Line(val label: String, val amount: String) }
@Serializable data class ShopWallet(val standing: Standing, val takesCommission: Boolean = false, val commissionPercent: Double = 0.0, val deliverySharePercent: Double = 0.0, val data: List<WalletEntry>, val meta: PageMeta)

// The driver

@Serializable data class DriverHome(val isOnline: Boolean, val isSystemDriver: Boolean, val currentJob: Job? = null, val offers: List<Job> = emptyList())
@Serializable data class OnlineAnswer(val isOnline: Boolean)
@Serializable data class Job(
    val id: Int, val orderNumber: String, val status: ValueLabel, val itemCount: Int = 0, val totalPrice: String, val note: String? = null,
    val shop: Stop, val customer: Stop, val createdAt: String? = null, val deliveredAt: String? = null, val missingBalance: Double? = null,
) {
    @Serializable data class Stop(val name: String? = null, val phoneNumber: String? = null, val phone: String? = null, val address: String? = null, val latitude: Double? = null, val longitude: Double? = null, val directionsUrl: String? = null) {
        val call get() = phone ?: phoneNumber
        val point get() = if (latitude != null && longitude != null) Point(latitude, longitude) else null
    }
    val isRunning get() = status.value == "ready" || status.value == "picked_up"
}
@Serializable data class JobAnswer(val job: Job, val sharesLocation: Boolean = false, val chats: List<ChatThread> = emptyList())
@Serializable data class DriverWallet(val standing: Balance, val isSystemDriver: Boolean = false, val needsBalance: Boolean = false, val data: List<WalletEntry>, val meta: PageMeta) {
    @Serializable data class Balance(val balance: String, val held: String, val available: String)
}
@Serializable data class WalletEntry(val id: Int, val label: String, val amount: String, val balanceAfter: String, val orderNumber: String? = null, val note: String? = null, val createdAt: String? = null)
