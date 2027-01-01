package com.backcaps.delicaciasphere.partner

import android.media.RingtoneManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.*
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Rings while something waits for an answer, until the person silences it. */
@Composable fun RingFor(ids: List<Int>) {
    val app = LocalApp.current
    val context = LocalContext.current
    LaunchedEffect(ids) {
        if (app.api.demo != null) return@LaunchedEffect
        repeat(if (ids.isEmpty()) 0 else 8) {
            runCatching { RingtoneManager.getRingtone(context, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.play() }
            delay(6_000)
        }
    }
}

@Composable fun ShopHomeScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    var period by rememberSaveable { mutableStateOf("today") }
    val home = rememberLoaded(app.reloadKey, name = "shop-home", alwaysAsks = true) { app.api.get<ShopHome>("vendor") }
    val report = rememberLoaded(name = "report", alwaysAsks = true) { app.api.get<Report>("vendor/report", mapOf("period" to period)) }
    val reviews = rememberLoaded(name = "shop-rating") { app.api.get<ShopReviews>("vendor/reviews").rating }
    LaunchedEffect(period) { if (report.value?.period?.value.let { it != null && it != period }) report.reload() }
    LaunchedEffect(app.user?.id) { app.user?.let { app.live.listen("private-shop.${it.id}") { scope.launch { home.reload(); report.reload() } } } }
    LaunchedEffect(Unit) { while (true) { delay(if (app.config?.live == null) 15_000 else 60_000); home.reload() } }
    RingFor(home.value?.newOrders.orEmpty().map { it.id })

    TabScreen {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Small("Hello there!"); Text(home.value?.shop?.name ?: app.user?.fullName.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            home.value?.let { OpenTag(it.shop.isOpen); Spacer(Modifier.width(8.dp)) }
            Box { RoundIcon(Icons.Outlined.Notifications, "Notifications", Modifier.ringOn(app.unread.notifications)) { go(NotificationsRoute) }; CountBadge(app.unread.notifications, Modifier.align(Alignment.TopEnd)) }
        }
        home.Show { h ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                warnings(h, app.config?.timezone).forEach { (text, isUrgent, page) -> Row(Modifier.press(page != null) { page?.let(go) }.fillMaxWidth().background((if (isUrgent) Red else Orange).copy(alpha = 0.10f), cardShape).padding(14.dp), Arrangement.spacedBy(10.dp)) { Icon(Icons.Default.Info, null, Modifier.size(20.dp), if (isUrgent) Red else Orange); Text(text, Modifier.weight(1f), fontSize = 14.sp); if (page != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Grey) } }
                if (h.newOrders.isNotEmpty()) {
                    SectionTitle("New orders", note = "Accept or reject them soon. The customer is waiting.")
                    h.newOrders.forEach { NewOrderCard(it) { home.reload() } }
                }
                h.orderCounts?.let { c ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        CountCard("Order requests", c.pending, Modifier.weight(1f)) { go(ShopOrdersRoute) }
                        CountCard("Running orders", c.accepted + c.ready, Modifier.weight(1f)) { go(ShopOrdersRoute) }
                    }
                }
            }
        }
        report.value?.let { r -> SalesCard(r, period) { period = it } }
        reviews.value?.let { r ->
            Row(Modifier.press { go(ShopReviewsRoute) }.fillMaxWidth().card().padding(16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Icon(Icons.Default.Star, null, Modifier.size(28.dp), Yellow); Text(r.average ?: "–", fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta)
                Small("${r.count} reviews", Modifier.weight(1f)); Text("See all", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
        report.value?.bestSellers?.takeIf { it.isNotEmpty() }?.let { best -> CardColumn { SectionTitle("Best sellers"); best.take(5).forEach { Row { Text(it.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis); Small("${it.count} sold") } } } }
    }
}

/** What keeps the shop from getting orders, the most urgent first. */
private fun warnings(h: ShopHome, zone: String?) = buildList<Triple<String, Boolean, Any?>> {
    val dues = h.dues
    if (dues != null && dues.isLocked) add(Triple("Your shop is locked until you pay ${Show.money(dues.amount)}. You can still finish the orders you have.", true, PaymentsRoute))
    else if (dues?.state == "due") add(Triple(if (dues.hasWaiting) "Your receipt is waiting for approval." else "${Show.money(dues.amount)} is due${dues.payBy?.let { " by ${Show.lastDay(it, zone)}" }.orEmpty()}.", false, PaymentsRoute))
    if (h.standing.isOverLimit) add(Triple("You owe ${Show.money(h.standing.owes)}, so you get no new orders until you pay.", true, PaymentsRoute))
    else if (h.standing.isNearLimit) add(Triple("You owe ${Show.money(h.standing.owes)}, close to your limit.", false, PaymentsRoute))
    if (!h.shop.hasLocation) add(Triple("Pin your shop on the map, so customers can find you.", false, ShopProfileRoute))
    if (!h.shop.hasHours) add(Triple("Set your opening hours.", false, ShopProfileRoute))
    if (h.shop.orderTypes.isEmpty() && !h.standing.isOverLimit && dues?.isLocked != true) add(Triple("Your shop takes no orders now. Turn on delivery, pickup or dine-in.", true, ShopDeliveryRoute))
    if (h.shop.missingDrivers != null) add(Triple("Delivery is on, but no driver is available.", false, ShopDeliveryRoute))
    if (h.menu.products == 0) add(Triple("Add your first dish, so customers can order.", false, DishEditRoute()))
}

@Composable private fun NewOrderCard(order: ShopHome.NewOrder, onDone: suspend () -> Unit) {
    val app = LocalApp.current
    val go = LocalGo.current
    val (work, run) = rememberWork()
    var rejects by remember { mutableStateOf(false) }
    CardColumn(Modifier.press { go(ShopOrderRoute(order.orderNumber)) }) {
        Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(order.orderNumber, fontWeight = FontWeight.SemiBold); Small(order.type) }; Money(order.totalPrice, 17) }
        Problem(work.problem)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PrimaryButton("Approve", Modifier.weight(1f), busy = work.busy) { run { try { app.api.put<ShopOrderAnswer>("vendor/orders/${order.orderNumber}/status", mapOf("step" to "accept")) } finally { onDone() } } }
            SoftButton("Reject", Modifier.weight(1f), red = true, enabled = !work.busy) { rejects = true }
        }
    }
    if (rejects) RejectDialog(order.orderNumber, { rejects = false }) { rejects = false; onDone() }
}

@Composable private fun RejectDialog(number: String, onClose: () -> Unit, onDone: suspend () -> Unit) {
    val app = LocalApp.current
    var reason by remember { mutableStateOf("") }
    val (work, run) = rememberWork()
    AlertDialog(onClose, title = { Text("Reject this order?") }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Field(reason, { reason = it }, "Reason (the customer will see this)", lines = 3, prompt = "Sorry, we have run out of chicken"); Problem(work.problem) } },
        dismissButton = { TextButton(onClose) { Text("Keep the order") } },
        confirmButton = { TextButton({ if (reason.isBlank()) work.problem = "Write a reason." else run { app.api.put<ShopOrderAnswer>("vendor/orders/$number/reject", mapOf("reason" to reason.trim())); onDone() } }, enabled = !work.busy) { Text("Reject order", color = Red) } })
}

@Composable private fun CountCard(label: String, count: Int, modifier: Modifier, onClick: () -> Unit) =
    Column(modifier.press(onClick = onClick).fillMaxWidth().card().padding(vertical = 18.dp), Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Text("$count".padStart(2, '0'), Modifier.bounceOn(count), fontSize = 36.sp, lineHeight = 40.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta, color = if (count > 0) Ink else Grey)
        Small(label)
    }

@Composable private fun SalesCard(report: Report, period: String, onPeriod: (String) -> Unit) = CardColumn(space = 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Small("Total sales"); Text(Show.money("${report.totals.sales}"), fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta); Small("${report.period.previousLabel}: ${Show.money("${report.previous.sales}")}") }
        Column(horizontalAlignment = Alignment.End) { Text("${report.totals.orders}", fontWeight = FontWeight.SemiBold); Small("orders") }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) { report.periods.filter { it.value != "custom" }.forEach { ChipButton(it.label, soft = it.value != period) { onPeriod(it.value) } } }
    val line = accent
    val most = report.series.maxOfOrNull { it.sales }?.takeIf { it > 0 } ?: 1.0
    Canvas(Modifier.fillMaxWidth().height(130.dp).semantics { contentDescription = "Sales over time, at most ${Show.money("$most")}" }) {
        val points = report.series.mapIndexed { i, p -> Offset(if (report.series.size < 2) size.width / 2 else size.width * i / (report.series.size - 1), (size.height - 8) * (1 - (p.sales / most).toFloat()) + 4) }
        if (points.isEmpty()) return@Canvas
        val curve = Path().apply { moveTo(points[0].x, points[0].y); points.zipWithNext { a, b -> val m = (a.x + b.x) / 2; cubicTo(m, a.y, m, b.y, b.x, b.y) } }
        val area = Path().apply { addPath(curve); lineTo(points.last().x, size.height); lineTo(points[0].x, size.height); close() }
        drawPath(area, Brush.verticalGradient(listOf(line.copy(alpha = 0.22f), Color.Transparent)))
        drawPath(curve, line, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        points.zip(report.series).maxByOrNull { it.second.sales }?.takeIf { it.second.sales > 0 }?.let { (p, _) -> drawCircle(Color.White, 6.dp.toPx(), p); drawCircle(line, 4.dp.toPx(), p) }
    }
    val marks = report.series.let { s -> if (s.size <= 6) s else s.filterIndexed { i, _ -> i % ((s.size + 5) / 6) == 0 } }
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { marks.forEach { Text(it.shortLabel, fontSize = 10.sp, color = Grey) } }
}

@Composable fun ShopOrdersScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    var tab by rememberSaveable { mutableStateOf("pending") }
    var counts by remember { mutableStateOf(app.kept["order-counts"]?.value as OrderCounts? ?: OrderCounts()) }
    val shown = tab
    val visit = app.visit
    val pages = rememberPages("shop-orders/$tab", alwaysAsks = true) { Pages<ShopOrder>({ it.orderNumber }) { page -> app.api.get<ShopOrders>("vendor/orders", mapOf("tab" to shown, "page" to "$page")).let { counts = it.counts; app.keep("order-counts", it.counts, visit); PagedAnswer(it.data, it.meta) } } }
    LaunchedEffect(pages) { app.user?.let { app.live.listen("private-shop.${it.id}") { scope.launch { pages.refresh() } } } }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, tabBarSpace + 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenTitle("Orders") }
        item {
            Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                listOf(Triple("pending", "New", counts.pending), Triple("accepted", "Accepted", counts.accepted), Triple("ready", "Ready", counts.ready), Triple("history", "Completed", 0), Triple("cancelled", "Cancelled", 0))
                    .forEach { (value, label, count) -> ChipButton(if (count > 0) "$label ($count)" else label, soft = tab != value) { tab = value } }
            }
        }
        items(pages.items.orEmpty(), key = { it.orderNumber }) { o ->
            CardColumn(Modifier.press { go(ShopOrderRoute(o.orderNumber)) }, 6.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(o.customerName ?: o.orderNumber, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); StatusTag(o.status) }
                Small(o.itemSummary.orEmpty(), lines = 2)
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) { Money(o.totalPrice); Small("${o.deliveryType.label} · ${Show.time(o.createdAt)}") }
                if (o.isDriverLate) Fact(Icons.Default.Warning, "No driver has taken it yet", Red)
            }
        }
        if (pages.items?.isEmpty() == true) item { Empty(Icons.Outlined.TakeoutDining, "Nothing here", if (tab == "pending") "New orders show up here by themselves." else "No orders in this list.") }
        pageEnd(pages)
    }
}

@Composable fun ShopOrderScreen(number: String) {
    val app = LocalApp.current
    val go = LocalGo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded = rememberLoaded(number, name = "shop-order/$number", alwaysAsks = true) { app.api.get<ShopOrderAnswer>("vendor/orders/$number") }
    val (work, run) = rememberWork()
    var rejects by remember { mutableStateOf(false) }
    var finishes by remember { mutableStateOf<String?>(null) }
    var assigns by remember { mutableStateOf(false) }
    var receipt by remember { mutableStateOf(false) }
    LaunchedEffect(number) { app.live.listen("private-order.$number") { scope.launch { loaded.reload() } } }
    LaunchedEffect(loaded.value?.actions.isNullOrEmpty()) { while (!loaded.value?.actions.isNullOrEmpty()) { delay(if (app.config?.live == null) 15_000 else 60_000); loaded.reload() } }
    val step: (String) -> Unit = { name -> run { try { app.api.put<ShopOrderAnswer>("vendor/orders/$number/status", mapOf("step" to name)) } finally { loaded.reload() } } }
    val answer = loaded.value
    val can = { name: String -> name in answer?.actions.orEmpty() }

    Screen("Order", number, trailing = { answer?.order?.status?.let { StatusTag(it) } }, bottom = if (answer == null || answer.actions.isEmpty()) null else ({
        val order = answer.order
        Problem(work.problem)
        // The server lists the steps possible now; the app only names them.
        if (can("accept")) PrimaryButton("Accept order", icon = Icons.Default.Check, busy = work.busy) { step("accept") }
        if (can("prepare")) PrimaryButton("Start preparing", icon = Icons.Default.OutdoorGrill, busy = work.busy) { step("prepare") }
        if (can("ready")) PrimaryButton(when (order.deliveryType.value) { "delivery" -> if (order.isSelfDelivery) "Food is ready" else "Ready for the driver"; "dine_in" -> "Mark served"; else -> "Ready to collect" }, busy = work.busy) { step("ready") }
        if (can("complete")) PrimaryButton(if (order.deliveryType.value == "dine_in") "Mark completed" else "Mark collected", busy = work.busy) { finishes = "complete" }
        if (can("hand_over")) PrimaryButton("Delivered", busy = work.busy) { finishes = "hand_over" }
        if (can("set_off")) { if (order.isSelfDelivery) PrimaryButton("Out for delivery", icon = Icons.Default.DeliveryDining, busy = work.busy) { step("set_off") } else SoftButton("No driver free? Deliver it yourself", enabled = !work.busy) { step("set_off") } }
        if (can("assign")) SoftButton(if (order.driver == null) "Choose a driver" else "Change driver", icon = Icons.Outlined.DeliveryDining) { assigns = true }
        if (can("reject")) SoftButton("Reject order", red = true, enabled = !work.busy) { rejects = true }
    })) { padding ->
        Scroll(padding) {
            loaded.Show { a ->
                val o = a.order
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (o.needsDriver && o.status.value == "ready") CardColumn { Fact(Icons.Outlined.DeliveryDining, if (o.isDriverLate) "No driver has taken this job yet, and the customer is waiting." else "Waiting for a driver to take this job.", if (o.isDriverLate) Red else Grey) }
                    o.cancelReason?.let { CardColumn { Problem(it) } }
                    CardColumn(space = 14.dp) {
                        SectionTitle("Items")
                        o.items.forEach { item ->
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                DishPhoto(item.imageUrl, item.title, 54.dp)
                                Column(Modifier.weight(1f)) { Text("${item.quantity} × ${item.title}", fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold); if (item.details.isNotEmpty()) Small(item.details); item.note?.let { Fact(Icons.AutoMirrored.Outlined.Comment, it) } }
                                Money(item.totalPrice, 14)
                            }
                        }
                    }
                    CardColumn {
                        SectionTitle(o.deliveryType.label)
                        o.customerName?.let { Fact(Icons.Outlined.Person, it) }
                        o.deliveryAddress?.let { Fact(Icons.Outlined.Place, it) }
                        o.tableNumber?.let { Fact(Icons.Outlined.TableRestaurant, "Table $it") }
                        o.additionalInfo?.let { Fact(Icons.AutoMirrored.Outlined.Comment, it) }
                        Fact(Icons.Outlined.CalendarToday, Show.time(o.createdAt))
                        o.driver?.let { Fact(Icons.Outlined.DeliveryDining, "Driver: ${it.name}") }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            o.customerPhone?.let { ChipButton("Call customer", icon = Icons.Default.Phone, soft = true) { context.open("tel:$it") } }
                            o.driver?.phone?.let { ChipButton("Call driver", icon = Icons.Default.Phone, soft = true) { context.open("tel:$it") } }
                        }
                    }
                    SoftButton("Receipt", icon = Icons.Outlined.ReceiptLong) { receipt = true }
                    a.chats.forEach { c -> SoftButton("Chat with ${c.title}" + if (c.unread > 0) " (${c.unread})" else "", icon = Icons.Outlined.QuestionAnswer) { go(ChatRoute(c.id, c.title)) } }
                    CardColumn {
                        SectionTitle("Customer pays")
                        o.subtotal?.let { BillRow("Subtotal", it) }
                        o.offerDiscount?.takeUnless(Show::isZero)?.let { BillRow("Offers", it, minus = true) }
                        o.promoDiscount?.takeUnless(Show::isZero)?.let { BillRow("Promo code", it, minus = true) }
                        o.deliveryCost?.takeUnless(Show::isZero)?.let { BillRow("Delivery", it) }
                        o.incomeTax?.takeUnless(Show::isZero)?.let { BillRow("Income tax", it) }
                        o.serviceCharge?.takeUnless(Show::isZero)?.let { BillRow("Service charge", it) }
                        HorizontalDivider(); BillRow("Total", o.totalPrice, total = true)
                    }
                    a.split?.let { s -> CardColumn { SectionTitle("Your shop", note = if (s.isFinal) null else "Final once the order is completed"); BillRow("Commission${s.shop.commissionPercent?.let { " ($it%)" }.orEmpty()}", s.shop.commission, taken = true); HorizontalDivider(); BillRow("You keep", s.shop.keeps, total = true) } }
                }
            }
        }
    }
    if (rejects) RejectDialog(number, { rejects = false }) { rejects = false; loaded.reload() }
    if (receipt) ReceiptView("vendor/orders/$number/receipt", "Receipt $number", "receipt-$number") { receipt = false }
    finishes?.let { name -> AlertDialog({ finishes = null }, title = { Text("Has the customer paid ${Show.money(answer?.order?.totalPrice ?: "0")}?") }, text = { Text("This closes the order and records the cash as paid. It cannot be undone.") },
        dismissButton = { TextButton({ finishes = null }) { Text("Not yet") } }, confirmButton = { TextButton({ finishes = null; step(name) }) { Text("Yes, paid") } }) }
    if (assigns) AlertDialog({ assigns = false }, title = { Text("Choose a driver") }, confirmButton = { TextButton({ assigns = false }) { Text("Close") } }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (answer?.drivers.isNullOrEmpty()) Text("No approved drivers can take this order yet.")
            answer?.drivers?.forEach { d -> SoftButton(d.name + (if (d.isOnline) " · online" else " · offline") + if (d.hasJob) " · on a job" else "") { assigns = false; run { try { app.api.put<ShopOrderAnswer>("vendor/orders/$number/driver", mapOf("driver_id" to d.id)) } finally { loaded.reload() } } } }
        }
    })
}

@Composable fun MenuScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    var filter by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    var search by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(text) { delay(350); search = text.trim() }
    val status = filter
    val words = search
    val pages = rememberPages("menu/$filter/$search", alwaysAsks = true) { Pages<ShopProduct>({ it.id }) { page -> app.api.get("vendor/products", buildMap { put("page", "$page"); if (status.isNotEmpty()) put("status", status); if (words.isNotEmpty()) put("search", words) }) } }
    var busy by remember { mutableStateOf<Int?>(null) }
    fun show(p: ShopProduct, on: Boolean) {
        busy = p.id
        scope.launch { try { val new = app.api.put<ShopProductAnswer>("vendor/products/${p.id}/status", mapOf("is_active" to on)).product; pages.items = pages.items?.map { if (it.id == new.id) it.copy(isActive = new.isActive) else it } } catch (e: ApiException) { app.show(e) } finally { busy = null } }
    }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, tabBarSpace + 40.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item { ScreenTitle("Your menu items") }
        item { PrimaryButton("Add a dish", icon = Icons.Default.Add) { go(DishEditRoute()) }; Spacer(Modifier.height(10.dp)); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ChipButton("Offers", icon = Icons.Default.LocalOffer, soft = true) { go(OffersRoute) }; ChipButton("Sizes and extras", icon = Icons.Default.Tune, soft = true) { go(ExtrasRoute) } } }
        item { Field(text, { text = it }, "Search", Icons.Default.Search, prompt = "Search your dishes") }
        item { PillPicker(listOf("" to "All", "active" to "On menu", "hidden" to "Hidden", "archived" to "Archived"), filter) { filter = it } }
        items(pages.items.orEmpty(), key = { it.id }) { p ->
            Row(Modifier.press(label = "Change ${p.title}") { go(DishEditRoute(p.id)) }.fillMaxWidth().card().padding(12.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                DishPhoto(p.imageUrl, p.title, 60.dp, Modifier.alpha(if (p.isActive) 1f else 0.5f))
                Column(Modifier.weight(1f)) { Text(p.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); Small(listOfNotNull(p.category?.name, "${p.preparationTimeMins} min").joinToString(" · "), lines = 1); Row(verticalAlignment = Alignment.CenterVertically) { if (p.sizesCount > 0) Small("From "); Money(p.basePrice, 14) } }
                if (!p.isArchived) Toggle(p.isActive, { show(p, it) }, Modifier.semantics { contentDescription = "${p.title} on the menu" }, enabled = busy != p.id)
            }
        }
        if (pages.items?.isEmpty() == true) item { Empty(Icons.Default.SearchOff, "No dishes here", "Try another word or list.") }
        pageEnd(pages)
    }
}

@Composable fun ShopReviewsScreen() {
    val app = LocalApp.current
    var show by rememberSaveable { mutableStateOf("all") }
    var rating by remember { mutableStateOf(app.kept["shop-rating"]?.value as RatingSummary?) }
    var answers by remember { mutableStateOf<ShopReview?>(null) }
    val which = show
    val pages = rememberPages("shop-reviews/$show", alwaysAsks = true) { Pages<ShopReview>({ it.id }) { page -> app.api.get<ShopReviews>("vendor/reviews", mapOf("show" to which, "page" to "$page")).let { rating = it.rating; PagedAnswer(it.data, it.meta) } } }
    Screen("Reviews", rating?.let { "${it.average ?: "–"} stars from ${it.count} reviews" }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item { PillPicker(listOf("all" to "All", "unanswered" to "Not answered", "low" to "Low"), show) { show = it } }
            items(pages.items.orEmpty(), key = { it.id }) { r -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { ReviewCard(Review(r.id, r.customerName ?: "Customer", r.rating, r.comment, r.reply, r.createdAt)); ChipButton(if (r.reply == null) "Reply" else "Change reply", soft = true) { answers = r } } }
            if (pages.items?.isEmpty() == true) item { Empty(Icons.Default.StarBorder, "No reviews here", "What customers say about your food shows up here.") }
            pageEnd(pages)
        }
    }
    answers?.let { r ->
        var reply by remember { mutableStateOf(r.reply.orEmpty()) }
        val (work, run) = rememberWork()
        AlertDialog({ answers = null }, title = { Text("Your reply") }, text = { Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Small("To ${r.customerName ?: "the customer"}"); Field(reply, { reply = it }, "Everyone can read it", lines = 4, prompt = "Thank you for your order"); Problem(work.problem) } },
            dismissButton = { TextButton({ answers = null }) { Text("Close") } },
            confirmButton = { TextButton({ run { val new = app.api.put<ShopReviewAnswer>("vendor/reviews/${r.id}/reply", mapOf("reply" to reply.trim())).review; pages.items = pages.items?.map { if (it.id == new.id) new else it }; answers = null } }, enabled = reply.isNotBlank() && !work.busy) { Text("Send") } })
    }
}
