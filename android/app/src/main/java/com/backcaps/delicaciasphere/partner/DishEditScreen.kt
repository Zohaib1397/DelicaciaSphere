package com.backcaps.delicaciasphere.partner

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.ui.*

/** What the shop typed. A dish saved without its sizes or extras loses them, so all of it is always sent. */
data class DishForm(
    val title: String = "", val description: String = "", val category: Int? = null, val shopCategory: Int? = null, val price: String = "", val minutes: String = "15",
    val isFreeDelivery: Boolean = false, val isActive: Boolean = true, val sizes: Map<Int, String> = emptyMap(), val toppings: Map<Int, String> = emptyMap(), val ingredients: Set<Int> = emptySet(), val drinks: Set<Int> = emptySet(),
) {
    fun problem() = when {
        title.isBlank() -> "Enter a name."
        category == null -> "Choose a category."
        price.toDoubleOrNull() == null -> "Enter the price."
        minutes.toIntOrNull() !in 1..240 -> "Enter a preparation time from 1 to 240 minutes."
        (sizes + toppings).values.any { it.toDoubleOrNull() == null } -> "Enter a price for every size and topping you picked."
        else -> null
    }
    fun body(): Map<String, Any?> = mapOf(
        "title" to title.trim(), "description" to description.trim().ifEmpty { null }, "category_id" to category, "vendor_category_id" to shopCategory, "base_price" to price.trim(), "preparation_time_mins" to minutes.toIntOrNull(),
        "is_free_delivery" to isFreeDelivery, "is_active" to isActive, "sizes" to sizes.map { (id, price) -> mapOf("id" to id, "price" to price.trim()) }, "toppings" to toppings.map { (id, price) -> mapOf("id" to id, "price" to price.trim()) },
        "ingredient_ids" to ingredients.toList(), "drink_ids" to drinks.toList(),
    )

    companion object {
        /** The dish as it is, with only what can still be picked: the server refuses the rest. */
        fun of(p: ShopProduct, c: ProductChoices) = DishForm(
            p.title, p.description.orEmpty(), p.category?.id?.takeIf { id -> c.categories.any { it.id == id } }, p.vendorCategoryId?.takeIf { id -> c.vendorCategories.any { it.id == id } }, p.basePrice, "${p.preparationTimeMins}", p.isFreeDelivery, p.isActive,
            p.sizes.filter { s -> c.sizes.any { it.id == s.id } }.associate { it.id to it.price }, p.toppings.filter { t -> c.toppings.any { it.id == t.id } }.associate { it.id to it.price },
            p.ingredientIds.filter { id -> c.ingredients.any { it.id == id } }.toSet(), p.drinkIds.filter { id -> c.drinks.any { it.id == id } }.toSet(),
        )
        /** How many picked extras were switched off since. */
        fun lost(p: ShopProduct, c: ProductChoices) = of(p, c).let { p.sizes.size + p.toppings.size + p.ingredientIds.size + p.drinkIds.size - it.sizes.size - it.toppings.size - it.ingredients.size - it.drinks.size }
    }
}

@Composable fun DishEditScreen(id: Int?) {
    val app = LocalApp.current
    val back = LocalBack.current
    val context = LocalContext.current
    val choices = rememberLoaded(name = "product-choices", alwaysAsks = true) { app.api.get<ProductChoices>("vendor/product-choices") }
    val dish = rememberLoaded(id) { id?.let { app.api.get<ShopProductAnswer>("vendor/products/$it").product } }
    var saved by remember { mutableStateOf<DishForm?>(null) }
    var form by remember { mutableStateOf<DishForm?>(null) }
    var picture by remember { mutableStateOf<ByteArray?>(null) }
    var adds by remember { mutableStateOf<String?>(null) }
    var leaves by remember { mutableStateOf(false) }
    var archives by remember { mutableStateOf(false) }
    val (work, run) = rememberWork()
    val c = choices.value
    val p = dish.value
    // Filled once, so an answer that comes later never wipes what was typed.
    LaunchedEffect(c != null, p != null) { if (form == null && c != null && (id == null || p != null)) (if (p == null) DishForm() else DishForm.of(p, c)).let { form = it; saved = it } }
    val hasChanges = form != saved || picture != null
    val leave = { if (hasChanges && !work.busy) leaves = true else back() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) run { picture = squareJpeg(context, uri) } }
    BackHandler(hasChanges) { leave() }

    CompositionLocalProvider(LocalBack provides leave) {
        Screen(if (id == null) "Add a dish" else "Change dish", p?.title, bottom = form?.let { f -> {
            Problem(work.problem)
            if (p?.isArchived == true) PrimaryButton("Bring it back", busy = work.busy) { run { app.api.put<ShopProductAnswer>("vendor/products/${p.id}/restore"); app.notice = "${p.title} is back in your list."; back() } }
            else PrimaryButton(if (id == null) "Add dish" else "Save dish", busy = work.busy, enabled = hasChanges) {
                val problem = f.problem()
                if (problem != null) work.problem = problem
                else run {
                    app.api.save<ShopProductAnswer>(if (id == null) "vendor/products" else "vendor/products/$id", f.body(), picture?.let { mapOf("image" to it) }.orEmpty())
                    app.notice = if (id == null) "${f.title.trim()} is added." else "Your changes are saved."
                    back()
                }
            }
        } }) { padding ->
            Scroll(padding) {
                val f = form
                if (f == null || c == null) { if (choices.problem != null) choices.Show { } else dish.Show { Skeleton() }; return@Scroll }
                val set: (DishForm) -> Unit = { form = it }
                Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally) {
                    Box(Modifier.press(label = "Choose a picture") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
                        val shown = remember(picture) { picture?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
                        if (shown != null) Image(shown, null, Modifier.size(150.dp).clip(CircleShape), contentScale = ContentScale.Crop) else DishPhoto(p?.imageUrl, f.title, 150.dp)
                    }
                    ChipButton(if (p?.imageUrl == null && picture == null) "Add a picture" else "Change picture", icon = Icons.Default.PhotoCamera) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }
                if (p != null && DishForm.lost(p, c) > 0) CardColumn { Fact(Icons.Outlined.Info, "Some extras of this dish are switched off now.", Orange); Small("They are taken off when you save.") }
                CardColumn(space = 12.dp) {
                    Field(f.title, { set(f.copy(title = it.take(200))) }, "Name", prompt = "Chicken burger")
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Field(f.price, { set(f.copy(price = it.amount())) }, "Price", modifier = Modifier.weight(1f), type = KeyboardType.Decimal, prefix = "Rs.", prompt = "350")
                        Field(f.minutes, { set(f.copy(minutes = it.filter(Char::isDigit).take(3))) }, "Ready in (minutes)", modifier = Modifier.weight(1f), type = KeyboardType.Number, prompt = "15")
                    }
                    Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) { listOf("10", "20", "30", "45").forEach { ChipButton("$it min", soft = f.minutes != it) { set(f.copy(minutes = it)) } } }
                    Field(f.description, { set(f.copy(description = it.take(2000))) }, "Description", lines = 5, prompt = "What makes it good")
                }
                Picks("Category", "Where it shows on the home page.") { c.categories.forEach { one -> ChipButton(one.name, soft = f.category != one.id) { set(f.copy(category = one.id)) } } }
                Picks("Heading on your page", "Such as Family deals. Leave it off to show the dish under its category.") {
                    c.vendorCategories.forEach { one -> ChipButton(one.name, soft = f.shopCategory != one.id) { set(f.copy(shopCategory = one.id.takeIf { it != f.shopCategory })) } }
                    ChipButton("New", icon = Icons.Default.Add, soft = true) { adds = "heading" }
                }
                Priced("Sizes", "Pick the sizes you sell and set a price for each. With none, the price above counts.", c.sizes, f.sizes, { f.price }, { adds = "sizes" }) { set(f.copy(sizes = it)) }
                Priced("Toppings", "Paid extras customers can add.", c.toppings, f.toppings, { it.defaultPrice ?: it.price.orEmpty() }, { adds = "toppings" }) { set(f.copy(toppings = it)) }
                Picks("Ingredients", "What the dish is made with. Customers can leave them out.") {
                    c.ingredients.forEach { one -> ChipButton(one.name, icon = Icons.Default.Check.takeIf { one.id in f.ingredients }, soft = one.id !in f.ingredients) { set(f.copy(ingredients = f.ingredients.toggle(one.id))) } }
                    ChipButton("New", icon = Icons.Default.Add, soft = true) { adds = "ingredients" }
                }
                Picks("Drinks", "Drinks customers can add to this dish.") {
                    c.drinks.forEach { one -> ChipButton(one.title + one.price?.let { " · ${Show.money(it)}" }.orEmpty(), icon = Icons.Default.Check.takeIf { one.id in f.drinks }, soft = one.id !in f.drinks) { set(f.copy(drinks = f.drinks.toggle(one.id))) } }
                    ChipButton("New", icon = Icons.Default.Add, soft = true) { adds = "drinks" }
                }
                CardColumn {
                    SwitchRow("Show on the menu", "A hidden dish stays saved.", f.isActive) { set(f.copy(isActive = it)) }
                    SwitchRow("Free delivery", null, f.isFreeDelivery) { set(f.copy(isFreeDelivery = it)) }
                }
                if (p != null && !p.isArchived) SoftButton("Take this dish away", icon = Icons.Outlined.Delete, red = true, enabled = !work.busy) { archives = true }
            }
        }
    }
    adds?.let { kind -> AddExtra(kind, { adds = null }) { new, price, volume ->
        // The new one is picked at once.
        when (kind) {
            "heading" -> { val one = app.api.post<ShopCategoryAnswer>("vendor/shop-categories", mapOf("name" to new, "is_active" to true)).category; choices.value?.let { choices.set(it.copy(vendorCategories = it.vendorCategories + one)) }; form = form?.copy(shopCategory = one.id) }
            else -> {
                val one = app.api.post<ShopExtraAnswer>("vendor/extras/$kind", mapOf("name" to new, "is_active" to true) + when (kind) { "toppings" -> mapOf("default_price" to price); "drinks" -> mapOf("price" to price, "volume" to volume.ifEmpty { null }); else -> emptyMap() }).item
                choices.value?.let { choices.set(when (kind) { "sizes" -> it.copy(sizes = it.sizes + one); "toppings" -> it.copy(toppings = it.toppings + one); "drinks" -> it.copy(drinks = it.drinks + one); else -> it.copy(ingredients = it.ingredients + one) }) }
                form = form?.let { when (kind) { "sizes" -> it.copy(sizes = it.sizes + (one.id to it.price)); "toppings" -> it.copy(toppings = it.toppings + (one.id to price)); "drinks" -> it.copy(drinks = it.drinks + one.id); else -> it.copy(ingredients = it.ingredients + one.id) } }
            }
        }
        adds = null
    } }
    if (leaves) AlertDialog({ leaves = false }, title = { Text("Leave without saving?") }, text = { Text("What you changed here is lost.") }, dismissButton = { TextButton({ leaves = false }) { Text("Keep editing") } }, confirmButton = { TextButton({ leaves = false; back() }) { Text("Leave", color = Red) } })
    if (archives && p != null) AlertDialog({ archives = false }, title = { Text("Take ${p.title} away?") }, text = { Text("Customers no longer see it. You can bring it back from Archived in your menu.") }, dismissButton = { TextButton({ archives = false }) { Text("Keep it") } },
        confirmButton = { TextButton({ archives = false; run { app.api.delete<ShopProductAnswer>("vendor/products/${p.id}"); app.notice = "${p.title} is archived."; back() } }) { Text("Take it away", color = Red) } })
}

private fun Set<Int>.toggle(id: Int) = if (id in this) this - id else this + id
/** Digits and one point, as a price is typed. */
fun String.amount() = replace(',', '.').filter { it.isDigit() || it == '.' }.let { t -> t.indexOf('.').let { if (it < 0) t else t.take(it + 1) + t.drop(it + 1).replace(".", "").take(2) } }.take(9)

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Picks(title: String, note: String, content: @Composable FlowRowScope.() -> Unit) = CardColumn { SectionTitle(title, note = note); FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp), content = content) }

/** Extras with a price of their own, asked for once they are picked. */
@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Priced(title: String, note: String, offered: List<ShopExtra>, picked: Map<Int, String>, usual: (ShopExtra) -> String, onNew: () -> Unit, onChange: (Map<Int, String>) -> Unit) = CardColumn {
    SectionTitle(title, note = note)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        offered.forEach { one -> ChipButton(one.name, icon = Icons.Default.Check.takeIf { one.id in picked }, soft = one.id !in picked) { onChange(if (one.id in picked) picked - one.id else picked + (one.id to usual(one))) } }
        ChipButton("New", icon = Icons.Default.Add, soft = true, onClick = onNew)
    }
    offered.filter { it.id in picked }.forEach { one ->
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(one.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
            OutlinedTextField(picked[one.id].orEmpty(), { onChange(picked + (one.id to it.amount())) }, Modifier.width(150.dp).semantics { contentDescription = "Price of ${one.name}" }, prefix = { Text("Rs. ", color = Grey) }, singleLine = true, shape = cardShape,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal))
        }
    }
}

@Composable private fun AddExtra(kind: String, onClose: () -> Unit, onAdd: suspend (String, String, String) -> Unit) {
    var name by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    var volume by remember { mutableStateOf("") }
    val hasPrice = kind == "toppings" || kind == "drinks"
    val (work, run) = rememberWork()
    AlertDialog(onClose, title = { Text(when (kind) { "heading" -> "New heading"; "sizes" -> "New size"; "toppings" -> "New topping"; "drinks" -> "New drink"; else -> "New ingredient" }) }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(name, { name = it }, "Name", prompt = when (kind) { "heading" -> "Family deals"; "sizes" -> "Large"; "toppings" -> "Extra cheese"; "drinks" -> "Cola"; else -> "Onion" })
            if (kind == "drinks") Field(volume, { volume = it.take(20) }, "Volume", prompt = "500 ml")
            if (hasPrice) Field(price, { price = it.amount() }, if (kind == "drinks") "Price" else "Usual price", type = KeyboardType.Decimal, prefix = "Rs.", prompt = "50")
            Problem(work.problem)
        }
    }, dismissButton = { TextButton(onClose) { Text("Close") } }, confirmButton = { TextButton({ run { onAdd(name.trim(), price, volume.trim()) } }, enabled = !work.busy && name.isNotBlank() && (!hasPrice || price.toDoubleOrNull() != null)) { Text("Add") } })
}

@Composable fun SwitchRow(title: String, note: String?, on: Boolean, enabled: Boolean = true, onChange: (Boolean) -> Unit) = Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
    Column(Modifier.weight(1f)) { Text(title, fontWeight = FontWeight.Medium); note?.let { Small(it) } }
    Toggle(on, onChange, Modifier.semantics { contentDescription = title }, enabled = enabled)
}
