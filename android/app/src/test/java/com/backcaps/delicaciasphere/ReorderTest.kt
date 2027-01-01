package com.backcaps.delicaciasphere

import com.backcaps.delicaciasphere.core.*
import org.junit.Assert.*
import org.junit.Test

/** The same dishes and choices, found by name on the menu of today. */
class ReorderTest {
    private val dish = MenuProduct(17, "Chicken Biryani", price = "350.00", sizes = listOf(PricedChoice(1, "Half", "350.00"), PricedChoice(2, "Full", "600.00")),
        toppings = listOf(PricedChoice(5, "Raita", "50.00")), ingredients = listOf(NamedChoice(8, "Onion")), drinks = listOf(MenuDrink(3, "Cola", "500ml", "90.00")))
    private val menu = ShopAnswer(ShopDetail(8, "Biryani Darbar", "biryani-darbar-8", isOpen = true), listOf(MenuSection("a", "Rice", listOf(dish))), drinks = listOf(MenuDrink(4, "Water", "1.5L", "80.00")), rating = RatingSummary())
    private fun item(title: String = "Chicken Biryani", size: String? = "Full", toppings: List<String> = emptyList(), leftOut: List<String> = emptyList(), drinks: List<Order.Extra> = emptyList()) =
        Order.Item(1, title, sizeName = size, quantity = 2, totalPrice = "0", toppings = toppings.map { Order.Extra(it) }, leftOut = leftOut, drinks = drinks, note = "Spicy")

    @Test fun keepsEveryChoice() {
        val add = Reorder.find(item(toppings = listOf("raita"), leftOut = listOf("Onion"), drinks = listOf(Order.Extra("Cola", 2))), menu)!!
        assertEquals("bucket/products/17", add.path)
        assertEquals(mapOf("quantity" to 2, "size_id" to 2, "topping_ids" to listOf(5), "left_out_ingredient_ids" to listOf(8), "drinks" to listOf(mapOf("id" to 3, "quantity" to 2)), "note" to "Spicy"), add.body)
    }
    @Test fun findsADrinkOnItsOwn() = assertEquals("bucket/shops/biryani-darbar-8/drinks/4", Reorder.find(item("Water 1.5L", size = null), menu)!!.path)
    /** Never something else than what was ordered. */
    @Test fun leavesOutWhatChanged() {
        assertNull(Reorder.find(item("Beef Biryani"), menu))
        assertNull(Reorder.find(item(size = "Family"), menu))
        assertNull(Reorder.find(item(size = null), menu))
        assertNull(Reorder.find(item(toppings = listOf("Cheese")), menu))
    }
}
