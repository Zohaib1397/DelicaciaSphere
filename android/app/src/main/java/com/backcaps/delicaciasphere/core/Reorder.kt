package com.backcaps.delicaciasphere.core

/** An order names its dishes and choices without ids, so they are looked up by name. */
object Reorder {
    class Add(val title: String, val path: String, val body: Map<String, Any?>)

    fun find(item: Order.Item, menu: ShopAnswer): Add? {
        val dish = menu.sections.firstNotNullOfOrNull { s -> s.products.find { same(it.title, item.title) } }
        if (dish == null) {
            val drink = menu.drinks.find { isDrink(it, item.title) } ?: return null
            return Add(item.title, "bucket/shops/${menu.shop.slug}/drinks/${drink.id}", mapOf("quantity" to item.quantity))
        }
        val size = if (item.sizeName != null) dish.sizes.find { same(it.name, item.sizeName) } ?: return null else null
        if (size == null && dish.sizes.isNotEmpty()) return null
        val toppings = item.toppings.mapNotNull { it.name }.map { name -> dish.toppings.find { same(it.name, name) }?.id ?: return null }
        val leftOut = item.leftOut.map { name -> dish.ingredients.find { same(it.name, name) }?.id ?: return null }
        val drinks = item.drinks.map { d -> mapOf("id" to (dish.drinks.find { isDrink(it, d.name ?: return null) }?.id ?: return null), "quantity" to (d.quantity ?: 1)) }
        return Add(item.title, "bucket/products/${dish.id}", buildMap {
            put("quantity", item.quantity)
            size?.let { put("size_id", it.id) }
            if (toppings.isNotEmpty()) put("topping_ids", toppings)
            if (leftOut.isNotEmpty()) put("left_out_ingredient_ids", leftOut)
            if (drinks.isNotEmpty()) put("drinks", drinks)
            if (!item.note.isNullOrBlank()) put("note", item.note)
        })
    }

    private fun isDrink(drink: MenuDrink, name: String) = same(drink.name, name) || same("${drink.name} ${drink.volume.orEmpty()}", name)
    private fun same(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)
}
