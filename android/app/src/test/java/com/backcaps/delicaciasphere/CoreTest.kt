package com.backcaps.delicaciasphere

import com.backcaps.delicaciasphere.core.*
import java.time.ZoneId
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class ShowTest {
    @Test fun money() {
        assertEquals("Rs. 1,250", Show.money("1250.00"))
        assertEquals("Rs. 1,250.50", Show.money("1250.50"))
        assertEquals("Rs. 0", Show.money("0.00"))
    }
    @Test fun phone() {
        listOf("300 1234567", "+92 300 1234567", "0300-1234567", "0092 3001234567", "923001234567").forEach { assertEquals(it, "03001234567", Show.localPhone(it)) }
        assertEquals("", Show.localPhone(""))
    }
    @Test fun image() {
        assertEquals("https://a.b/x-400.webp", Show.image("https://a.b/x.jpg?copies=400,800,1200", 400))
        assertEquals("https://a.b/x-1200.webp", Show.image("https://a.b/x.jpg?copies=400,800,1200", 2000))
        assertEquals("https://a.b/x.jpg", Show.image("https://a.b/x.jpg", 400))
        assertNull(Show.image(null, 400))
    }
    @Test fun badTimeIsEmpty() = assertEquals("", Show.time("soon", ZoneId.of("Asia/Karachi")))
}

/** Reads real answers from staging as a guest. Never places an order. */
class StagingTest {
    private val api = Api()

    @Test fun guestCanBrowseAndFillABucket() = runBlocking {
        assertEquals("PKR", api.get<AppConfig>("app-config").currency)
        val home = api.get<HomeAnswer>("home")
        assertTrue(home.dishes.isNotEmpty())
        val shops = api.get<PagedAnswer<ShopCard>>("shops").data.map { api.get<ShopAnswer>("shops/${it.slug}") }
        api.get<SearchResults>("search/live", mapOf("q" to "pizza"))
        api.get<ReviewsAnswer>("shops/${shops[0].shop.slug}/reviews")

        // Only an open shop takes a bucket, so at night and in the morning this half is skipped, not failed.
        org.junit.Assume.assumeTrue("No two shops are open on staging now", shops.count { it.shop.isOpen } >= 2)
        api.guestToken = api.post<GuestAnswer>("guest").guestToken
        val (shop, dish) = shops.filter { it.shop.isOpen }.firstNotNullOf { s -> s.sections.flatMap { it.products }.find { it.sizes.isNotEmpty() && it.toppings.isNotEmpty() && it.drinks.isNotEmpty() }?.let { s to it } }
        var bucket = api.post<BucketAnswer>("bucket/products/${dish.id}", mapOf("quantity" to 2, "size_id" to dish.sizes[0].id, "topping_ids" to listOf(dish.toppings[0].id), "drinks" to listOf(mapOf("id" to dish.drinks[0].id, "quantity" to 1)))).bucket
        assertEquals(2, bucket.lines.single().quantity)
        assertTrue(dish.toppings[0].name in bucket.lines[0].details)

        val other = shops.first { it.shop.isOpen && it.shop.id != shop.shop.id && it.drinks.isNotEmpty() }
        val conflict = runCatching { api.post<BucketAnswer>("bucket/shops/${other.shop.slug}/drinks/${other.drinks[0].id}", mapOf("quantity" to 1)) }.exceptionOrNull() as ApiException
        assertTrue(conflict.isDifferentShop)

        bucket = api.put<BucketAnswer>("bucket/delivery-type", mapOf("delivery_type" to "pickup")).bucket
        assertEquals("pickup", bucket.deliveryType)
        assertEquals(422, (runCatching { api.put<BucketAnswer>("bucket/promo", mapOf("code" to "NOPE")) }.exceptionOrNull() as ApiException).status)
        assertNull(api.get<CheckoutInfo>("checkout").customer)
        assertTrue(api.get<PagedAnswer<Order>>("orders").data.isEmpty())
        assertTrue(api.delete<BucketAnswer>("bucket/items/${bucket.lines[0].id}").bucket.lines.isEmpty())
        assertEquals(401, (runCatching { api.get<ListAnswer<DishCard>>("favorites") }.exceptionOrNull() as ApiException).status)
    }
}
