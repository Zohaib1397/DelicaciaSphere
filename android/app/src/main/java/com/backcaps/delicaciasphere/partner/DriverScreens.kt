package com.backcaps.delicaciasphere.partner

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable fun DriverHomeScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    val home = rememberLoaded(app.reloadKey, name = "driver", alwaysAsks = true) { app.api.get<DriverHome>("driver") }
    var hidden by remember { mutableStateOf(emptySet<Int>()) }
    val (work, run) = rememberWork()
    LaunchedEffect(app.user?.id) { app.user?.let { app.live.listen("private-user.${it.id}") { scope.launch { home.reload() } } } }
    val isOnline = home.value?.isOnline == true
    LaunchedEffect(isOnline) { while (isOnline) { delay(if (app.config?.live == null) 10_000 else 30_000); home.reload() } }
    val offers = home.value?.takeIf { it.isOnline && it.currentJob == null }?.offers.orEmpty().filter { it.id !in hidden }
    RingFor(offers.filter { it.missingBalance == null }.map { it.id })

    TabScreen {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Small("Hello there!"); Text(app.user?.fullName.orEmpty(), fontSize = 20.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta, maxLines = 1) }
            Box { RoundIcon(Icons.Outlined.Notifications, "Notifications", Modifier.ringOn(app.unread.notifications)) { go(NotificationsRoute) }; CountBadge(app.unread.notifications, Modifier.align(Alignment.TopEnd)) }
        }
        home.Show { h ->
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(Modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
                    IconCircle(Icons.Default.PowerSettingsNew, if (h.isOnline) Green else Grey)
                    Column(Modifier.weight(1f)) {
                        Text(if (h.isOnline) "You are online" else "You are offline", fontWeight = FontWeight.SemiBold)
                        Small(if (h.isOnline) "New jobs show up here by themselves." else if (h.isSystemDriver) "Go online to get jobs from shops near you." else "Go online to get jobs from your shop.")
                    }
                    Toggle(h.isOnline, { on -> run { app.api.put<OnlineAnswer>("driver/online", mapOf("is_online" to on)); home.reload() } }, enabled = !work.busy)
                }
                Problem(work.problem)
                val job = h.currentJob
                if (job != null) {
                    SectionTitle("Your current job")
                    JobCard(job) { PrimaryButton("Open job", icon = Icons.Default.NearMe) { go(JobRoute(job.orderNumber)) } }
                } else if (!h.isOnline) Empty(Icons.Outlined.TakeoutDining, "You are offline", "Go online to see delivery jobs.")
                else if (offers.isEmpty()) Empty(Icons.Outlined.Storefront, "Waiting for jobs", "New jobs show up here when a shop has an order ready.")
                else {
                    SectionTitle("New jobs")
                    offers.forEach { offer ->
                        JobCard(offer) {
                            offer.missingBalance?.let { Problem("You need ${Show.money("$it")} more in your wallet to take this job.") }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                PrimaryButton("Accept", Modifier.weight(1f), busy = work.busy, enabled = offer.missingBalance == null) { run { try { app.api.post<JobAnswer>("driver/jobs/${offer.orderNumber}/accept"); go(JobRoute(offer.orderNumber)) } finally { home.reload() } } }
                                SoftButton("Not now", Modifier.weight(1f), red = true) { hidden = hidden + offer.id }
                            }
                        }
                    }
                }
            }
        }
    }
}

/** Collect from the shop, bring to the customer, take the cash. */
@Composable private fun JobCard(job: Job, onOpen: (() -> Unit)? = null, actions: @Composable ColumnScope.() -> Unit = {}) = CardColumn(if (onOpen != null) Modifier.press(onClick = onOpen) else Modifier, 12.dp) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) { Text(job.orderNumber, fontWeight = FontWeight.SemiBold); Small("${job.itemCount} ${if (job.itemCount == 1) "item" else "items"}") }
        StatusTag(job.status)
    }
    StopRow(Icons.Default.Storefront, "Collect from", job.shop)
    StopRow(Icons.Default.Place, "Bring to", job.customer)
    job.note?.let { Fact(Icons.Outlined.Info, it) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.08f)).padding(12.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) { Small("Collect in cash"); Money(job.totalPrice, 16) }
    actions()
}

@Composable private fun StopRow(icon: ImageVector, label: String, stop: Job.Stop, buttons: Boolean = false) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        IconCircle(icon)
        Column(Modifier.weight(1f)) { Small(label); Text(stop.name.orEmpty(), fontWeight = FontWeight.SemiBold); stop.address?.let { Small(it) } }
        if (buttons) {
            stop.call?.let { RoundIcon(Icons.Outlined.Phone, "Call ${stop.name}") { context.open("tel:$it") } }
            stop.directionsUrl?.let { RoundIcon(Icons.Default.NearMe, "Directions to ${stop.name}", solid = true) { context.open(it) } }
        }
    }
}

@Composable fun JobScreen(number: String) {
    val app = LocalApp.current
    val go = LocalGo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val loaded = rememberLoaded(number, name = "job/$number", alwaysAsks = true) { app.api.get<JobAnswer>("driver/jobs/$number") }
    val (work, run) = rememberWork()
    var asks by remember { mutableStateOf(false) }
    val job = loaded.value?.job
    val isRunning = job?.isRunning ?: true
    LaunchedEffect(number) { app.live.listen("private-order.$number") { scope.launch { loaded.reload() } } }
    LaunchedEffect(isRunning) { while (isRunning) { delay(if (app.config?.live == null) 10_000 else 45_000); loaded.reload() } }

    // The customer sees the driver on the map only while the order is on its way.
    val shares = loaded.value?.sharesLocation == true
    var mayLocate by remember { mutableStateOf(app.api.demo != null || LocationService.isAllowed(context)) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted -> mayLocate = granted.values.any { it } }
    LaunchedEffect(shares) { if (shares && app.api.demo == null) ask.launch(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)) }
    // It goes on while the driver uses another app, such as the map, and stops once the order is delivered.
    LaunchedEffect(loaded.value?.sharesLocation, mayLocate) { if (app.api.demo == null && loaded.value != null) if (shares && mayLocate) LocationService.start(context, number) else LocationService.stop(context, number) }

    val step: (String) -> Unit = { path -> run { try { app.api.put<JobAnswer>("driver/jobs/$number/$path") } finally { loaded.reload() } } }
    Screen("Your job", "Order $number", trailing = { job?.let { StatusTag(it.status) } }, bottom = if (job?.isRunning != true) null else ({
        Problem(work.problem)
        if (job.status.value == "ready") PrimaryButton("I have picked it up", icon = Icons.Default.TakeoutDining, busy = work.busy) { step("picked-up") }
        else PrimaryButton("Confirm order delivered", icon = Icons.Default.Check, busy = work.busy) { asks = true }
    })) { padding ->
        Scroll(padding) {
            loaded.Show { answer ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    val j = answer.job
                    val places = listOfNotNull(j.shop.point?.let { (j.shop.name ?: "Shop") to it }, j.customer.point?.let { (j.customer.name ?: "Customer") to it })
                    if (places.isNotEmpty() && j.isRunning) PlacesMap(places, Modifier.fillMaxWidth().height(230.dp).clip(cardShape))
                    if (j.isRunning) CardColumn(space = 4.dp) {
                        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Motion(if (j.status.value == "picked_up") R.raw.anim_riding else R.raw.anim_orders, Modifier.size(100.dp))
                            Text(if (j.status.value == "picked_up") "Bring it to ${j.customer.name}" else "Collect it from ${j.shop.name}", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            if (answer.sharesLocation) Small(if (mayLocate) "The customer can see where you are." else "Allow your location, so the customer can follow you.")
                        }
                    }
                    CardColumn(space = 14.dp) { StopRow(Icons.Default.Storefront, "Collect from", j.shop, true); HorizontalDivider(); StopRow(Icons.Default.Place, "Bring to", j.customer, true) }
                    j.note?.let { CardColumn { Fact(Icons.Outlined.Info, it) } }
                    CardColumn { BillRow(if (j.status.value == "delivered") "Collected in cash" else "Collect in cash", j.totalPrice, total = true) }
                    answer.chats.forEach { c -> SoftButton("Chat with ${c.title}" + if (c.unread > 0) " (${c.unread})" else "", icon = Icons.AutoMirrored.Outlined.Message) { go(ChatRoute(c.id, c.title)) } }
                    if (j.isRunning) Small("Once you take a job you cannot drop it. If something goes wrong, call the shop or our support team.")
                }
            }
        }
    }
    if (asks && job != null) AlertDialog({ asks = false }, title = { Text("Did you collect ${Show.money(job.totalPrice)}?") }, text = { Text("Confirm only after you hand over the order and have the cash. This cannot be undone.") },
        dismissButton = { TextButton({ asks = false }) { Text("Not yet") } }, confirmButton = { TextButton({ asks = false; step("delivered") }) { Text("Yes, delivered") } })
}

@Composable fun JobsScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val pages = rememberPages("jobs", alwaysAsks = true) { Pages<Job>({ it.id }) { app.api.get("driver/jobs", mapOf("page" to "$it")) } }
    LazyColumn(Modifier.fillMaxSize().statusBarsPadding(), contentPadding = PaddingValues(16.dp, 16.dp, 16.dp, tabBarSpace + 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { ScreenTitle("My jobs") }
        items(pages.items.orEmpty(), key = { it.id }) { job -> JobCard(job, { go(JobRoute(job.orderNumber)) }) { Small(Show.time(job.deliveredAt ?: job.createdAt)) } }
        if (pages.items?.isEmpty() == true) item { Empty(Icons.Outlined.TakeoutDining, "No jobs yet", "The orders you deliver show up here.") }
        pageEnd(pages)
    }
}

@Composable fun WalletScreen() {
    val app = LocalApp.current
    var wallet by remember { mutableStateOf(app.kept["driver-wallet"]?.value as DriverWallet?) }
    val visit = app.visit
    val pages = rememberPages("wallet", alwaysAsks = true) { Pages<WalletEntry>({ it.id }) { page -> app.api.get<DriverWallet>("driver/wallet", mapOf("page" to "$page")).let { wallet = it; app.keep("driver-wallet", it, visit); PagedAnswer(it.data, it.meta) } } }
    Screen("Wallet") { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            wallet?.let { w ->
                item {
                    CardColumn {
                        Small("Balance"); Text(Show.money(w.standing.balance), fontSize = 30.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta)
                        BillRow("Held for your job", w.standing.held); BillRow("Free to use", w.standing.available)
                        if (w.needsBalance) Small("Your wallet must cover the cash you collect. Our team can add money to it.")
                    }
                }
            }
            items(pages.items.orEmpty(), key = { it.id }) { WalletRow(it) }
            if (pages.items?.isEmpty() == true) item { Empty(Icons.Outlined.Info, "Nothing here yet", "What you earn and pay shows up here.") }
            pageEnd(pages)
        }
    }
}

@Composable fun WalletRow(entry: WalletEntry) = Row(Modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    val isOut = entry.amount.startsWith("-")
    Column(Modifier.weight(1f)) { Text(entry.label, fontWeight = FontWeight.Medium); Small(listOfNotNull(entry.orderNumber, entry.note, Show.time(entry.createdAt)).joinToString(" · ")) }
    Column(horizontalAlignment = Alignment.End) { Text((if (isOut) "" else "+ ") + Show.money(entry.amount), color = if (isOut) Red else Green, fontWeight = FontWeight.SemiBold); Small(Show.money(entry.balanceAfter)) }
}
