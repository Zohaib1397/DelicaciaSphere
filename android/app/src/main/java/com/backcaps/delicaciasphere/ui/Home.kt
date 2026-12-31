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
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import kotlinx.coroutines.*

@Composable fun HomeScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val context = LocalContext.current
    var places by remember { mutableStateOf(false) }
    val home = rememberLoaded(app.reloadKey, name = "home") { app.api.get<HomeAnswer>("home").also { app.favoriteIds += it.favoriteIds } }

    fun open(banner: Banner) {
        val href = banner.href ?: return
        if (banner.isExternal) { if (href.startsWith("https://")) context.open(href); return }
        val path = href.substringBefore('?').trim('/').split('/')
        val dish = href.substringAfter("dish=", "").substringBefore('&').toIntOrNull()
        when {
            path.size != 2 -> Unit
            path[0] == "shops" -> go(if (dish != null) DishRoute(path[1], dish) else ShopRoute(path[1]))
            path[0] == "categories" -> path[1].toIntOrNull()?.let { id -> go(ShopsRoute(id, home.value?.categories?.find { it.id == id }?.name ?: banner.title)) }
        }
    }

    TabScreen {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.weight(1f).press { places = true }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                IconCircle(Icons.Default.Place)
                Column { Small("Deliver to")
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(app.place?.details ?: "Choose location", Modifier.weight(1f, false), fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Icon(Icons.Default.KeyboardArrowDown, null, Modifier.size(20.dp))
                } }
            }
            RoundIcon(Icons.AutoMirrored.Outlined.Assignment, "My orders") { go(OrdersRoute) }
            Box { RoundIcon(Icons.Outlined.Notifications, "Notifications", Modifier.ringOn(app.unread.notifications)) { go(NotificationsRoute) }; CountBadge(app.unread.notifications, Modifier.align(Alignment.TopEnd)) }
        }
        Row(Modifier.press { go(SearchRoute) }.fillMaxWidth().card(RoundedCornerShape(14.dp)).heightIn(min = 50.dp).padding(horizontal = 16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(Icons.Default.Search, null, tint = accent); Text("Search dishes and shops", color = Grey)
        }
        if (app.needsEmailVerification) VerifyEmail()
        home.Show { h ->
            Column(verticalArrangement = Arrangement.spacedBy(22.dp)) {
                if (h.offers.isNotEmpty()) LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(h.offers) { b -> BannerCard(b, Modifier.fillParentMaxWidth(if (h.offers.size > 1) 0.94f else 1f)) { open(b) } } }
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionTitle("Browse by category")
                    Edge { LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        items(h.categories, key = { it.id }) { c ->
                            Column(Modifier.width(76.dp).press { go(ShopsRoute(c.id, c.name)) }, Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally) {
                                DishPhoto(c.imageUrl, c.name, 68.dp)
                                Text(c.name, fontSize = 11.5.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    } }
                }
                if (h.shops.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) { SectionTitle("Popular shops", Modifier.weight(1f)); ChipButton("See all", soft = true) { go(ShopsRoute()) } }
                    Edge { LazyRow(contentPadding = PaddingValues(16.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) { items(h.shops, key = { it.id }) { ShopCardView(it, Modifier.width(272.dp)) } } }
                }
                SectionTitle("Recommended for you")
                DishGrid(h.dishes)
            }
        }
    }
    if (places) PlacePicker { places = false }
}

@Composable private fun BannerCard(banner: Banner, modifier: Modifier, onClick: () -> Unit) =
    Box(modifier.press(onClick = onClick).card()) {
        Box(Modifier.fillMaxWidth().heightIn(min = 146.dp)) {
            Image(painterResource(R.drawable.doodle), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
            if (banner.bannerImageUrl != null) RemoteImage(banner.bannerImageUrl, Modifier.align(Alignment.CenterEnd).size(128.dp, 146.dp), 800, banner.title)
            else Row(Modifier.align(Alignment.CenterEnd).padding(end = 10.dp), Arrangement.spacedBy((-14).dp), Alignment.Bottom) {
                Image(painterResource(R.drawable.meal_burger), null, Modifier.size(74.dp).zIndex(1f))
                Image(painterResource(R.drawable.meal_fries), null, Modifier.padding(bottom = 6.dp).size(66.dp))
            }
            Column(Modifier.align(Alignment.CenterStart).padding(16.dp).padding(end = 130.dp), Arrangement.spacedBy(6.dp)) {
                Text(banner.title, fontFamily = butterChicken, fontSize = 26.sp, lineHeight = 31.sp, maxLines = 2)
                banner.subtitle?.let { Small(it, lines = 2) }
                if (banner.href != null) Text("Order now", Modifier.background(accent, CircleShape).padding(14.dp, 6.dp), Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
            }
        }
    }

@Composable fun VerifyEmail() {
    val app = LocalApp.current
    val (work, run) = rememberWork()
    Column(Modifier.fillMaxWidth().background(Orange.copy(alpha = 0.09f), RoundedCornerShape(14.dp)).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(Icons.Outlined.MarkEmailUnread, null, tint = Orange)
            Text("Open the link we emailed you to verify your address.", Modifier.weight(1f), fontSize = 13.sp)
            ChipButton("Send again", soft = true, enabled = !work.busy) { run { app.notice = app.api.post<MessageAnswer>("auth/email/verification-link").message } }
        }
        Problem(work.problem)
    }
}

/** Lets a row scroll to the edges of the screen, past the padding of its page. */
@Composable fun Edge(content: @Composable () -> Unit) = Box(Modifier.layout { measurable, constraints ->
    val extra = 32.dp.roundToPx()
    val placeable = measurable.measure(constraints.copy(minWidth = constraints.maxWidth + extra, maxWidth = constraints.maxWidth + extra))
    layout(constraints.maxWidth, placeable.height) { placeable.place(-extra / 2, 0) }
}) { content() }
