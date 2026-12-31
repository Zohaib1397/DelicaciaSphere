package com.backcaps.delicaciasphere

import com.backcaps.delicaciasphere.core.PricedChoice
import com.backcaps.delicaciasphere.core.isPdf
import com.backcaps.delicaciasphere.core.toFields
import com.backcaps.delicaciasphere.partner.*
import org.junit.Assert.*
import org.junit.Test

class DishFormTest {
    private val choices = ProductChoices(listOf(IdName(1, "Rice")), listOf(IdName(4, "Deals")), listOf(ShopExtra(1, "Half"), ShopExtra(2, "Full")), listOf(ShopExtra(8, "Onion")), listOf(ShopExtra(5, "Raita")), listOf(ShopExtra(3, "Cola")))
    private val dish = ShopProduct(17, "Biryani", "Good", null, "350.00", 20, true, false, false, 4, IdName(1, "Rice"), 2, listOf(PricedChoice(1, "Half", "350.00"), PricedChoice(2, "Full", "600.00")), listOf(PricedChoice(5, "Raita", "50.00")), listOf(8), listOf(3))

    /** The server drops every size and extra that is not sent back. */
    @Test fun anUntouchedDishIsSentBackWhole() {
        val body = DishForm.of(dish, choices).body()
        assertEquals(listOf(mapOf("id" to 1, "price" to "350.00"), mapOf("id" to 2, "price" to "600.00")), body["sizes"])
        assertEquals(listOf(mapOf("id" to 5, "price" to "50.00")), body["toppings"])
        assertEquals(listOf(8), body["ingredient_ids"]); assertEquals(listOf(3), body["drink_ids"])
        assertEquals(4, body["vendor_category_id"]); assertEquals(false, body["is_active"]); assertEquals(true, body["is_free_delivery"])
        assertEquals(0, DishForm.lost(dish, choices))
    }
    @Test fun aSwitchedOffExtraIsLeftOutAndCounted() {
        val less = choices.copy(toppings = emptyList())
        assertEquals(emptyList<Any>(), DishForm.of(dish, less).body()["toppings"])
        assertEquals(1, DishForm.lost(dish, less))
    }
    @Test fun saysWhatIsMissing() {
        assertEquals("Enter a name.", DishForm().problem())
        assertEquals("Choose a category.", DishForm("Biryani").problem())
        assertEquals("Enter the price.", DishForm("Biryani", category = 1).problem())
        assertEquals("Enter a price for every size and topping you picked.", DishForm("Biryani", category = 1, price = "5", sizes = mapOf(1 to "")).problem())
        assertNull(DishForm.of(dish, choices).problem())
    }
    /** With a picture it goes as a form, which must read the same on the server. */
    @Test fun formFieldsReadLikeTheJson() = assertEquals(
        listOf("title" to "A", "vendor_category_id" to "", "is_active" to "1", "is_free_delivery" to "0", "sizes[0][id]" to "1", "sizes[0][price]" to "350.00", "drink_ids[0]" to "3", "drink_ids[1]" to "4"),
        mapOf("title" to "A", "vendor_category_id" to null, "is_active" to true, "is_free_delivery" to false, "sizes" to listOf(mapOf("id" to 1, "price" to "350.00")), "toppings" to emptyList<Any>(), "drink_ids" to listOf(3, 4)).toFields())
    /** The limit is the midnight after the last day, on the platform's clock and not the phone's. */
    @Test fun theLastDayToPay() { java.util.Locale.setDefault(java.util.Locale.ENGLISH); assertEquals("3 Jan 2027", com.backcaps.delicaciasphere.core.Show.lastDay("2027-01-03T19:00:00Z", "Asia/Karachi")) }
    @Test fun aPdfIsKnownByItsStart() { assertTrue("%PDF-1.7".toByteArray().isPdf); assertFalse(byteArrayOf(-1, -40, -1, -32, 0).isPdf) }
    @Test fun pricesTakeDigitsAndOnePoint() { assertEquals("1250.50", "Rs 1250.505".amount()); assertEquals("12.3", "12,3".amount()); assertEquals("1.23", "1.2.3".amount()) }
}
