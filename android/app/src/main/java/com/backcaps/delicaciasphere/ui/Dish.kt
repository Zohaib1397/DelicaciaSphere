package com.backcaps.delicaciasphere.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.lazy.grid.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.*
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import kotlinx.coroutines.*

@Composable fun DishScreen(slug: String, id: Int) {
    val app = LocalApp.current
    val back = LocalBack.current
    val loaded = rememberLoaded(app.reloadKey, name = "shop/$slug") { app.api.get<ShopAnswer>("shops/$slug").also { app.favoriteIds += it.favoriteIds } }
    val dish = loaded.value?.dish(id)
    // What the customer picked, sent as it is; the server works out the price.
    var size by rememberSaveable { mutableStateOf<Int?>(null) }
    var toppings by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    var leftOut by rememberSaveable { mutableStateOf(emptyList<Int>()) }
    val drinks = remember { mutableStateMapOf<Int, Int>() }
    var note by rememberSaveable { mutableStateOf("") }
    var quantity by rememberSaveable { mutableIntStateOf(1) }
    val (work, run) = rememberWork()
    LaunchedEffect(dish) { if (size == null) size = dish?.sizes?.firstOrNull()?.id }

    Scaffold(containerColor = Color.White, contentWindowInsets = WindowInsets(0), bottomBar = {
        val shop = loaded.value?.shop
        if (dish != null && shop != null) Column(Modifier.fillMaxWidth().shadow(12.dp).background(Color.White).navigationBarsPadding().imePadding().padding(16.dp, 12.dp), Arrangement.spacedBy(10.dp)) {
            val chosen = dish.sizes.find { it.id == size }
            // Extras and offers are priced by the server, in the bucket.
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Column { Small(chosen?.name ?: "Price"); Money(chosen?.price ?: dish.price, 20) }
                if (toppings.isNotEmpty() || drinks.isNotEmpty()) Small("+ extras", color = Green)
                Spacer(Modifier.weight(1f))
                Stepper(quantity) { quantity = it }
            }
            PrimaryButton(if (shop.isOpen) "Add to bucket" else "Closed now", icon = if (shop.isOpen) Icons.Default.AddShoppingCart else null, busy = work.busy, enabled = shop.isOpen) {
                run {
                    app.add("bucket/products/$id", buildMap {
                        put("quantity", quantity)
                        size?.let { put("size_id", it) }
                        if (toppings.isNotEmpty()) put("topping_ids", toppings)
                        if (leftOut.isNotEmpty()) put("left_out_ingredient_ids", leftOut)
                        if (drinks.isNotEmpty()) put("drinks", drinks.map { (drink, count) -> mapOf("id" to drink, "quantity" to count) })
                        if (note.isNotBlank()) put("note", note.trim().take(255))
                    }) { app.notice = "${dish.title} is in your bucket."; back() }
                }
            }
        }
    }) { padding ->
        Box(Modifier.fillMaxSize().padding(padding)) {
            val scroll = rememberScrollState()
            // Once the photo has scrolled away, the buttons get a bar with the name behind them.
            val past = with(androidx.compose.ui.platform.LocalDensity.current) { 250.dp.toPx() }
            val bar by remember { derivedStateOf { scroll.value > past } }
            val shown by androidx.compose.animation.core.animateFloatAsState(if (bar) 1f else 0f, label = "bar")
            Column(Modifier.fillMaxSize().verticalScroll(scroll), horizontalAlignment = Alignment.CenterHorizontally) {
                if (loaded.value == null) Spacer(Modifier.statusBarsPadding().height(70.dp))
                Box(if (loaded.value == null) Modifier.padding(16.dp) else Modifier) { loaded.Show { shop -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    if (dish == null) { Spacer(Modifier.height(90.dp)); Empty(Icons.Outlined.Restaurant, "Not on the menu now", "Have a look at what else the shop has.", "Go back" to back); return@Column }
                    Box(Modifier.fillMaxWidth().height(330.dp).background(TileColor).drawBehind { val w = this.size.width; drawCircle(Color.White, w * 1.25f, Offset(w * 0.1f, this.size.height * 0.72f + w * 1.25f)) }, Alignment.BottomCenter) { DishPhoto(dish.imageUrl, dish.title, 236.dp, Modifier.padding(bottom = 18.dp)) }
                    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(16.dp, 18.dp, 16.dp, 24.dp), Arrangement.spacedBy(22.dp)) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) { Text(dish.title, Modifier.weight(1f).semantics { heading() }, fontSize = 25.sp, lineHeight = 31.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta); dish.offerPercent?.let { Tag(Show.percent(it), Red) } }
                            dish.description?.let { Text(it, color = Grey) }
                            @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp), itemVerticalAlignment = Alignment.CenterVertically) {
                                Fact(Icons.Default.Storefront, shop.shop.name)
                                dish.preparationTimeMins?.let { Fact(Icons.Default.Schedule, "$it min") }
                                Show.distance(shop.shop.distanceKm)?.let { Fact(Icons.Default.NearMe, it) }
                                if (dish.isFreeDelivery) Fact(Icons.Default.DeliveryDining, "Free delivery", Green)
                                Rating(shop.rating.average, shop.rating.count)
                            }
                        }
                        if (dish.sizes.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            SectionTitle("Choose a size")
                            dish.sizes.forEach { s ->
                                val on = s.id == size
                                val shape = RoundedCornerShape(14.dp)
                                Row(Modifier.fillMaxWidth().heightIn(min = 50.dp).clip(shape).background(if (on) accent.copy(alpha = 0.07f) else Color.White).border(if (on) 1.5.dp else 1.dp, if (on) accent else Line, shape).selectable(on, role = Role.RadioButton) { size = s.id }.padding(horizontal = 14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                                    Icon(if (on) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked, null, tint = if (on) accent else Line)
                                    Text(s.name, Modifier.weight(1f), fontWeight = FontWeight.Medium); Money(s.price)
                                }
                            }
                        }
                        if (dish.ingredients.isNotEmpty()) Options("Ingredients", "Tap what you want left out") { items(dish.ingredients) { i -> OptionTile(i.name, crossed = i.id in leftOut) { leftOut = leftOut.toggle(i.id) } } }
                        if (dish.toppings.isNotEmpty()) Options("Add toppings", "Extras, added to the price") { items(dish.toppings) { t -> OptionTile(t.name, "+ ${Show.money(t.price)}", t.id in toppings) { toppings = toppings.toggle(t.id) } } }
                        if (dish.drinks.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { SectionTitle("Add a drink"); DrinkWheel(dish.drinks, drinks) }
                        Field(note, { note = it }, "Note for the kitchen", lines = 3, prompt = "Extra spicy, well done…")
                    }
                } } }
            }
            Row(Modifier.fillMaxWidth().shadow((6 * shown).dp).background(Color.White.copy(alpha = shown)).statusBarsPadding().padding(10.dp, 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                RoundIcon(Icons.AutoMirrored.Filled.ArrowBack, "Back", onClick = back)
                Text(if (bar) dish?.title.orEmpty() else "", Modifier.weight(1f), fontSize = 18.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Heart(id)
            }
        }
    }
}

@Composable private fun Options(title: String, note: String, content: LazyListScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    SectionTitle(title, note = note)
    Edge { LazyRow(contentPadding = PaddingValues(16.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), content = content) }
}

private fun List<Int>.toggle(id: Int) = if (id in this) this - id else this + id

/** The design's wheel: the middle drink is the large one, and Add puts it on the list below. */
@OptIn(ExperimentalFoundationApi::class)
@Composable private fun DrinkWheel(drinks: List<MenuDrink>, chosen: MutableMap<Int, Int>) {
    val pager = androidx.compose.foundation.pager.rememberPagerState(drinks.size / 2) { drinks.size }
    val scope = rememberCoroutineScope()
    val drink = drinks[pager.currentPage.coerceIn(drinks.indices)]
    BoxWithConstraints(Modifier.fillMaxWidth().height(158.dp).clip(RoundedCornerShape(18.dp)).background(TileColor), Alignment.Center) {
        val edge = (maxWidth - 88.dp) / 2
        Box(Modifier.size(98.dp, 146.dp).shadow(6.dp, RoundedCornerShape(20.dp), spotColor = Color(0x330B1437)).background(Color.White, RoundedCornerShape(20.dp)))
        androidx.compose.foundation.pager.HorizontalPager(pager, contentPadding = PaddingValues(horizontal = edge), pageSize = androidx.compose.foundation.pager.PageSize.Fixed(88.dp)) { page ->
            val away = kotlin.math.abs(pager.currentPage - page + pager.currentPageOffsetFraction).coerceIn(0f, 1f)
            val scale = 1f - away * 0.36f
            val d = drinks[page]
            Box(Modifier.size(88.dp, 150.dp).clickable(null, null, onClickLabel = d.fullName) { scope.launch { pager.animateScrollToPage(page) } }.semantics { contentDescription = d.fullName }) {
                DrinkPicture(d.name, d.volume, d.imageUrl, Modifier.fillMaxSize().padding(vertical = 10.dp).graphicsLayer { scaleX = scale; scaleY = scale; alpha = 1f - away * 0.5f; transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f) })
            }
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(drink.name, fontWeight = FontWeight.SemiBold); Small(listOfNotNull(drink.volume, Show.money(drink.price)).joinToString(" · ")) }
        ChipButton("Add", icon = Icons.Default.Add, enabled = (chosen[drink.id] ?: 0) < 50) { chosen[drink.id] = (chosen[drink.id] ?: 0) + 1 }
    }
    drinks.filter { it.id in chosen }.forEach { d ->
        Row(Modifier.fillMaxWidth().card(RoundedCornerShape(14.dp)).padding(10.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            DrinkPicture(d.name, d.volume, d.imageUrl, Modifier.size(34.dp, 44.dp))
            Column(Modifier.weight(1f)) { Text(d.name, fontSize = 14.sp, fontWeight = FontWeight.Medium); d.volume?.let { Small(it) } }
            Stepper(chosen[d.id] ?: 0, minimum = 0) { n -> if (n > 0) chosen[d.id] = n else chosen.remove(d.id) }
        }
    }
}
