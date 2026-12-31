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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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

@Composable fun OrdersScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    var filter by rememberSaveable { mutableStateOf("running") }
    val pages = rememberPages("orders", alwaysAsks = true) { Pages<Order>({ it.orderNumber }) { app.api.get("orders", mapOf("page" to "$it")) } }
    Screen("My orders") { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { PillPicker(listOf("running" to "Running", "delivered" to "Completed", "cancelled" to "Cancelled"), filter) { filter = it } }
            val shown = pages.items.orEmpty().filter { if (filter == "running") it.isRunning else it.status.value == filter }
            items(shown, key = { it.orderNumber }) { order ->
                CardColumn(Modifier.press { go(OrderRoute(order.orderNumber)) }, 6.dp) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) { Text(order.shop?.name ?: "Order", Modifier.weight(1f), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); StatusTag(order.status) }
                    Small(order.itemSummary.orEmpty(), lines = 2)
                    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Money(order.totalPrice); Small(Show.time(order.createdAt)) }
                    if (order.isRunning) {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Fact(if (order.isDelivery) Icons.Default.DeliveryDining else Icons.Default.ShoppingBag, order.deliveryType.label); Spacer(Modifier.weight(1f))
                            if (order.isDelivery) ChipButton("Track", icon = Icons.Default.NearMe, soft = true) { go(TrackRoute(order.orderNumber)) }
                            ChipButton("View") { go(OrderRoute(order.orderNumber)) }
                        }
                    } else if (order.status.value == "delivered") {
                        HorizontalDivider(Modifier.padding(vertical = 4.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Fact(if (order.isDelivery) Icons.Default.DeliveryDining else Icons.Default.ShoppingBag, order.deliveryType.label); Spacer(Modifier.weight(1f))
                            ChipButton("View", soft = true) { go(OrderRoute(order.orderNumber)) }
                            ReorderButton(order.orderNumber)
                        }
                    }
                }
            }
            if (pages.items != null && pages.next == null && shown.isEmpty()) item { Empty(Icons.Outlined.TakeoutDining, "Nothing here yet", "Your orders will show up here.") }
            pageEnd(pages)
        }
    }
}

/** Puts the same dishes in the bucket, for the customer to look over. It never places the order. */
@Composable fun ReorderButton(number: String, wide: Boolean = false) {
    val app = LocalApp.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf(false) }
    val reorder: () -> Unit = { if (!busy) { busy = true; scope.launch { try { app.reorder(number) { go(BucketRoute) } } finally { busy = false } } } }
    if (wide) PrimaryButton("Reorder", icon = Icons.Default.Refresh, busy = busy, onClick = reorder)
    else ChipButton(if (busy) "Adding…" else "Reorder", icon = Icons.Default.Refresh, onClick = reorder)
}

@Composable fun StatusTag(status: ValueLabel) = Tag(status.label, when (status.value) { "cancelled" -> Red; "delivered" -> Green; else -> Orange })

/** Keeps an order fresh: live events when signed in, a timer for guests or when live is off. */
@Composable private fun KeepFresh(number: String, running: Boolean, reload: suspend () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    LaunchedEffect(number) { if (app.isSignedIn) app.live.listen("private-order.$number") { scope.launch { reload() } } }
    LaunchedEffect(running) { while (running) { delay(if (app.isSignedIn && app.config?.live != null) 60_000 else 15_000); reload() } }
}

@Composable fun OrderScreen(number: String) {
    val app = LocalApp.current
    val go = LocalGo.current
    val context = LocalContext.current
    val loaded = rememberLoaded(number, name = "order/$number", alwaysAsks = true) { app.api.get<OrderAnswer>("orders/$number") }
    var asks by remember { mutableStateOf(false) }
    var reviews by remember { mutableStateOf(false) }
    val (work, run) = rememberWork()
    KeepFresh(number, loaded.value?.order?.isRunning ?: true) { loaded.reload() }
    Screen(loaded.value?.order?.shop?.name ?: "Your order", "Order $number", trailing = { loaded.value?.order?.status?.let { StatusTag(it) } }) { padding ->
        Scroll(padding) {
            loaded.Show { answer ->
                val order = answer.order
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (order.isRunning) CardColumn { OrderSteps(order) }
                    order.cancelReason?.let { CardColumn { Problem(it) } }
                    if (order.isRunning && order.isDelivery) PrimaryButton("Track your order", icon = Icons.Outlined.Map) { go(TrackRoute(number)) }
                    if (order.status.value == "delivered") ReorderButton(number, wide = true)
                    answer.chats.forEach { c -> SoftButton("Chat with ${c.title}" + if (c.unread > 0) " (${c.unread})" else "", icon = Icons.Outlined.QuestionAnswer) { go(ChatRoute(c.id, c.title)) } }
                    CardColumn(space = 14.dp) {
                        SectionTitle("Items")
                        order.items.forEach { item ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (Art.drink(item.title, null) != null && item.imageUrl == null) DrinkPicture(item.title, null, null, Modifier.size(54.dp).background(TileColor, CircleShape).padding(5.dp)) else DishPhoto(item.imageUrl, item.title, 54.dp)
                                Column(Modifier.weight(1f)) { Text("${item.quantity} × ${item.title}", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold); if (item.details.isNotEmpty()) Small(item.details); item.note?.let { Fact(Icons.AutoMirrored.Outlined.Comment, it) } }
                                Money(item.totalPrice, 14)
                            }
                        }
                    }
                    CardColumn {
                        SectionTitle(order.deliveryType.label)
                        order.deliveryAddress?.let { Line(Icons.Outlined.Place, it) }
                        order.tableNumber?.let { Line(Icons.Outlined.TableRestaurant, "Table $it") }
                        order.additionalInfo?.let { Line(Icons.AutoMirrored.Outlined.Comment, it) }
                        Line(Icons.Outlined.CalendarToday, Show.time(order.createdAt))
                        order.shop?.phoneNumber?.let { ChipButton("Call the shop", icon = Icons.Default.Phone, soft = true) { context.open("tel:$it") } }
                    }
                    CardColumn {
                        SectionTitle("Bill details")
                        order.subtotal?.let { BillRow("Subtotal", it) }
                        order.offerDiscount?.takeUnless(Show::isZero)?.let { BillRow("Offers", it, minus = true) }
                        order.promoDiscount?.takeUnless(Show::isZero)?.let { BillRow("Promo code", it, minus = true) }
                        if (order.isDelivery) order.deliveryCost?.let { BillRow("Delivery", it) }
                        order.incomeTax?.takeUnless(Show::isZero)?.let { BillRow("Income tax", it) }
                        order.serviceCharge?.takeUnless(Show::isZero)?.let { BillRow("Service charge", it) }
                        HorizontalDivider()
                        BillRow("Total", order.totalPrice, total = true)
                    }
                    order.review?.let { SectionTitle("Your review"); ReviewCard(it) }
                    if (answer.canReview) PrimaryButton("Rate your order", icon = Icons.Default.Star) { reviews = true }
                    if (answer.canCancel) SoftButton("Cancel order", red = true, enabled = !work.busy) { asks = true }
                    Problem(work.problem)
                }
            }
        }
    }
    if (asks) AlertDialog({ asks = false }, title = { Text("Cancel this order?") }, dismissButton = { TextButton({ asks = false }) { Text("Keep it") } }, confirmButton = {
        TextButton({ asks = false; run { try { app.api.call("PUT", "orders/$number/cancel"); app.notice = "Your order is cancelled." } finally { loaded.reload() } } }) { Text("Cancel Order", color = Red) }
    })
    if (reviews) ReviewDialog(number, { reviews = false }) { loaded.reload(); reviews = false }
}

@Composable private fun Line(icon: ImageVector, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Icon(icon, null, Modifier.size(19.dp), accent); Text(text, color = Grey, fontSize = 14.sp) }

/** The estimate, what is happening now, and the four round steps of the design. */
@Composable fun OrderSteps(order: Order) {
    val steps = listOf(Icons.Outlined.Verified to "Accepted", Icons.Outlined.OutdoorGrill to "Preparing",
        if (order.isDelivery) Icons.Outlined.DeliveryDining to "On the way" else Icons.Outlined.NotificationsActive to "Ready", Icons.Outlined.Inventory2 to if (order.isDelivery) "Delivered" else "Done")
    val reached = when (order.status.value) { "accepted" -> 1; "preparing" -> 2; "ready" -> if (order.isDelivery) 2 else 3; "picked_up" -> 3; "delivered" -> 4; else -> 0 }
    Column(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
        motionForStatus(order.status.value)?.let { Motion(it, Modifier.size(112.dp)) }
        if (order.isRunning) order.estimatedDeliveryMins?.let { Row { Text(if (order.status.value == "picked_up") "Arriving in about " else "Ready in about ", fontSize = 17.sp, fontWeight = FontWeight.SemiBold); Text("$it min", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = accent) } }
        Text(order.timeline.lastOrNull()?.note ?: order.status.label, color = Grey, fontSize = 14.sp, textAlign = TextAlign.Center)
        Row {
            steps.forEachIndexed { i, (icon, name) ->
                val done = i < reached
                Column(Modifier.width(62.dp).semantics(mergeDescendants = true) { contentDescription = "$name, ${if (done) "done" else "not yet"}" }, Arrangement.spacedBy(5.dp), Alignment.CenterHorizontally) {
                    Icon(if (done) Icons.Default.Check else icon, null, Modifier.breathe(order.isRunning && i == reached).bounceOn(done).size(38.dp).background(if (done) accent else accent.copy(alpha = 0.10f), CircleShape).padding(9.dp), if (done) Color.White else accent)
                    Text(name, fontSize = 10.5.sp, lineHeight = 14.sp, color = if (done) Ink else Grey, fontWeight = FontWeight.Medium, maxLines = 1)
                }
                if (i < steps.lastIndex) HorizontalDivider(Modifier.weight(1f).padding(top = 18.dp), 2.dp, if (i + 1 < reached) accent else com.backcaps.delicaciasphere.ui.Line)
            }
        }
    }
}

@Composable fun TrackScreen(number: String) {
    val app = LocalApp.current
    val go = LocalGo.current
    val context = LocalContext.current
    val loaded = rememberLoaded(number, name = "order/$number", alwaysAsks = true) { app.api.get<OrderAnswer>("orders/$number") }
    KeepFresh(number, loaded.value?.order?.isRunning ?: true) { loaded.reload() }
    Screen("Track your order", loaded.value?.order?.shop?.name) { padding ->
        Box(Modifier.fillMaxSize().padding(top = padding.calculateTopPadding())) {
            var sheet by remember { mutableIntStateOf(0) }
            val density = androidx.compose.ui.platform.LocalDensity.current
            val answer = loaded.value
            val t = answer?.tracking
            PlacesMap(listOfNotNull(t?.shop?.let { (answer.order.shop?.name ?: "Shop") to it }, t?.destination?.let { "You" to it }, t?.driver?.let { "Driver" to it }), Modifier.fillMaxSize().padding(bottom = with(density) { (sheet.toDp() - 26.dp).coerceAtLeast(0.dp) }))
            Column(Modifier.align(Alignment.BottomCenter).fillMaxWidth().onSizeChanged { sheet = it.height }.shadow(14.dp, RoundedCornerShape(28.dp, 28.dp, 0.dp, 0.dp)).background(Color.White, RoundedCornerShape(28.dp, 28.dp, 0.dp, 0.dp)).navigationBarsPadding().padding(18.dp), Arrangement.spacedBy(14.dp)) {
                loaded.Show { a ->
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        a.order.driver?.let { driver ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                InitialAvatar(driver.name)
                                Column(Modifier.weight(1f)) { Text(driver.name, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold); driver.phone?.let { Small(it) } }
                                a.chats.find { it.kind == "driver" }?.let { c -> RoundIcon(Icons.AutoMirrored.Outlined.Message, "Chat with the driver", solid = true) { go(ChatRoute(c.id, c.title)) } }
                                driver.phone?.let { RoundIcon(Icons.Outlined.Phone, "Call the driver", solid = true) { context.open("tel:$it") } }
                            }
                        }
                        OrderSteps(a.order)
                        if (a.tracking == null) Small("The map shows your order once a driver has it.")
                    }
                }
            }
        }
    }
}

@Composable private fun ReviewDialog(number: String, onClose: () -> Unit, onDone: suspend () -> Unit) {
    val app = LocalApp.current
    var rating by remember { mutableIntStateOf(0) }
    var comment by remember { mutableStateOf("") }
    val (work, run) = rememberWork()
    AlertDialog(onClose, title = { Text("Rate your order") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row { (1..5).forEach { n -> IconButton({ rating = n }) { Icon(if (n <= rating) Icons.Default.Star else Icons.Default.StarBorder, "$n stars", Modifier.size(36.dp), if (n <= rating) Yellow else Grey) } } }
            Field(comment, { comment = it }, "How was it?", lines = 5, prompt = "Tell others about the food")
            Small("A review cannot be changed later.")
            Problem(work.problem)
        }
    }, dismissButton = { TextButton(onClose) { Text("Close") } }, confirmButton = {
        TextButton({ if (rating == 0) work.problem = "Choose how many stars." else run { app.api.call("POST", "orders/$number/review", buildMap { put("rating", rating); if (comment.isNotBlank()) put("comment", comment.trim().take(1000)) }); onDone() } }, enabled = !work.busy) { Text("Send review") }
    })
}
