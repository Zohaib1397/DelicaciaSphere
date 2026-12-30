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

@Composable fun BucketScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val scope = rememberCoroutineScope()
    var busy by remember { mutableStateOf<Int?>(null) }
    var places by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { app.refreshBucket() }
    fun change(line: BucketLine, quantity: Int) {
        busy = line.id
        scope.launch { app.changeBucket { if (quantity < 1) it.delete<BucketAnswer>("bucket/items/${line.id}") else it.put<BucketAnswer>("bucket/items/${line.id}", mapOf("quantity" to quantity)) }; busy = null }
    }

    TabScreen {
        ScreenTitle("Your bucket")
        val bucket = app.bucket
        if (bucket == null) { Skeleton(); return@TabScreen }
        if (bucket.lines.isEmpty()) {
            Image(painterResource(R.drawable.scene_delivery), null, Modifier.align(Alignment.CenterHorizontally).width(300.dp))
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) { Text("Your bucket is empty", fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Text("Add a dish and it will wait for you here.", color = Grey, fontSize = 14.sp) }
            PrimaryButton("Find something tasty") { go(HomeRoute) }
            SoftButton("My orders", icon = Icons.AutoMirrored.Outlined.Assignment) { go(OrdersRoute) }
            return@TabScreen
        }
        if (bucket.orderTypes.size > 1) PillPicker(bucket.orderTypes.map { it to Show.deliveryType(it) }, bucket.deliveryType) { type -> scope.launch { app.changeBucket { it.put<BucketAnswer>("bucket/delivery-type", mapOf("delivery_type" to type)) } } }
        if (bucket.deliveryType == "delivery") DeliverTo { places = true }
        Column(Modifier.fillMaxWidth().card()) {
            bucket.shop?.let { shop ->
                Row(Modifier.fillMaxWidth().clickable { go(ShopRoute(shop.slug)) }.padding(14.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                    Icon(Icons.Default.Storefront, null, tint = accent); Text(shop.name, Modifier.weight(1f), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold)
                    Text("Add more", color = accent, fontSize = 13.sp, fontWeight = FontWeight.Medium); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, Modifier.size(18.dp), accent)
                }
            }
            bucket.lines.forEach { line ->
                HorizontalDivider(Modifier.padding(horizontal = 14.dp))
                Row(Modifier.padding(14.dp), Arrangement.spacedBy(14.dp)) {
                    if (line.kind == "drink") DrinkPicture(line.title, null, line.imageUrl, Modifier.size(68.dp).background(TileColor, CircleShape).padding(6.dp)) else DishPhoto(line.imageUrl, line.title, 68.dp)
                    Column(Modifier.weight(1f), Arrangement.spacedBy(3.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { Text(line.title, Modifier.weight(1f), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold); Money(line.total) }
                        if (line.details.isNotEmpty()) Small(line.details)
                        line.note?.let { Fact(Icons.AutoMirrored.Outlined.Comment, it) }
                        Problem(line.problem)
                        Row(Modifier.padding(top = 5.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                            Stepper(line.quantity, busy == line.id) { change(line, it) }
                            line.offer?.percent?.let { Tag(Show.percent(it), Red) }
                            Spacer(Modifier.weight(1f))
                            IconButton({ change(line, 0) }, Modifier.size(40.dp), enabled = busy != line.id, colors = IconButtonDefaults.iconButtonColors(Red.copy(alpha = 0.08f), Red)) { Icon(Icons.Outlined.Delete, "Remove ${line.title}", Modifier.size(20.dp)) }
                        }
                    }
                }
            }
        }
        Promo(bucket.promo)
        CardColumn {
        SectionTitle("Bill details")
        BillRow("Subtotal", bucket.subtotal)
        if (!Show.isZero(bucket.offerDiscount)) BillRow("Offers", bucket.offerDiscount, minus = true)
        if (!Show.isZero(bucket.discount)) BillRow("Promo code", bucket.discount, minus = true)
        if (bucket.deliveryType == "delivery") {
            if (bucket.isFreeDelivery) Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text("Delivery", fontSize = 14.sp, color = Grey); Text("Free", color = Green, fontSize = 14.sp, fontWeight = FontWeight.SemiBold) }
            else BillRow(if (bucket.isDeliveryEstimate) "Delivery (estimate)" else "Delivery", bucket.deliveryCost)
        }
        if (!Show.isZero(bucket.incomeTax)) BillRow("Income tax", bucket.incomeTax)
        if (!Show.isZero(bucket.serviceCharge)) BillRow("Service charge", bucket.serviceCharge)
        HorizontalDivider()
        BillRow("Total", bucket.total, total = true)
        }
        bucket.problems.forEach { Small(it, color = Orange) }
        PrimaryButton("Proceed to payment", icon = Icons.Outlined.CreditCard, enabled = bucket.canCheckout) { go(CheckoutRoute) }
    }
    if (places) PlacePicker { places = false }
}

@Composable fun DeliverTo(onClick: () -> Unit) {
    val place = LocalApp.current.place
    Row(Modifier.press(onClick = onClick).fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
        IconCircle(Icons.Default.Place)
        Column(Modifier.weight(1f)) {
            Small(place?.let { "Deliver to ${it.label}" } ?: "Deliver to")
            Text(place?.let { listOf(it.house, it.details).filter(String::isNotBlank).joinToString(", ") } ?: "Choose where to deliver", fontSize = 14.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Grey)
    }
}

@Composable private fun Promo(promo: Bucket.Promo?) {
    val app = LocalApp.current
    var code by remember { mutableStateOf("") }
    val (work, run) = rememberWork()
    if (promo != null) Row(Modifier.fillMaxWidth().card().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Default.Verified, null, tint = Green); Text(" ${promo.code}", fontWeight = FontWeight.SemiBold, color = Green)
        Small("  ${promo.problem.orEmpty()}", Modifier.weight(1f), Red)
        ChipButton("Remove", soft = true, enabled = !work.busy) { run { app.changeBucket { it.delete<BucketAnswer>("bucket/promo") } } }
    } else Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().card(RoundedCornerShape(14.dp)).padding(start = 14.dp, end = 8.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(Icons.Outlined.LocalOffer, null, Modifier.size(20.dp), Grey)
            TextField(code, { code = it }, Modifier.weight(1f), placeholder = { Text("Promo code", color = Grey) }, singleLine = true,
                colors = TextFieldDefaults.colors(focusedContainerColor = Color.White, unfocusedContainerColor = Color.White, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent))
            ChipButton("Apply", soft = code.isBlank(), enabled = code.isNotBlank() && !work.busy) { run { app.bucket = app.api.put<BucketAnswer>("bucket/promo", mapOf("code" to code.trim())).bucket; code = "" } }
        }
        Problem(work.problem)
    }
}

@Composable fun CheckoutScreen(onPlaced: (String) -> Unit, onHome: () -> Unit) {
    val app = LocalApp.current
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var table by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var saves by rememberSaveable { mutableStateOf(true) }
    var places by remember { mutableStateOf(false) }
    var placed by remember { mutableStateOf<Order?>(null) }
    val (work, run) = rememberWork()
    // Asked once there is an order to hear about, not when the app first opens.
    val alerts = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(placed) { if (placed != null && app.isSignedIn && android.os.Build.VERSION.SDK_INT >= 33) alerts.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
    val loaded = rememberLoaded(app.reloadKey) {
        app.api.get<CheckoutInfo>("checkout").also {
            app.bucket = it.bucket
            if (name.isEmpty()) name = it.customer?.name.orEmpty()
            if (phone.isEmpty()) phone = Show.localPhone(it.customer?.phone.orEmpty()).drop(1)
        }
    }
    placed?.let { order ->
        androidx.activity.compose.BackHandler { onHome() }
        Column(Modifier.fillMaxSize().background(Canvas).safeDrawingPadding().padding(16.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            Spacer(Modifier.weight(1f))
            Icon(Icons.Default.Verified, null, Modifier.size(150.dp), Green)
            Text("Order placed", fontSize = 26.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta)
            Text(if (order.isDelivery) "Your order will be delivered soon. Inshallah" else "The shop has your order. Inshallah it will be ready soon.", color = Grey, textAlign = TextAlign.Center)
            Small("Order ${order.orderNumber}")
            Spacer(Modifier.weight(1f))
            PrimaryButton("See your order") { onPlaced(order.orderNumber) }
            SoftButton("Back to home", onClick = onHome)
        }
        return
    }

    fun confirm(info: CheckoutInfo) {
        val body = mutableMapOf<String, Any?>("delivery_type" to info.bucket.deliveryType, "customer_name" to name.trim(), "customer_phone" to Show.localPhone(phone))
        if (name.isBlank() || phone.isBlank()) { work.problem = "Enter your name and phone number."; return }
        when (info.bucket.deliveryType) {
            "delivery" -> {
                val place = app.place
                if (place == null) { work.problem = "Choose where to deliver."; return }
                if (place.addressId != null) {
                    body["address_id"] = place.addressId
                    if (info.addresses.find { it.id == place.addressId }?.latitude == null) {
                        if (place.latitude != null) body["pin"] = mapOf("latitude" to place.latitude, "longitude" to place.longitude)
                        else if (info.needsPin) { work.problem = "This address has no place on the map. Edit it and set the pin."; return }
                    }
                } else { body["address"] = place.body(); if (app.isSignedIn) body["save_address"] = saves }
            }
            "dine_in" -> { if (table.isBlank()) { work.problem = "Enter your table number."; return }; body["table_number"] = table.trim() }
        }
        if (note.isNotBlank()) body["additional_info"] = note.trim().take(500)
        run { try { placed = app.api.post<OrderOnly>("checkout", body).order } finally { withContext(NonCancellable) { app.refreshBucket() } } }
    }

    val info = loaded.value
    val bar: (@Composable ColumnScope.() -> Unit)? = if (info == null) null else ({
        Problem(work.problem)
        BillRow(if (info.bucket.isDeliveryEstimate && info.bucket.deliveryType == "delivery") "Total, delivery estimated" else "Total", info.bucket.total, total = true)
        PrimaryButton("Confirm order", busy = work.busy, enabled = info.bucket.canCheckout) { confirm(info) }
    })
    Screen("Complete payment", info?.bucket?.shop?.let { "Your order from ${it.name}" }, bottom = bar) { padding ->
        Scroll(padding) {
            loaded.Show { answer ->
                val bucket = answer.bucket
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionTitle("Payment")
                    Row(Modifier.fillMaxWidth().card().border(1.5.dp, accent, cardShape).padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                        Image(painterResource(R.drawable.cod), null, Modifier.size(66.dp, 54.dp).background(Canvas, RoundedCornerShape(12.dp)).padding(6.dp))
                        Column(Modifier.weight(1f)) { Text("Cash on delivery", fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold); Small("Pay in cash when you get your order.") }
                        Icon(Icons.Default.CheckCircle, null, tint = accent)
                    }
                    SectionTitle(Show.deliveryType(bucket.deliveryType))
                    when (bucket.deliveryType) {
                        "delivery" -> {
                            DeliverTo { places = true }
                            if (app.isSignedIn && app.place != null && app.place?.addressId == null) Row(verticalAlignment = Alignment.CenterVertically) { Text("Save this address for next time", Modifier.weight(1f)); Switch(saves, { saves = it }) }
                        }
                        "dine_in" -> Field(table, { table = it }, "Table number", Icons.Outlined.TableRestaurant, prompt = "As written on your table")
                        else -> Text("Pick it up from ${bucket.shop?.name ?: "the shop"} when it is ready.", color = Grey)
                    }
                    SectionTitle("Your details")
                    Field(name, { name = it }, "Full name", Icons.Outlined.Person, prompt = "Ayesha Khan")
                    Field(phone, { phone = it }, "Phone number", type = KeyboardType.Phone, prefix = "+92", prompt = "3XX XXXXXXX")
                    Field(note, { note = it }, "Anything else?", lines = 4, prompt = "Ring the bell, leave it at the gate…")
                    bucket.problems.forEach { Problem(it) }
                }
            }
        }
    }
    if (places) PlacePicker(loaded.value?.shopArea) { places = false }
}
