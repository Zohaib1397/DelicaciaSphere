package com.backcaps.delicaciasphere.core

import kotlinx.serialization.Serializable

// What the Delicacia Sphere API answers. Money is text and only ever shown, never added up in the app.

@Serializable data class AppConfig(val timezone: String = "Asia/Karachi", val currency: String = "PKR", val colorScheme: String = "blue", val live: Live? = null, val push: Push? = null) {
    @Serializable data class Live(val key: String, val host: String, val port: Int, val useTls: Boolean)
    @Serializable data class Push(val isOn: Boolean = false)
}

@Serializable data class AccountUser(val id: Int, val fullName: String, val email: String, val phoneNumber: String? = null, val avatarUrl: String? = null, val role: String)
@Serializable data class AuthToken(val token: String, val user: AccountUser)
@Serializable data class MeAnswer(val user: AccountUser, val needsEmailVerification: Boolean = false, val isApproved: Boolean = true)
@Serializable data class GuestAnswer(val guestToken: String)
@Serializable data class MessageAnswer(val message: String)
@Serializable data class ListAnswer<T>(val data: List<T>)
@Serializable data class PageMeta(val currentPage: Int, val lastPage: Int)
@Serializable data class PagedAnswer<T>(val data: List<T>, val meta: PageMeta)

@Serializable data class MenuCategory(val id: Int, val name: String, val imageUrl: String? = null)
@Serializable data class ShopCard(
    val id: Int, val name: String, val slug: String, val logoUrl: String? = null, val coverUrl: String? = null, val address: String? = null,
    val isOpen: Boolean, val rating: String? = null, val reviewCount: Int = 0, val fromPrice: String? = null,
    val distanceKm: Double? = null, val isTooFar: Boolean = false, val takesPickup: Boolean = false,
)
@Serializable data class DishCard(
    val id: Int, val title: String, val imageUrl: String? = null, val price: String, val hasSizes: Boolean = false,
    val preparationTimeMins: Int? = null, val shop: Shop,
) { @Serializable data class Shop(val name: String, val slug: String) }
/** An offer or promotion in one of three styles: only a picture, a picture behind the words, or colors behind them. */
@Serializable data class Banner(
    val id: Int, val title: String, val subtitle: String? = null, val bannerImageUrl: String? = null, val href: String? = null, val isExternal: Boolean = false, val type: String = "offer", val style: String = "color",
    val pictureFit: String = "fill", val colorFrom: String? = null, val colorTo: String? = null, val gradientAngle: Int = 135, val textColor: String = "light", val textAlign: String = "left",
    val shadeStrength: String = "medium", val shadeColor: String? = null, val discountPercent: String? = null,
)
@Serializable data class HomeAnswer(val categories: List<MenuCategory>, val offers: List<Banner>, val shops: List<ShopCard>, val dishes: List<DishCard>, val favoriteIds: List<Int> = emptyList())
@Serializable data class SearchResults(val shops: List<ShopCard>, val dishes: List<DishCard>, val favoriteIds: List<Int> = emptyList())

@Serializable data class PricedChoice(val id: Int, val name: String, val price: String)
@Serializable data class NamedChoice(val id: Int, val name: String)
@Serializable data class MenuDrink(val id: Int, val name: String, val volume: String? = null, val price: String, val imageUrl: String? = null) {
    val fullName get() = listOfNotNull(name, volume).joinToString(" · ")
}
@Serializable data class MenuProduct(
    val id: Int, val title: String, val description: String? = null, val imageUrl: String? = null, val price: String, val offerPercent: String? = null,
    val preparationTimeMins: Int? = null, val isFreeDelivery: Boolean = false, val sizes: List<PricedChoice> = emptyList(),
    val toppings: List<PricedChoice> = emptyList(), val ingredients: List<NamedChoice> = emptyList(), val drinks: List<MenuDrink> = emptyList(),
)
@Serializable data class ValueLabel(val value: String, val label: String)
@Serializable data class ShopDetail(
    val id: Int, val name: String, val slug: String, val logoUrl: String? = null, val coverUrl: String? = null, val address: String? = null,
    val isOpen: Boolean, val openingHours: List<Hours> = emptyList(), val orderTypes: List<ValueLabel> = emptyList(),
    val distanceKm: Double? = null, val isTooFar: Boolean = false,
) { @Serializable data class Hours(val day: String, val isOpen: Boolean, val opens: String? = null, val closes: String? = null) }
@Serializable data class RatingSummary(val average: String? = null, val count: Int = 0, val stars: Map<String, Int> = emptyMap())
@Serializable data class Review(val id: Int, val customerName: String, val rating: Int, val comment: String? = null, val reply: String? = null, val createdAt: String? = null)
@Serializable data class MenuSection(val key: String, val title: String, val products: List<MenuProduct>)
@Serializable data class ShopAnswer(val shop: ShopDetail, val sections: List<MenuSection>, val offers: List<Banner> = emptyList(), val drinks: List<MenuDrink> = emptyList(), val rating: RatingSummary, val favoriteIds: List<Int> = emptyList()) {
    fun dish(id: Int) = sections.firstNotNullOfOrNull { s -> s.products.find { it.id == id } }
}
@Serializable data class ReviewsAnswer(val data: List<Review>, val rating: RatingSummary, val meta: PageMeta)

@Serializable data class BucketLine(
    val id: Int, val kind: String = "product", val title: String, val imageUrl: String? = null, val sizeName: String? = null, val quantity: Int,
    val toppings: List<PricedChoice> = emptyList(), val drinks: List<Drink> = emptyList(), val leftOut: List<NamedChoice> = emptyList(),
    val note: String? = null, val total: String, val problem: String? = null, val offer: Offer? = null,
) {
    @Serializable data class Drink(val id: Int, val name: String, val quantity: Int)
    @Serializable data class Offer(val title: String? = null, val percent: String? = null)
    /** "Large, Extra Cheese, no Onion, 1x Cola" */
    val details get() = (listOfNotNull(sizeName) + toppings.map { it.name } + leftOut.map { "no ${it.name}" } + drinks.map { "${it.quantity}x ${it.name}" }).joinToString(", ")
}
@Serializable data class Bucket(
    val shop: Shop? = null, val deliveryType: String, val orderTypes: List<String> = emptyList(), val lines: List<BucketLine> = emptyList(), val promo: Promo? = null,
    val subtotal: String, val offerDiscount: String, val discount: String, val deliveryCost: String, val isFreeDelivery: Boolean = false,
    val isDeliveryEstimate: Boolean = false, val incomeTax: String, val serviceCharge: String, val total: String,
    val problems: List<String> = emptyList(), val canCheckout: Boolean = false, val itemCount: Int = 0,
) {
    @Serializable data class Shop(val id: Int, val name: String, val slug: String)
    @Serializable data class Promo(val code: String, val problem: String? = null)
}
@Serializable data class BucketAnswer(val bucket: Bucket)

@Serializable data class Address(
    val id: Int, val label: String, val addressDetails: String, val houseApartmentNo: String? = null, val street: String? = null,
    val postalCode: String? = null, val latitude: Double? = null, val longitude: Double? = null, val isDefault: Boolean = false,
)
@Serializable data class AddressAnswer(val address: Address)
@Serializable data class CheckoutInfo(val bucket: Bucket, val addresses: List<Address> = emptyList(), val customer: Customer? = null, val shopArea: ShopArea? = null, val needsPin: Boolean = true) {
    @Serializable data class Customer(val name: String? = null, val phone: String? = null)
}
@Serializable data class ShopArea(val latitude: Double, val longitude: Double, val radiusKm: Double)

@Serializable data class Order(
    val orderNumber: String, val status: ValueLabel, val deliveryType: ValueLabel, val shop: Shop? = null, val itemSummary: String? = null,
    val totalPrice: String, val createdAt: String? = null, val deliveryAddress: String? = null, val tableNumber: String? = null,
    val cancelReason: String? = null, val additionalInfo: String? = null, val estimatedDeliveryMins: Int? = null, val driver: Driver? = null,
    val timeline: List<Step> = emptyList(), val subtotal: String? = null, val offerDiscount: String? = null, val promoDiscount: String? = null,
    val deliveryCost: String? = null, val incomeTax: String? = null, val serviceCharge: String? = null, val review: Review? = null, val items: List<Item> = emptyList(),
) {
    @Serializable data class Shop(val name: String, val slug: String? = null, val phoneNumber: String? = null)
    @Serializable data class Driver(val id: Int, val name: String, val phone: String? = null)
    @Serializable data class Step(val id: Int, val label: String, val note: String? = null)
    @Serializable data class Extra(val name: String? = null, val quantity: Int? = null)
    @Serializable data class Item(
        val id: Int, val title: String, val imageUrl: String? = null, val sizeName: String? = null, val quantity: Int, val totalPrice: String,
        val toppings: List<Extra> = emptyList(), val drinks: List<Extra> = emptyList(), val leftOut: List<String> = emptyList(), val note: String? = null,
    ) {
        val details get() = (listOfNotNull(sizeName) + toppings.mapNotNull { it.name } + leftOut.map { "no $it" } +
            drinks.mapNotNull { d -> d.name?.let { "${d.quantity ?: 1}x $it" } }).joinToString(", ")
    }
    val isRunning get() = status.value != "delivered" && status.value != "cancelled"
    val isDelivery get() = deliveryType.value == "delivery"
}
@Serializable data class ChatThread(val id: Int, val kind: String? = null, val title: String, val unread: Int = 0, val orderNumber: String? = null, val lastMessage: String? = null, val lastMessageAt: String? = null)
@Serializable data class Faq(val id: Int, val question: String, val answer: String)
@Serializable data class UserAnswer(val user: AccountUser)
@Serializable data class Tracking(val driver: Point? = null, val shop: Point? = null, val destination: Point? = null)
@Serializable data class Point(val latitude: Double, val longitude: Double)
@Serializable data class OrderAnswer(val order: Order, val canCancel: Boolean = false, val canReview: Boolean = false, val chats: List<ChatThread> = emptyList(), val tracking: Tracking? = null)
@Serializable data class OrderOnly(val order: Order)
@Serializable data class SupportAnswer(val conversation: Conversation) { @Serializable data class Conversation(val id: Int, val title: String) }
@Serializable data class ChatMessage(val id: Int, val text: String, val isMine: Boolean, val sentAt: String)
@Serializable data class MessagesAnswer(val messages: List<ChatMessage>, val hasOlder: Boolean = false, val notice: String? = null)
@Serializable data class AppNotification(val id: Int, val title: String, val body: String? = null, val orderNumber: String? = null, val isRead: Boolean, val createdAt: String? = null)
@Serializable data class UnreadCounts(val notifications: Int = 0, val chats: Int = 0)
@Serializable data class MapAddressAnswer(val address: String? = null)
@Serializable data class SocketAuth(val auth: String)

/** Where the customer wants the food: a saved address, or a place picked on the map. */
@Serializable data class DeliveryPlace(
    val addressId: Int? = null, val label: String = "Home", val details: String = "", val house: String = "", val street: String = "",
    val postalCode: String = "", val latitude: Double? = null, val longitude: Double? = null,
) {
    constructor(a: Address) : this(a.id, a.label, a.addressDetails, a.houseApartmentNo.orEmpty(), a.street.orEmpty(), a.postalCode.orEmpty(), a.latitude, a.longitude)
    /** Everything an address keeps. An order takes no postal code. */
    fun full() = body() + if (postalCode.isNotBlank()) mapOf("postal_code" to postalCode) else emptyMap()
    fun body() = buildMap<String, Any?> {
        put("label", label); put("address_details", details)
        if (house.isNotBlank()) put("house_apartment_no", house)
        if (street.isNotBlank()) put("street", street)
        if (latitude != null && longitude != null) { put("latitude", latitude); put("longitude", longitude) }
    }
}
