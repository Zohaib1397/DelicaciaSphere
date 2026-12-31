package com.backcaps.delicaciasphere.partner

import android.app.TimePickerDialog
import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.ui.*

@Composable private fun rememberSettings(): Loaded<ShopSettings> { val app = LocalApp.current; return rememberLoaded(name = "shop-settings", alwaysAsks = true) { app.api.get<ShopSettings>("vendor/shop") } }

/** "10:00" as "10:00 AM". */
fun clock(time: String): String {
    val hour = time.substringBefore(':').toIntOrNull() ?: return time
    return "${if (hour % 12 == 0) 12 else hour % 12}:${time.substringAfter(':')} ${if (hour < 12) "AM" else "PM"}"
}

@Composable fun ShopProfileScreen() {
    val app = LocalApp.current
    val back = LocalBack.current
    val context = LocalContext.current
    val loaded = rememberSettings()
    var saved by remember { mutableStateOf<ShopSettings.Profile?>(null) }
    var form by remember { mutableStateOf<ShopSettings.Profile?>(null) }
    val pictures = remember { mutableStateMapOf<String, ByteArray>() }
    var picking by remember { mutableStateOf("logo") }
    var map by remember { mutableStateOf(false) }
    var leaves by remember { mutableStateOf(false) }
    val (work, run) = rememberWork()
    val hasChanges = form != saved || pictures.isNotEmpty()
    // The newest answer fills the form, unless something was typed already.
    LaunchedEffect(loaded.value) { loaded.value?.shop?.let { if (!hasChanges) form = it; saved = it } }
    val leave = { if (hasChanges && !work.busy) leaves = true else back() }
    BackHandler(hasChanges) { leave() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) run { pictures[picking] = if (picking == "logo") squareJpeg(context, uri) else wideJpeg(context, uri) } }
    fun choose(what: String) { picking = what; pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }

    CompositionLocalProvider(LocalBack provides leave) {
        Screen("Shop profile", "How customers find and recognise you", bottom = form?.let { f -> {
            Problem(work.problem)
            PrimaryButton("Save profile", busy = work.busy, enabled = hasChanges) {
                work.problem = when { f.shopName.isBlank() -> "Enter your shop's name."; f.address.isNullOrBlank() || f.latitude == null -> "Set your shop's place on the map."; else -> null }
                if (work.problem == null) run {
                    val new = app.api.save<ShopSettings>("vendor/shop", mapOf("shop_name" to f.shopName.trim(), "phone_number" to f.phoneNumber?.trim()?.ifEmpty { null }, "address" to f.address, "latitude" to f.latitude, "longitude" to f.longitude,
                        "opening_hours" to f.openingHours.map { mapOf("day" to it.day, "is_open" to it.isOpen, "opens" to it.opens, "closes" to it.closes) }), pictures.toMap())
                    pictures.clear(); form = new.shop; saved = new.shop; loaded.set(new)
                    app.notice = "Your shop profile is saved."
                }
            }
        } }) { padding ->
            Scroll(padding) {
                val f = form
                if (f == null) { loaded.Show { }; return@Scroll }
                CardColumn(space = 12.dp) {
                    SectionTitle("Pictures", note = "A wide photo of your food or shop works best as the cover.")
                    Box(Modifier.fillMaxWidth().height(130.dp).clip(cardShape).press(label = "Change the cover photo") { choose("cover") }) {
                        Picked(pictures["cover"], f.coverUrl, f.shopName, 1200, Modifier.fillMaxSize())
                        Icon(Icons.Default.PhotoCamera, null, Modifier.align(Alignment.TopEnd).padding(10.dp).size(34.dp).clip(androidx.compose.foundation.shape.CircleShape).then(Modifier.camera()), Color.White)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Picked(pictures["logo"], f.logoUrl, f.shopName, 400, Modifier.size(64.dp).clip(cardShape))
                        ChipButton("Change logo", icon = Icons.Default.PhotoCamera, soft = true) { choose("logo") }
                    }
                }
                CardColumn(space = 12.dp) {
                    Field(f.shopName, { form = f.copy(shopName = it.take(150)) }, "Shop name", Icons.Outlined.Storefront, prompt = "Biryani Darbar")
                    Field(f.phoneNumber.orEmpty(), { form = f.copy(phoneNumber = it.take(30)) }, "Shop phone", Icons.Outlined.Phone, type = KeyboardType.Phone, prompt = "051 2345678")
                }
                CardColumn {
                    SectionTitle("Location", note = "Customers see how far you are, and drivers find you.")
                    if (f.latitude == null) Fact(Icons.Default.Warning, "Not on the map yet", Orange) else f.address?.let { Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(Icons.Outlined.Place, null, Modifier.size(20.dp), accent); Text(it, fontSize = 14.sp) } }
                    SoftButton(if (f.latitude == null) "Set it on the map" else "Change the place", icon = Icons.Outlined.Map) { map = true }
                }
                CardColumn(space = 6.dp) {
                    SectionTitle("Opening hours", note = "A closing time before the opening time means after midnight.")
                    f.openingHours.forEachIndexed { i, day ->
                        fun change(new: ShopSettings.Day) { form = f.copy(openingHours = f.openingHours.toMutableList().also { it[i] = new }) }
                        val name = day.day.replaceFirstChar(Char::uppercase)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Toggle(day.isOpen, { change(day.copy(isOpen = it)) }, Modifier.semantics { contentDescription = "Open on $name" })
                            Text(name.take(3), Modifier.width(38.dp), fontWeight = FontWeight.Medium)
                            if (day.isOpen) { TimeChip(day.opens, "$name opens") { change(day.copy(opens = it)) }; Small("to"); TimeChip(day.closes, "$name closes") { change(day.copy(closes = it)) } } else Small("Closed")
                        }
                    }
                    f.openingHours.firstOrNull { it.isOpen }?.let { first -> ChipButton("Use ${first.day.replaceFirstChar(Char::uppercase)}'s hours every day", soft = true) { form = f.copy(openingHours = f.openingHours.map { first.copy(day = it.day) }) } }
                }
            }
        }
    }
    val f = form
    if (map && f != null) Dialog({ map = false }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.sheet()) {
            PageHeader("Your shop's place", "Move the map until the pin is on your shop", { map = false }, close = true)
            AddressForm(DeliveryPlace(details = f.address.orEmpty(), latitude = f.latitude?.toDoubleOrNull(), longitude = f.longitude?.toDoubleOrNull()), "Use this place", null, isShop = true) { form = f.copy(address = it.details, latitude = "${it.latitude}", longitude = "${it.longitude}"); map = false }
        }
    }
    if (leaves) AlertDialog({ leaves = false }, title = { Text("Leave without saving?") }, text = { Text("What you changed here is lost.") }, dismissButton = { TextButton({ leaves = false }) { Text("Keep editing") } }, confirmButton = { TextButton({ leaves = false; back() }) { Text("Leave", color = Red) } })
}

@Composable private fun Modifier.camera() = this.then(Modifier.background(accent)).padding(8.dp)

/** The new picture, or the one the shop has. */
@Composable private fun Picked(new: ByteArray?, url: String?, name: String, width: Int, modifier: Modifier) {
    val shown = remember(new) { new?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    if (shown != null) Image(shown, null, modifier, contentScale = ContentScale.Crop) else RemoteImage(url, modifier, width, name)
}

@Composable private fun TimeChip(time: String, label: String, onPick: (String) -> Unit) {
    val context = LocalContext.current
    Box(Modifier.semantics { contentDescription = "$label at ${clock(time)}" }) {
        ChipButton(clock(time), soft = true) { TimePickerDialog(context, { _, h, m -> onPick("%02d:%02d".format(java.util.Locale.ROOT, h, m)) }, time.substringBefore(':').toIntOrNull() ?: 10, time.substringAfter(':').toIntOrNull() ?: 0, false).show() }
    }
}

private val typeWords = mapOf("delivery" to ("Home delivery" to "Orders are brought to the customer, as far as you deliver."), "pickup" to ("Pickup" to "Customers collect their order from your shop."), "dine_in" to ("Dine-in" to "Customers order from their table and pay there."))
private val modeWords = mapOf("system" to "The platform's drivers deliver your orders.", "own" to "Drivers you add deliver your orders, and only yours.", "self" to "You take the food to the customer and collect the cash. No driver account needed.")

/** How customers can order, and who brings it. Every switch saves straight away. */
@Composable fun ShopDeliveryScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val loaded = rememberSettings()
    val (work, run) = rememberWork()
    val put: (String, Map<String, Any?>) -> Unit = { path, body -> run { loaded.set(app.api.put("vendor/shop/$path", body)) } }
    var switches by remember { mutableStateOf<ShopSettings.Mode?>(null) }
    Screen("Orders and delivery", "Every switch saves straight away") { padding ->
        Scroll(padding) {
            loaded.Show { answer ->
                val d = answer.delivery
                val chosen = d.chosen
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!d.takesOrders) CardColumn { Problem("Customers cannot order from you right now. " + if (d.isOverLimit) "You reached the limit of what you can owe the platform." else "Turn on at least one way to order.") }
                    Problem(work.problem)
                    CardColumn(space = 14.dp) {
                        SectionTitle("How customers can order", note = "Orders already placed carry on.")
                        d.orderTypes.forEach { t -> val (title, note) = typeWords[t.value] ?: (t.value to ""); SwitchRow(title, if (t.isAllowed) note else "Turned off by the admin", t.isOn && t.isAllowed, t.isAllowed && !work.busy) { put("order-types", mapOf("type" to t.value, "is_on" to it)) } }
                    }
                    if (d.orderTypes.any { it.value == "delivery" && it.isOn && it.isAllowed }) {
                        CardColumn(space = 14.dp) {
                            SectionTitle("Who delivers?")
                            d.choices.forEach { m -> val on = m.isChosen && m.isAllowed; SwitchRow(m.label, if (m.isAllowed) modeWords[m.value] ?: m.hint else m.hint ?: "Turned off by the admin", on, m.isAllowed && !work.busy) { turnsOn -> if (turnsOn && chosen != null && chosen.value != m.value) switches = m else put("delivery", mapOf("mode" to m.value, "is_on" to turnsOn)) } }
                            when { chosen == null -> "Choose who delivers your orders to start taking delivery orders."; !d.hasPin -> "You do not deliver yet. Set your place on the map in your shop profile."; d.missingDrivers != null -> "You do not deliver yet, because there is no driver."; else -> null }?.let { Fact(Icons.Default.Warning, it, Orange) }
                            if (chosen?.value == "own") SoftButton("Manage my drivers", icon = Icons.Outlined.Groups) { go(OwnDriversRoute) }
                        }
                        if (chosen != null) {
                            Radius(d, work.busy) { put("delivery-radius", mapOf("delivery_radius_km" to it)) }
                            Charge(d.charge, work.busy) { put("delivery-charge", it) }
                        }
                    }
                }
            }
        }
    }
    switches?.let { m -> AlertDialog({ switches = null }, title = { Text("Switch to ${m.label.lowercase()}?") }, text = { Text("Only one can deliver at a time. ${loaded.value?.delivery?.chosen?.label} is turned off.") }, dismissButton = { TextButton({ switches = null }) { Text("Keep it") } },
        confirmButton = { TextButton({ switches = null; put("delivery", mapOf("mode" to m.value, "is_on" to true, "replace" to true)) }) { Text("Switch") } }) }
}

@Composable private fun Radius(d: ShopSettings.Delivery, busy: Boolean, onSave: (String?) -> Unit) = CardColumn(space = 12.dp) {
    var km by remember(d.radiusKm) { mutableStateOf(d.radiusKm.orEmpty()) }
    val usual = "${d.defaultRadiusKm}".removeSuffix(".0")
    SectionTitle("How far you deliver", note = "Customers farther away cannot choose delivery. Leave it empty for the usual $usual km.")
    Field(km, { km = it.amount() }, "Deliver up to (km)", type = KeyboardType.Decimal, prompt = "$usual (usual)")
    SoftButton("Save distance", enabled = !busy && km != d.radiusKm.orEmpty()) { onSave(km.ifEmpty { null }) }
}

private fun words(r: ShopSettings.Rates) = if (r.type == "flat") "${Show.money("${r.flatCharge}")} for every delivery" else "${Show.money("${r.baseCharge}")} up to ${"${r.baseKm}".removeSuffix(".0")} km, then ${Show.money("${r.perKmCharge}")} for each extra km"

@Composable private fun Charge(c: ShopSettings.Charge, busy: Boolean, onSave: (Map<String, Any?>) -> Unit) = CardColumn(space = 12.dp) {
    SectionTitle("Delivery charge")
    if (!c.mayUseOwn) { Text("Customers pay ${words(c.platform)}. The admin sets this for the platform's drivers.", fontSize = 14.sp, color = Grey); return@CardColumn }
    var type by remember(c) { mutableStateOf(c.type) }
    var flat by remember(c) { mutableStateOf(c.amounts.deliveryFlatCharge.orEmpty()) }
    var baseKm by remember(c) { mutableStateOf(c.amounts.deliveryBaseKm.orEmpty()) }
    var base by remember(c) { mutableStateOf(c.amounts.deliveryBaseCharge.orEmpty()) }
    var perKm by remember(c) { mutableStateOf(c.amounts.deliveryPerKmCharge.orEmpty()) }
    listOf(Triple("platform", "The platform's charge", "Customers pay ${words(c.platform)}."), Triple("flat", "My own flat charge", "The same amount for every delivery, near or far."), Triple("distance", "My own charge by distance", "One amount up to a base distance, then more for each extra km."))
        .forEach { (value, title, note) ->
            Row(Modifier.press(label = title) { type = value }.semantics { selected = type == value; role = Role.RadioButton }.fillMaxWidth().border(if (type == value) 1.5.dp else 0.8.dp, if (type == value) accent else Line, cardShape).padding(12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Icon(if (type == value) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked, null, tint = if (type == value) accent else Grey)
                Column { Text(title, fontWeight = FontWeight.Medium); Small(note) }
            }
        }
    if (type == "flat") Field(flat, { flat = it.amount() }, "Delivery charge", type = KeyboardType.Decimal, prefix = "Rs.", prompt = "150")
    if (type == "distance") {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field(baseKm, { baseKm = it.amount() }, "Base distance (km)", modifier = Modifier.weight(1f), type = KeyboardType.Decimal, prompt = "3")
            Field(base, { base = it.amount() }, "Base charge", modifier = Modifier.weight(1f), type = KeyboardType.Decimal, prefix = "Rs.", prompt = "100")
        }
        Field(perKm, { perKm = it.amount() }, "Each extra km", type = KeyboardType.Decimal, prefix = "Rs.", prompt = "30")
    }
    val amounts = when (type) { "flat" -> mapOf("delivery_flat_charge" to flat); "distance" -> mapOf("delivery_base_km" to baseKm, "delivery_base_charge" to base, "delivery_per_km_charge" to perKm); else -> emptyMap() }
    val now = mapOf("delivery_flat_charge" to c.amounts.deliveryFlatCharge, "delivery_base_km" to c.amounts.deliveryBaseKm, "delivery_base_charge" to c.amounts.deliveryBaseCharge, "delivery_per_km_charge" to c.amounts.deliveryPerKmCharge)
    val isNew = type != c.type || amounts.any { (key, value) -> value != now[key].orEmpty() }
    SoftButton("Save delivery charge", enabled = !busy && isNew && amounts.values.all { it.isNotEmpty() }) { onSave(mapOf("delivery_charge_type" to type) + amounts) }
}
