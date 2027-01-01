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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

@OptIn(ExperimentalFoundationApi::class)
@Composable fun ShopScreen(slug: String) {
    val app = LocalApp.current
    val go = LocalGo.current
    val loaded = rememberLoaded(app.reloadKey, name = "shop/$slug") { app.api.get<ShopAnswer>("shops/$slug").also { app.favoriteIds += it.favoriteIds } }
    val list = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var hours by remember { mutableStateOf(false) }

    Screen(loaded.value?.shop?.name ?: "Shop", loaded.value?.shop?.let { if (it.isOpen) "Open now · ${today(it, app.config?.timezone)}" else "Closed now" }, floating = { BucketBar() }) { padding ->
        val answer = loaded.value
        if (answer == null) { Box(Modifier.padding(padding).padding(16.dp)) { loaded.Show { } }; return@Screen }
        val shop = answer.shop
        // Where each part of the menu starts: cover, info and chips come before the first.
        val starts = buildList { var at = 3; answer.sections.forEach { add(it.title to at); at += it.products.size + 1 }; if (answer.drinks.isNotEmpty()) add("Drinks" to at) }
        val current by remember(answer) { derivedStateOf { starts.lastOrNull { it.second <= list.firstVisibleItemIndex + 1 } ?: starts.firstOrNull() } }
        LazyColumn(Modifier.fillMaxSize().padding(padding), list, contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(18.dp))) {
                    RemoteImage(shop.coverUrl, Modifier.fillMaxSize(), 1200, shop.name, grey = !shop.isOpen)
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0.3f to Color.Transparent, 1f to Color(0xCC000000))))
                    Row(Modifier.align(Alignment.BottomStart).padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                        RemoteImage(shop.logoUrl, Modifier.size(60.dp).border(2.5.dp, Color.White, RoundedCornerShape(14.dp)).clip(RoundedCornerShape(14.dp)), name = shop.name)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            OpenTag(shop.isOpen)
                            shop.address?.let { Small(it, color = Color.White, lines = 2) }
                        }
                    }
                }
            }
            item {
                if (answer.offers.isNotEmpty()) { BannerPager(answer.offers); Spacer(Modifier.height(12.dp)) }
                CardColumn {
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                        Row(Modifier.clickable { go(ReviewsRoute(slug)) }.heightIn(min = 40.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) { Rating(answer.rating.average, answer.rating.count); Small("Reviews"); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), Grey) }
                        Row(Modifier.clickable(onClickLabel = "All opening hours") { hours = !hours }.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) { Fact(Icons.Default.Schedule, today(shop, app.config?.timezone)); Icon(if (hours) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown, null, Modifier.size(18.dp), Grey) }
                    }
                    if (shop.isTooFar) Small("This shop does not deliver to your place.", color = Orange)
                    if (hours) shop.openingHours.forEach { h -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Small(h.day.replaceFirstChar { it.uppercase() }); Small(span(h)) } }
                    @OptIn(ExperimentalLayoutApi::class) FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Show.distance(shop.distanceKm)?.let { Tag(it, Grey) }; shop.orderTypes.forEach { Tag(it.label, Teal) } }
                }
            }
            stickyHeader {
                Edge { Row(Modifier.fillMaxWidth().background(Canvas).horizontalScroll(rememberScrollState()).padding(16.dp, 8.dp), Arrangement.spacedBy(8.dp)) {
                    starts.forEach { (title, at) ->
                        ChipButton(title, soft = current?.second != at) { scope.launch { list.animateScrollToItem(at, -170) } }
                    }
                } }
            }
            answer.sections.forEach { section ->
                item(key = section.key) { SectionTitle(section.title, Modifier.padding(top = 6.dp)) }
                items(section.products, key = { "${section.key}-${it.id}" }) { p ->
                    Row(Modifier.press { go(DishRoute(slug, p.id)) }.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) {
                            Text(p.title, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                            p.description?.let { Small(it, lines = 2) }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                if (p.sizes.isNotEmpty()) Small("From")
                                Money(p.price)
                                p.offerPercent?.let { Tag(Show.percent(it), Red) }
                            }
                        }
                        DishPhoto(p.imageUrl, p.title, 84.dp)
                    }
                }
            }
            if (answer.drinks.isNotEmpty()) {
                item(key = "drinks") { SectionTitle("Drinks", Modifier.padding(top = 6.dp)) }
                items(answer.drinks, key = { "drink-${it.id}" }) { drink ->
                    val (work, run) = rememberWork()
                    Row(Modifier.fillMaxWidth().card().padding(10.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        DrinkPicture(drink.name, drink.volume, drink.imageUrl, Modifier.size(52.dp, 58.dp).background(TileColor, RoundedCornerShape(12.dp)).padding(5.dp))
                        Column(Modifier.weight(1f)) { Text(drink.name, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold); Small(listOfNotNull(drink.volume, Show.money(drink.price)).joinToString(" · ")) }
                        ChipButton("Add", icon = Icons.Default.Add, enabled = !work.busy) { run { app.add("bucket/shops/$slug/drinks/${drink.id}", mapOf("quantity" to 1)) { app.notice = "${drink.name} is in your bucket." } } }
                    }
                }
            }
        }
    }
}

private fun span(h: ShopDetail.Hours) = if (h.isOpen) "${h.opens} – ${h.closes}" else "Closed"
/** Opening hours are in the shop's timezone, not the phone's. */
private fun today(shop: ShopDetail, zone: String?): String {
    val day = java.time.LocalDate.now(runCatching { java.time.ZoneId.of(zone) }.getOrDefault(java.time.ZoneId.of("Asia/Karachi"))).dayOfWeek.name.lowercase()
    return shop.openingHours.find { it.day == day }?.let(::span) ?: "Hours"
}

/** Appears once something is in the bucket, with the server's own total. */
@Composable fun BucketBar() {
    val bucket = LocalApp.current.bucket ?: return
    val go = LocalGo.current
    if (bucket.itemCount > 0) Button({ go(BucketRoute) }, Modifier.fillMaxWidth().padding(16.dp, 6.dp).heightIn(min = 52.dp), shape = RoundedCornerShape(18.dp)) {
        Box(Modifier.size(28.dp).background(Color.White, CircleShape), Alignment.Center) { Text("${bucket.itemCount}", color = accent, fontSize = 13.sp, fontWeight = FontWeight.SemiBold) }; Text("View your bucket", Modifier.weight(1f).padding(start = 12.dp), fontSize = 15.5.sp, fontWeight = FontWeight.Medium); Money(bucket.total, 16)
    }
}
