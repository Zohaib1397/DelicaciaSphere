package com.backcaps.delicaciasphere.partner

import android.app.DatePickerDialog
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.ui.*
import kotlinx.coroutines.delay

@Composable fun OffersScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val pages = rememberPages("offers", alwaysAsks = true) { Pages<ShopOffer>({ it.id }) { app.api.get("vendor/offers", mapOf("page" to "$it")) } }
    Screen("Offers", "Banners on your page and on Home", bottom = { PrimaryButton("New offer", icon = Icons.Default.Add) { go(OfferEditRoute()) } }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            items(pages.items.orEmpty(), key = { it.id }) { o ->
                CardColumn(space = 10.dp) {
                    Box(Modifier.alpha(if (o.isActive && !o.hasEnded) 1f else 0.55f)) { BannerSlide(o.banner(), if (o.style == "picture") 110.dp else 170.dp) { app.keep("offer/${o.id}", o, app.visit); go(OfferEditRoute(o.id)) } }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(o.title, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (o.hasEnded) Tag("Ended", Red) else if (!o.isActive) Tag("Hidden", Grey) else Tag("Shown", Green)
                        ChipButton("Change", soft = true) { app.keep("offer/${o.id}", o, app.visit); go(OfferEditRoute(o.id)) }
                    }
                    if (o.validFrom != null || o.validTo != null) Small(listOfNotNull(o.validFrom?.let { "From ${localTime(it)}" }, o.validTo?.let { "until ${localTime(it)}" }).joinToString(" "))
                }
            }
            if (pages.items?.isEmpty() == true) item { Empty(Icons.Outlined.LocalOffer, "No offers yet", "Make a banner with a discount, or show something new.") }
            pageEnd(pages)
        }
    }
}

/** "2027-01-05T18:00" on the platform's clock, as "5 Jan 2027, 6:00 PM". */
fun localTime(text: String) = "${Show.day(text.substringBefore('T'))}, ${clock(text.substringAfter('T').take(5))}"

/** What the server wants for an offer, or what is still missing. */
fun ShopOffer.problem(hasPicture: Boolean) = when {
    title.isBlank() -> if (style == "picture") "Enter a name for this banner." else "Enter a title."
    style != "color" && !hasPicture -> "Choose a picture for this banner."
    style == "color" && colorFrom != null && (hexColor(colorFrom) == null || colorTo != null && hexColor(colorTo) == null) -> "Write a color like #c2410c."
    style == "background" && shadeColor != null && hexColor(shadeColor) == null -> "Write a color like #c2410c."
    type == "offer" && !discountPercent.isNullOrEmpty() && discountPercent.toDoubleOrNull().let { it == null || it < 1 || it > 100 } -> "Enter a discount from 1 to 100 percent."
    (targetType == "product" || targetType == "category") && targetId == null -> "Choose what the banner points at."
    targetType == "url" && targetUrl?.startsWith("https://") != true -> "Enter a web page address that starts with https://."
    validFrom != null && validTo != null && validTo < validFrom -> "The end must come after the start."
    else -> null
}
fun ShopOffer.body(removesPicture: Boolean): Map<String, Any?> = mapOf(
    "type" to type, "title" to title.trim(), "subtitle" to subtitle?.trim()?.ifEmpty { null }, "style" to style, "picture_fit" to pictureFit, "color_from" to colorFrom.takeIf { style == "color" }, "color_to" to colorTo.takeIf { style == "color" },
    "gradient_angle" to gradientAngle, "text_color" to textColor, "text_align" to textAlign, "shade_strength" to shadeStrength, "shade_color" to shadeColor.takeIf { style == "background" },
    "discount_percent" to discountPercent?.ifEmpty { null }.takeIf { type == "offer" }, "target_type" to targetType, "target_id" to targetId.takeIf { targetType == "product" || targetType == "category" }, "target_url" to targetUrl?.trim().takeIf { targetType == "url" },
    "valid_from" to validFrom, "valid_to" to validTo, "sort_order" to sortOrder, "is_active" to isActive, "remove_image" to removesPicture,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable fun OfferEditScreen(id: Int?) {
    val app = LocalApp.current
    val back = LocalBack.current
    val context = LocalContext.current
    val saved = remember { id?.let { app.kept["offer/$it"]?.value as ShopOffer? } ?: ShopOffer(0, "offer", "") }
    var o by remember { mutableStateOf(saved) }
    var picture by remember { mutableStateOf<ByteArray?>(null) }
    var removes by remember { mutableStateOf(false) }
    var search by remember { mutableStateOf("") }
    var leaves by remember { mutableStateOf(false) }
    var deletes by remember { mutableStateOf(false) }
    val targets = rememberLoaded(name = "offer-targets", alwaysAsks = true) { app.api.get<OfferTargets>("vendor/offer-targets") }
    val (work, run) = rememberWork()
    val hasChanges = o != saved || picture != null || removes
    val leave = { if (hasChanges && !work.busy) leaves = true else back() }
    BackHandler(hasChanges) { leave() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) run { picture = if (o.style == "color") clearPicture(context, uri) else wideJpeg(context, uri); removes = false } }
    val hasPicture = picture != null || o.imageUrl != null && !removes

    CompositionLocalProvider(LocalBack provides leave) {
        Screen(if (id == null) "New offer" else "Change offer", saved.title.ifEmpty { null }, bottom = {
            Problem(work.problem)
            PrimaryButton(if (id == null) "Add offer" else "Save offer", busy = work.busy, enabled = hasChanges) {
                val problem = o.problem(hasPicture)
                if (problem != null) work.problem = problem
                else run { app.api.save<ShopOfferAnswer>(if (id == null) "vendor/offers" else "vendor/offers/$id", o.body(removes && picture == null), picture?.let { mapOf("image" to it) }.orEmpty()); app.notice = if (id == null) "Your offer is added." else "Your changes are saved."; back() }
            }
        }) { padding ->
            Scroll(padding) {
                BannerSlide(o.banner().copy(title = o.title.ifEmpty { "Your title" }, bannerImageUrl = o.imageUrl.takeUnless { removes }), if (o.style == "picture") 112.dp else 184.dp, picture)
                if (o.style != "color" && !hasPicture) Small("The preview fills in once you choose a picture.")
                CardColumn(space = 12.dp) {
                    SectionTitle("Style")
                    PillPicker(listOf("color" to "Color", "background" to "Picture + text", "picture" to "Picture only"), o.style) { o = o.copy(style = it) }
                    when (o.style) {
                        "color" -> Colors(o) { o = it }
                        "background" -> {
                            Small("Shade behind the text")
                            PillPicker(listOf("none" to "None", "light" to "Light", "medium" to "Medium", "strong" to "Strong"), o.shadeStrength) { o = o.copy(shadeStrength = it) }
                            if (o.shadeStrength != "none") { SwitchRow("My own shade color", "Otherwise dark for white text, and light for dark text.", o.shadeColor != null) { o = o.copy(shadeColor = if (it) "#5b0000" else null) }; o.shadeColor?.let { c -> HexField(c, "Shade color") { o = o.copy(shadeColor = it) } } }
                        }
                        else -> { Small("Picture size"); PillPicker(listOf("fill" to "Fill the width", "whole" to "Show all of it"), o.pictureFit) { o = o.copy(pictureFit = it) } }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ChipButton(if (hasPicture) "Change picture" else "Choose a picture", icon = Icons.Default.PhotoCamera, soft = hasPicture || o.style == "color") { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                        if (hasPicture && o.style == "color") ChipButton("Remove it", soft = true) { picture = null; removes = o.imageUrl != null }
                    }
                    Small(if (o.style == "color") "A picture beside the text is optional. One with a clear background looks best." else "Best size: 1600 × 500.")
                }
                CardColumn(space = 12.dp) {
                    SectionTitle("Words", note = if (o.style == "picture") "The name is not shown on the banner." else null)
                    Field(o.title, { o = o.copy(title = it.take(200)) }, if (o.style == "picture") "Name" else "Title", prompt = if (o.style == "picture") "Eid sale" else "Hot & Crispy Offer")
                    if (o.style != "picture") {
                        Field(o.subtitle.orEmpty(), { o = o.copy(subtitle = it.take(255)) }, "Line under the title", prompt = "Get up to 20% off")
                        PillPicker(listOf("light" to "White text", "dark" to "Dark text"), o.textColor) { o = o.copy(textColor = it) }
                        PillPicker(listOf("left" to "Left", "center" to "Center", "right" to "Right"), o.textAlign) { o = o.copy(textAlign = it) }
                    }
                }
                CardColumn(space = 12.dp) {
                    SectionTitle("What it is")
                    PillPicker(listOf("offer" to "Offer", "promotion" to "Promotion"), o.type) { o = o.copy(type = it) }
                    if (o.type == "offer") Field(o.discountPercent.orEmpty(), { o = o.copy(discountPercent = it.amount()) }, "Discount in percent, paid by your shop", type = KeyboardType.Decimal, prompt = "20") else Small("A promotion shows something new and takes no money off.")
                }
                CardColumn(space = 12.dp) {
                    SectionTitle("Where it leads")
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { listOf(null to "My whole shop", "product" to "A dish", "category" to "A category", "url" to "A web page").forEach { (value, label) -> ChipButton(label, soft = o.targetType != value) { o = o.copy(targetType = value, targetId = null); search = "" } } }
                    if (o.targetType == "url") Field(o.targetUrl.orEmpty(), { o = o.copy(targetUrl = it.take(500)) }, "Web page address", type = KeyboardType.Uri, prompt = "https://…")
                    if (o.targetType == "product" || o.targetType == "category") targets.Show { t ->
                        val all = if (o.targetType == "product") t.products else t.categories
                        val found = all.filter { it.id == o.targetId } + all.filter { it.id != o.targetId && it.name.contains(search.trim(), ignoreCase = true) }
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (all.size > 12) Field(search, { search = it }, "Search", Icons.Default.Search, prompt = "Type a name")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { found.take(12).forEach { ChipButton(it.name, icon = Icons.Default.Check.takeIf { _ -> it.id == o.targetId }, soft = it.id != o.targetId) { o = o.copy(targetId = it.id) } } }
                            if (found.size > 12) Small("${found.size - 12} more. Search to find them.")
                        }
                    }
                }
                CardColumn(space = 12.dp) {
                    SectionTitle("When", note = "Leave both off to show it all the time.")
                    Moment("Starts", o.validFrom, "T09:00") { o = o.copy(validFrom = it) }
                    Moment("Ends", o.validTo, "T23:59") { o = o.copy(validTo = it) }
                    SwitchRow("Show the banner", null, o.isActive) { o = o.copy(isActive = it) }
                    Field("${o.sortOrder}", { o = o.copy(sortOrder = it.filter(Char::isDigit).take(4).toIntOrNull() ?: 0) }, "Place in the list, lowest first", type = KeyboardType.Number)
                }
                if (id != null) SoftButton("Delete this offer", icon = Icons.Outlined.Delete, red = true, enabled = !work.busy) { deletes = true }
            }
        }
    }
    if (leaves) AlertDialog({ leaves = false }, title = { Text("Leave without saving?") }, text = { Text("What you changed here is lost.") }, dismissButton = { TextButton({ leaves = false }) { Text("Keep editing") } }, confirmButton = { TextButton({ leaves = false; back() }) { Text("Leave", color = Red) } })
    if (deletes) AlertDialog({ deletes = false }, title = { Text("Delete this offer?") }, text = { Text("It cannot be brought back. To only hide it, turn off Show the banner.") }, dismissButton = { TextButton({ deletes = false }) { Text("Keep it") } },
        confirmButton = { TextButton({ deletes = false; run { app.api.call("DELETE", "vendor/offers/$id"); app.notice = "The offer is deleted."; back() } }) { Text("Delete", color = Red) } })
}

@OptIn(ExperimentalLayoutApi::class)
@Composable private fun Colors(o: ShopOffer, set: (ShopOffer) -> Unit) {
    val mode = if (o.colorFrom == null) "brand" else if (o.colorTo == null) "one" else "gradient"
    PillPicker(listOf("brand" to "App colors", "one" to "One color", "gradient" to "Gradient"), mode) {
        set(when (it) { "brand" -> o.copy(colorFrom = null, colorTo = null); "one" -> o.copy(colorFrom = o.colorFrom ?: bannerPresets[0].from, colorTo = null); else -> o.copy(colorFrom = o.colorFrom ?: bannerPresets[0].from, colorTo = o.colorTo ?: bannerPresets[0].to) })
    }
    if (mode == "brand") return
    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        bannerPresets.forEach { p ->
            val on = o.colorFrom == p.from && (mode == "one" || o.colorTo == p.to)
            val from = hexColor(p.from)!!
            Box(Modifier.size(42.dp).border(if (on) 2.5.dp else 0.dp, if (on) accent else Color.Transparent, CircleShape).padding(4.dp).clip(CircleShape).background(Brush.linearGradient(listOf(from, if (mode == "one") from else hexColor(p.to)!!))).press(label = p.name) { set(o.copy(colorFrom = p.from, colorTo = p.to.takeIf { mode == "gradient" }, textColor = p.text)) })
        }
    }
    HexField(o.colorFrom.orEmpty(), if (mode == "one") "Color" else "First color") { set(o.copy(colorFrom = it)) }
    if (mode == "gradient") {
        HexField(o.colorTo.orEmpty(), "Second color") { set(o.copy(colorTo = it)) }
        PillPicker(listOf(90 to "Across", 135 to "Corner", 180 to "Down"), o.gradientAngle) { set(o.copy(gradientAngle = it)) }
    }
}

@Composable private fun HexField(value: String, label: String, onChange: (String) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.Bottom) {
    Field(value, { onChange("#" + it.filter { c -> c.isDigit() || c.lowercaseChar() in 'a'..'f' }.lowercase().take(6)) }, label, modifier = Modifier.weight(1f), prompt = "#c2410c")
    Box(Modifier.padding(bottom = 6.dp).size(44.dp).background(hexColor(value) ?: Fill, CircleShape).border(0.8.dp, Line, CircleShape))
}

/** A day and a time, on the platform's clock like the website's form. */
@Composable private fun Moment(label: String, value: String?, usual: String, onChange: (String?) -> Unit) {
    val context = LocalContext.current
    SwitchRow(label, value?.let(::localTime), value != null) { onChange(if (it) "${java.time.LocalDate.now()}$usual" else null) }
    if (value != null) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        val day = runCatching { java.time.LocalDate.parse(value.substringBefore('T')) }.getOrDefault(java.time.LocalDate.now())
        val time = value.substringAfter('T').take(5)
        ChipButton("Change the day", icon = Icons.Outlined.CalendarToday, soft = true) { DatePickerDialog(context, { _, y, m, d -> onChange("${java.time.LocalDate.of(y, m + 1, d)}T$time") }, day.year, day.monthValue - 1, day.dayOfMonth).show() }
        ChipButton("Change the time", icon = Icons.Default.Schedule, soft = true) { TimePickerDialog(context, { _, h, m -> onChange("${day}T%02d:%02d".format(java.util.Locale.ROOT, h, m)) }, time.substringBefore(':').toIntOrNull() ?: 9, time.substringAfter(':').toIntOrNull() ?: 0, false).show() }
    }
}

// Sizes, ingredients, toppings and drinks

private val extraWords = mapOf("sizes" to ("size" to "Large"), "ingredients" to ("ingredient" to "Lettuce"), "toppings" to ("topping" to "Extra cheese"), "drinks" to ("drink" to "Cola"))

@Composable fun ExtrasScreen() {
    val app = LocalApp.current
    var kind by rememberSaveable { mutableStateOf("sizes") }
    var text by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    var edits by remember { mutableStateOf<ShopExtra?>(null) }
    LaunchedEffect(text) { delay(350); search = text.trim() }
    val k = kind
    val words = search
    val pages = rememberPages("extras/$kind/$search", alwaysAsks = true) { Pages<ShopExtra>({ it.id }) { page -> app.api.get("vendor/extras/$k", buildMap { put("page", "$page"); if (words.isNotEmpty()) put("search", words) }) } }
    val one = extraWords[kind]!!.first
    Screen("Sizes and extras", "Your own, to pick from when you add a dish", bottom = { PrimaryButton("Add a $one".replace("Add a i", "Add an i"), icon = Icons.Default.Add) { edits = ShopExtra(0, "") } }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { PillPicker(listOf("sizes" to "Sizes", "ingredients" to "Ingredients", "toppings" to "Toppings", "drinks" to "Drinks"), kind) { kind = it } }
            item { Field(text, { text = it }, "Search", Icons.Default.Search, prompt = "Type a name") }
            items(pages.items.orEmpty(), key = { it.id }) { e ->
                Row(Modifier.press(!e.isGlobal, "Change ${e.name}") { edits = e }.fillMaxWidth().card().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    if (kind != "sizes") ExtraPicture(kind, e, null, Modifier.size(46.dp))
                    Column(Modifier.weight(1f)) { Text(e.name, fontWeight = FontWeight.SemiBold); listOfNotNull((e.defaultPrice ?: e.price)?.let(Show::money), e.volume, e.drinkType).joinToString(" · ").takeIf { it.isNotEmpty() }?.let { Small(it) } }
                    if (e.isGlobal) Tag("Shared", Teal) else if (!e.isActive) Tag("Off", Grey)
                    if (!e.isGlobal) Icon(Icons.Outlined.Edit, null, Modifier.size(20.dp), Grey)
                }
            }
            if (pages.items?.isEmpty() == true) item { Empty(Icons.Default.SearchOff, "Nothing here yet", if (search.isEmpty()) "Add your own here. The shared ones are already there when you add a dish." else "Try another word.") }
            pageEnd(pages)
        }
    }
    edits?.let { e -> ExtraForm(kind, e, { edits = null }) { new -> pages.items = if (e.id == 0) listOf(new) + pages.items.orEmpty() else pages.items?.map { if (it.id == new.id) new else it }; edits = null } }
}

@Composable private fun ExtraPicture(kind: String, e: ShopExtra, new: ByteArray?, modifier: Modifier) {
    val shown = remember(new) { new?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    val shape = modifier.clip(cardShape).background(TileColor)
    if (shown != null) Image(shown, null, shape, contentScale = ContentScale.Fit)
    else if (e.imageUrl != null) RemoteImage(e.imageUrl, modifier.clip(cardShape), name = e.name)
    else if (kind == "drinks") DrinkPicture(e.name, e.volume, null, shape.padding(5.dp)) else Image(androidx.compose.ui.res.painterResource(Art.food(e.name)), null, shape.padding(5.dp))
}

@Composable private fun ExtraForm(kind: String, start: ShopExtra, onClose: () -> Unit, onSaved: (ShopExtra) -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val (one, example) = extraWords[kind]!!
    val hasPrice = kind == "toppings" || kind == "drinks"
    var name by remember { mutableStateOf(start.name) }
    var price by remember { mutableStateOf(start.defaultPrice ?: start.price.orEmpty()) }
    var volume by remember { mutableStateOf(start.volume.orEmpty()) }
    var type by remember { mutableStateOf(start.drinkType.orEmpty()) }
    var on by remember { mutableStateOf(start.isActive) }
    var picture by remember { mutableStateOf<ByteArray?>(null) }
    val (work, run) = rememberWork()
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) run { picture = clearPicture(context, uri) } }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.sheet()) {
            PageHeader(if (start.id == 0) "New $one" else "Change $one", null, onClose, close = true)
            Column(Modifier.weight(1f).scrollable().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                if (kind != "sizes") Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ExtraPicture(kind, start.copy(name = name, volume = volume), picture, Modifier.size(84.dp))
                    ChipButton(if (start.imageUrl == null && picture == null) "Add a picture" else "Change picture", icon = Icons.Default.PhotoCamera, soft = true) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                }
                Field(name, { name = it.take(100) }, "Name", prompt = example)
                if (hasPrice) Field(price, { price = it.amount() }, if (kind == "drinks") "Price" else "Usual price", type = KeyboardType.Decimal, prefix = "Rs.", prompt = "50")
                if (kind == "drinks") { Field(volume, { volume = it.take(20) }, "Volume", prompt = "500 ml"); Field(type, { type = it.take(50) }, "Kind of drink", prompt = "Soft drink") }
                CardColumn { SwitchRow("Can be picked for dishes", "Dishes that already have it keep it when you turn this off.", on) { on = it } }
                Problem(work.problem)
                PrimaryButton(if (start.id == 0) "Add" else "Save", busy = work.busy) {
                    if (name.isBlank()) work.problem = "Enter a name."
                    else if (hasPrice && price.toDoubleOrNull() == null) work.problem = "Enter the price."
                    else run {
                        val body = mapOf("name" to name.trim(), "is_active" to on) + when (kind) { "toppings" -> mapOf("default_price" to price); "drinks" -> mapOf("price" to price, "volume" to volume.trim().ifEmpty { null }, "drink_type" to type.trim().ifEmpty { null }); else -> emptyMap() }
                        onSaved(app.api.save<ShopExtraAnswer>("vendor/extras/$kind" + if (start.id == 0) "" else "/${start.id}", body, picture?.let { mapOf("image" to it) }.orEmpty()).item)
                    }
                }
            }
        }
    }
}
