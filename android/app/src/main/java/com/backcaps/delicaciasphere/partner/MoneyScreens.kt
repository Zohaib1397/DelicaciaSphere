package com.backcaps.delicaciasphere.partner

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.pdf.PdfRenderer
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Said after a lost connection, when the server may have counted it already. The lists are loaded again first. */
const val CHECK_FIRST = "The connection was lost, so this may have been saved already. Look at the list below before you send it again."

private fun plain(money: String) = money.removePrefix("-")

// Own drivers

@Composable fun OwnDriversScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val context = LocalContext.current
    val loaded = rememberLoaded(name = "own-drivers", alwaysAsks = true) { app.api.get<OwnDrivers>("vendor/drivers") }
    var adds by remember { mutableStateOf(false) }
    var turnsOff by remember { mutableStateOf<OwnDriver?>(null) }
    var collects by remember { mutableStateOf<OwnDriver?>(null) }
    val (work, run) = rememberWork()
    fun turn(d: OwnDriver, on: Boolean) = run { loaded.set(app.api.put("vendor/drivers/${d.id}/status", mapOf("is_active" to on))) }
    Screen("My drivers", "They deliver only your shop's orders", bottom = if (loaded.value?.isAllowed == true) ({ PrimaryButton("Add a driver", icon = Icons.Default.Add) { adds = true } }) else null) { padding ->
        Scroll(padding) {
            loaded.Show { answer ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    if (!answer.isAllowed) Notice("Shops' own drivers are turned off by the admin, so these drivers cannot take jobs right now.")
                    else if (!answer.isUsingOwnDrivers) Notice("Your shop does not use its own drivers yet, so they get no jobs. Turn them on in Orders and delivery.") { go(ShopDeliveryRoute) }
                    Problem(work.problem)
                    if (answer.drivers.isEmpty()) Empty(Icons.Outlined.Groups, "No drivers yet", "Drivers you add show up here.")
                    answer.drivers.forEach { d ->
                        CardColumn(space = 12.dp) {
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                                InitialAvatar(d.name)
                                Column(Modifier.weight(1f)) { Text(d.name, fontWeight = FontWeight.SemiBold); Small(listOfNotNull(d.phoneNumber, d.vehicle).joinToString(" · ")) }
                                Toggle(d.isActive, { on -> if (on) turn(d, true) else turnsOff = d }, Modifier.semantics { contentDescription = "${d.name} is turned on" }, enabled = !work.busy)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                when (d.status) { "approved" -> Tag("Approved", Green); "rejected" -> Tag("Not approved", Red); else -> Tag("Waiting for approval", Orange) }
                                if (!d.isActive) Tag("Turned off", Red) else if (d.status == "approved") Tag(if (d.isOnline) "Online" else "Offline", if (d.isOnline) Teal else Grey)
                                Spacer(Modifier.weight(1f))
                                d.phoneNumber?.let { ChipButton("Call", icon = Icons.Default.Phone, soft = true) { context.open("tel:$it") } }
                            }
                            d.rejectionReason?.let { Problem(it) }
                            if (!Show.isZero(d.cash)) Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(accent.copy(alpha = 0.08f)).padding(12.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) { Small("Has your cash"); Money(d.cash, 16) }
                                ChipButton("Collect cash", enabled = !work.busy) { collects = d }
                            }
                        }
                    }
                }
            }
        }
    }
    if (adds) AddDriver({ adds = false }) { loaded.set(it); adds = false; app.notice = "We emailed them a link to set their password. An admin approves them first." }
    turnsOff?.let { d -> AlertDialog({ turnsOff = null }, title = { Text("Turn off ${d.name}?") }, text = { Text("They are logged out and get no new jobs. You can turn them on again later.") }, dismissButton = { TextButton({ turnsOff = null }) { Text("Keep them on") } }, confirmButton = { TextButton({ turnsOff = null; turn(d, false) }) { Text("Turn off", color = Red) } }) }
    collects?.let { d -> CollectCash(d, { collects = null }) { amount ->
        try { loaded.set(app.api.post("vendor/drivers/${d.id}/cash", mapOf("amount" to amount))); collects = null; app.notice = "${Show.money(amount)} from ${d.name} is recorded." }
        catch (e: ApiException) { if (e.status != 0) throw e; collects = null; loaded.reload(); work.problem = CHECK_FIRST }
    } }
}

@Composable private fun Notice(text: String, onClick: (() -> Unit)? = null) = Row(Modifier.press(onClick != null) { onClick?.invoke() }.fillMaxWidth().background(Orange.copy(alpha = 0.10f), cardShape).padding(14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
    Icon(Icons.Default.Info, null, Modifier.size(20.dp), Orange); Text(text, Modifier.weight(1f), fontSize = 14.sp); if (onClick != null) Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Grey)
}

@Composable private fun CollectCash(d: OwnDriver, onClose: () -> Unit, onSave: suspend (String) -> Unit) {
    var amount by remember { mutableStateOf(d.cash) }
    val (work, run) = rememberWork()
    AlertDialog(onClose, title = { Text("Collect cash") }, text = {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { Text("${d.name} has ${Show.money(d.cash)} of your cash. What you got is taken off it."); Field(amount, { amount = it.amount() }, "Amount you got", type = KeyboardType.Decimal, prefix = "Rs."); Problem(work.problem) }
    }, dismissButton = { TextButton(onClose) { Text("Not yet") } }, confirmButton = { TextButton({ run { onSave(amount) } }, enabled = !work.busy && (amount.toDoubleOrNull() ?: 0.0) > 0) { Text("Yes, I have ${Show.money(amount.ifEmpty { "0" })}") } })
}

@Composable private fun AddDriver(onClose: () -> Unit, onAdded: (OwnDrivers) -> Unit) {
    val app = LocalApp.current
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var vehicle by remember { mutableStateOf("bike") }
    var plate by remember { mutableStateOf("") }
    var licence by remember { mutableStateOf("") }
    val (work, run) = rememberWork()
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.sheet()) {
            PageHeader("Add a driver", "We email them a link to set their password", onClose, close = true)
            Column(Modifier.weight(1f).scrollable().padding(16.dp), Arrangement.spacedBy(12.dp)) {
                Field(name, { name = it }, "Full name", Icons.Outlined.Person, prompt = "Hassaan Awan")
                Field(email, { email = it }, "Email address", Icons.Outlined.Email, type = KeyboardType.Email, prompt = "driver@example.com")
                Field(phone, { phone = it }, "Phone number", type = KeyboardType.Phone, prefix = "+92", prompt = "3XX XXXXXXX")
                PillPicker(listOf("bike" to "Bike", "car" to "Car", "van" to "Van"), vehicle) { vehicle = it }
                Field(plate, { plate = it }, "Number plate", Icons.Outlined.Pin, prompt = "ABC-123")
                Field(licence, { licence = it }, "Driving licence number", Icons.Outlined.Badge)
                Small("An admin approves them before they can take jobs.")
                Problem(work.problem)
                PrimaryButton("Add driver", busy = work.busy) { run { onAdded(app.api.post("vendor/drivers", mapOf("full_name" to name.trim(), "email" to email.trim(), "phone_number" to Show.localPhone(phone), "vehicle_type" to vehicle, "vehicle_number" to plate.trim(), "licence_number" to licence.trim()))) } }
            }
        }
    }
}

// Payments to the platform

@Composable fun PaymentsScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    val zone = app.config?.timezone
    var answer by remember { mutableStateOf(app.kept["payments-top"]?.value as ShopPayments?) }
    var problem by remember { mutableStateOf<String?>(null) }
    var receipt by remember { mutableStateOf<ShopPayment?>(null) }
    val visit = app.visit
    fun take(new: ShopPayments) { answer = new; app.keep("payments-top", new, visit) }
    val pages = rememberPages("payments", alwaysAsks = true) { Pages<ShopPayment>({ it.id }) { page -> app.api.get<ShopPayments>("vendor/payments", mapOf("page" to "$page")).let { if (page == 1) take(it); PagedAnswer(it.data, it.meta) } } }
    Screen("Payments", "What you pay the platform") { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            answer?.let { a ->
                val dues = a.dues
                if (a.unfinishedOrders.isNotEmpty()) item {
                    CardColumn {
                        SectionTitle("Orders to finish", note = "You can still finish these while your shop is locked.")
                        a.unfinishedOrders.forEach { o -> Row(Modifier.press { go(ShopOrderRoute(o.orderNumber)) }.fillMaxWidth().padding(vertical = 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Text(o.orderNumber, fontWeight = FontWeight.Medium); Small(listOfNotNull(o.customerName, o.status).joinToString(" · ")) }; Money(o.totalPrice, 14); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Grey) } }
                    }
                }
                item { DuesCard(a, zone) { go(StatementRoute(it)) } }
                problem?.let { item { Problem(it) } }
                if (a.mayPay) item(key = "pay-${dues?.amount}") { PayCard(a) { body, file ->
                    problem = null
                    try { take(app.api.save("vendor/payments", body, mapOf("receipt" to file))); pages.refresh(); app.notice = "Your receipt is sent. An admin checks it, and we tell you." }
                    catch (e: ApiException) { if (e.status != 0) throw e; pages.refresh(); problem = CHECK_FIRST }
                } }
            }
            if (pages.items?.isNotEmpty() == true) item { SectionTitle("Your payments") }
            items(pages.items.orEmpty(), key = { it.id }) { p ->
                CardColumn(space = 6.dp) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Column(Modifier.weight(1f)) { Money(p.amount, 16); Small(listOfNotNull(p.paidTo, Show.time(p.createdAt)).joinToString(" · ")) }; Tag(p.statusLabel, when (p.status) { "approved" -> Green; "rejected" -> Red; else -> Orange }) }
                    p.note?.let { if (p.status == "rejected") Problem(it) else Small(it) }
                    if (p.hasReceipt) ChipButton("See receipt", icon = Icons.Outlined.ReceiptLong, soft = true) { receipt = p }
                }
            }
            pageEnd(pages)
        }
    }
    receipt?.let { ReceiptView("vendor/payments/${it.id}/receipt", "Your receipt") { receipt = null } }
}

@Composable private fun DuesCard(a: ShopPayments, zone: String?, onStatement: (Int) -> Unit) = CardColumn {
    val d = a.dues
    @Composable fun big(label: String, amount: String, note: String?) { Small(label); Text(Show.money(amount), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta); note?.let { Small(it) } }
    val waiting = "Your receipt is waiting for approval."
    val plan = a.plan
    when {
        d == null -> { Text("Nothing to pay", fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Small("The platform is free for shops right now.") }
        plan != null -> {
            big("To pay now", if (plan.isEarly) "0" else d.amount, if (d.hasWaiting) waiting else if (plan.isEarly && d.payBy != null) "Next payment: ${Show.money(d.amount)} by ${Show.lastDay(d.payBy, zone)}." else null)
            HorizontalDivider()
            Row { Text("Your plan", Modifier.weight(1f), color = Grey); Text(if (d.state == "free") "Free" else "${Show.money(plan.price)} / ${plan.unit}", fontWeight = FontWeight.Medium) }
            if (plan.endsAt != null) Small("This ${plan.unit} runs until ${Show.lastDay(plan.endsAt, zone)}.") else if (d.isLocked) Small("A new ${plan.unit} starts when your payment is approved.")
        }
        a.statement != null -> {
            big("To pay now", d.amount, if (d.hasWaiting) waiting else "For ${a.statement.days}")
            if (d.isLocked) Problem("The time to pay is over. Your shop opens when your payment is approved.") else d.payBy?.let { Fact(Icons.Outlined.CalendarToday, "Pay by ${Show.lastDay(it, zone)}. It must be approved by then.", Orange) }
            SoftButton("See the statement", icon = Icons.Outlined.ReceiptLong) { onStatement(a.statement.id) }
        }
        d.hasWaiting || !Show.isZero(d.amount) -> big("You owe so far", d.amount, if (d.hasWaiting) waiting else "You get a statement at the next closing. You can also pay now.")
        else -> { Text("Nothing to pay", fontSize = 18.sp, fontWeight = FontWeight.SemiBold); Small("What you owe for new orders shows up here.") }
    }
}

/** The shop sends the money itself, then its receipt. */
@Composable private fun PayCard(a: ShopPayments, onSend: suspend (Map<String, Any?>, ByteArray) -> Unit) = CardColumn(space = 14.dp) {
    val context = LocalContext.current
    val app = LocalApp.current
    val due = a.dues?.amount.orEmpty()
    var account by remember { mutableStateOf(a.accounts.singleOrNull()?.id) }
    var amount by remember { mutableStateOf(due) }
    var number by remember { mutableStateOf("") }
    var file by remember { mutableStateOf<ByteArray?>(null) }
    val (work, run) = rememberWork()
    val photo = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri -> if (uri != null) run { file = receiptFile(context, uri) } }
    val pdf = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> if (uri != null) run { file = receiptFile(context, uri) } }
    SectionTitle(if (a.mayPayPart) "Pay what you owe" else "Pay ${Show.money(due)}", note = if (a.mayPayPart) "Before the closing you can pay all of it or a part." else null)
    if (a.accounts.isEmpty()) { Text("There is no account to pay to right now. Ask our team in a chat."); return@CardColumn }
    Text("1. Send the money to one of these accounts, and choose the one you used.", fontSize = 14.sp)
    a.accounts.forEach { one ->
        val on = account == one.id
        Row(Modifier.press(label = "I paid to ${one.title}") { account = one.id }.semantics { selected = on; role = Role.RadioButton }.fillMaxWidth().border(if (on) 1.5.dp else 0.8.dp, if (on) accent else Line, cardShape).padding(12.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
            Icon(if (on) Icons.Default.RadioButtonChecked else Icons.Default.RadioButtonUnchecked, null, tint = if (on) accent else Grey)
            Column(Modifier.weight(1f)) { Text(one.title, fontWeight = FontWeight.Medium); Text(one.accountNumber, fontSize = 17.sp, fontWeight = FontWeight.Bold); Small(one.accountName); one.note?.let { Small(it) } }
            ChipButton("Copy", soft = true) { context.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText(one.title, one.accountNumber)); app.notice = "The number is copied." }
        }
    }
    Text("2. Add your receipt: a screenshot, a photo or a PDF.", fontSize = 14.sp)
    file?.let { f -> if (f.isPdf) Fact(Icons.Default.PictureAsPdf, "Your PDF is added", Green) else remember(f) { BitmapFactory.decodeByteArray(f, 0, f.size)?.asImageBitmap() }?.let { Image(it, "Your receipt", Modifier.fillMaxWidth().heightIn(max = 240.dp).clip(cardShape), contentScale = ContentScale.Fit) } }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ChipButton(if (file == null) "Choose a picture" else "Another picture", icon = Icons.Default.PhotoCamera, soft = true) { photo.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
        ChipButton("Choose a PDF", icon = Icons.Default.PictureAsPdf, soft = true) { pdf.launch(arrayOf("application/pdf")) }
    }
    if (a.mayPayPart) Field(amount, { amount = it.amount() }, "Amount you sent", type = KeyboardType.Decimal, prefix = "Rs.")
    Field(number, { number = it.take(100) }, "Transaction number (optional)", prompt = "It is on your receipt")
    Problem(work.problem)
    PrimaryButton("Send receipt", busy = work.busy) {
        val chosen = account
        val f = file
        if (chosen == null) work.problem = "Choose the account you paid to."
        else if (f == null) work.problem = "Add a picture or PDF of your receipt."
        else if ((amount.toDoubleOrNull() ?: 0.0) <= 0) work.problem = "Enter the amount you sent."
        else run { onSend(mapOf("payment_account_id" to chosen, "amount" to if (a.mayPayPart) amount else due, "transaction_number" to number.trim().ifEmpty { null }), f) }
    }
}

/** A private picture or PDF. With a [printName] it can be printed or saved from the phone's print window. */
@Composable fun ReceiptView(path: String, title: String, printName: String? = null, onClose: () -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    var file by remember { mutableStateOf<ByteArray?>(null) }
    val loaded = rememberLoaded(path) { app.api.file(path).let { f -> file = f; if (f.isPdf) pdfPages(context, f) else listOfNotNull(BitmapFactory.decodeByteArray(f, 0, f.size)) } }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.sheet()) {
            PageHeader(title, null, onClose, close = true)
            Column(Modifier.weight(1f).scrollable().padding(16.dp), Arrangement.spacedBy(12.dp)) { loaded.Show { pages -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) { pages.forEach { Image(it.asImageBitmap(), null, Modifier.fillMaxWidth().background(Color.White), contentScale = ContentScale.FillWidth) }; if (pages.isEmpty()) Problem("This file could not be opened.") } } }
            file?.takeIf { it.isPdf && printName != null }?.let { pdf -> Box(Modifier.padding(16.dp, 12.dp)) { PrimaryButton("Print or save", icon = Icons.Default.Print) { print(context, printName!!, pdf) } } }
        }
    }
}

private fun print(context: Context, name: String, pdf: ByteArray) {
    context.getSystemService(PrintManager::class.java).print(name, object : PrintDocumentAdapter() {
        override fun onLayout(old: PrintAttributes?, new: PrintAttributes?, cancel: CancellationSignal?, done: LayoutResultCallback, extras: Bundle?) {
            if (cancel?.isCanceled == true) done.onLayoutCancelled() else done.onLayoutFinished(PrintDocumentInfo.Builder("$name.pdf").setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT).build(), old != new)
        }
        override fun onWrite(pages: Array<out PageRange>?, to: ParcelFileDescriptor, cancel: CancellationSignal?, done: WriteResultCallback) {
            try { java.io.FileOutputStream(to.fileDescriptor).use { it.write(pdf) }; done.onWriteFinished(arrayOf(PageRange.ALL_PAGES)) } catch (e: java.io.IOException) { done.onWriteFailed(e.message) }
        }
    }, null)
}

private suspend fun pdfPages(context: Context, pdf: ByteArray): List<Bitmap> = withContext(Dispatchers.IO) {
    val file = java.io.File.createTempFile("receipt", ".pdf", context.cacheDir)
    try {
        file.writeBytes(pdf)
        PdfRenderer(ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)).use { r -> (0 until minOf(r.pageCount, 5)).map { i -> r.openPage(i).use { p -> Bitmap.createBitmap(1200, 1200 * p.height / p.width, Bitmap.Config.ARGB_8888).also { it.eraseColor(android.graphics.Color.WHITE); p.render(it, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY) } } } }
    } catch (e: Exception) { emptyList() } finally { file.delete() }
}

// Account and statements

@Composable fun ShopAccountScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    var wallet by remember { mutableStateOf(app.kept["shop-wallet"]?.value as ShopWallet?) }
    val visit = app.visit
    val pages = rememberPages("shop-entries", alwaysAsks = true) { Pages<WalletEntry>({ it.id }) { page -> app.api.get<ShopWallet>("vendor/wallet", mapOf("page" to "$page")).let { wallet = it; app.keep("shop-wallet", it, visit); PagedAnswer(it.data, it.meta) } } }
    Screen("Account", "Every completed order is added here") { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            wallet?.let { w -> item {
                val owes = w.standing.balance.startsWith("-")
                CardColumn {
                    Small(if (owes) "You owe the platform" else "The platform owes you")
                    Text(Show.money(plain(w.standing.balance)), fontSize = 30.sp, lineHeight = 36.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta)
                    Small(if (owes) w.standing.limit?.let { "New orders stop at ${Show.money(it)}." } ?: "Commission and charges on orders you took the cash for." else "From orders where a platform driver took the cash.")
                    if (w.takesCommission) Row { Text("Commission on the food price", Modifier.weight(1f), color = Grey, fontSize = 14.sp); Text("${"${w.commissionPercent}".removeSuffix(".0")}%", fontWeight = FontWeight.Medium) }
                    if (w.deliverySharePercent > 0) Row { Text("Platform's part of delivery", Modifier.weight(1f), color = Grey, fontSize = 14.sp); Text("${"${w.deliverySharePercent}".removeSuffix(".0")}%", fontWeight = FontWeight.Medium) }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { ChipButton("Statements", icon = Icons.Outlined.ReceiptLong, soft = true) { go(StatementsRoute) }; ChipButton("Payments", icon = Icons.Outlined.Payments, soft = true) { go(PaymentsRoute) } }
                }
            } }
            items(pages.items.orEmpty(), key = { it.id }) { e -> Box(Modifier.press(e.orderNumber != null) { e.orderNumber?.let { go(ShopOrderRoute(it)) } }) { WalletRow(e) } }
            if (pages.items?.isEmpty() == true) item { Empty(Icons.Outlined.ReceiptLong, "Nothing here yet", "Your completed orders and payments show up here.") }
            pageEnd(pages)
        }
    }
}

@Composable private fun StatementTag(s: Statement) = Tag(if (s.isOverdue) "Overdue" else s.statusLabel, if (s.isOverdue) Red else when (s.status) { "settled" -> Green; "open" -> Orange; else -> Grey })

@Composable fun StatementsScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    var isOn by remember { mutableStateOf(true) }
    val pages = rememberPages("statements", alwaysAsks = true) { Pages<Statement>({ it.id }) { page -> app.api.get<Statements>("vendor/statements", mapOf("page" to "$page")).let { isOn = it.isOn; PagedAnswer(it.data, it.meta) } } }
    Screen("Statements", "What you and the platform pay each other") { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(pages.items.orEmpty(), key = { it.id }) { s ->
                Row(Modifier.press { go(StatementRoute(s.id)) }.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), Arrangement.spacedBy(4.dp)) { Text(s.days, fontWeight = FontWeight.SemiBold); s.dueAt?.let { Small("Pay by ${Show.lastDay(it, app.config?.timezone)}") }; StatementTag(s) }
                    Column(horizontalAlignment = Alignment.End) { Small(if (Show.isZero(s.closingBalance)) "Nothing to pay" else if (s.isOwed) "You pay" else "Platform pays you"); Money(plain(s.closingBalance), 16) }
                }
            }
            if (pages.items?.isEmpty() == true) item { Empty(Icons.Outlined.ReceiptLong, "No statements yet", if (isOn) "You get one at each closing, when you had completed orders or payments." else "The platform makes no statements right now. Your balance is on the Account page.") }
            pageEnd(pages)
        }
    }
}

@Composable fun StatementScreen(id: Int) {
    val app = LocalApp.current
    val go = LocalGo.current
    val zone = app.config?.timezone
    val loaded = rememberLoaded(id, name = "statement/$id", alwaysAsks = true) { app.api.get<StatementAnswer>("vendor/statements/$id") }
    val pages = remember { Pages<WalletEntry>({ it.id }) { page -> app.api.get<StatementAnswer>("vendor/statements/$id", mapOf("page" to "$page")).let { PagedAnswer(it.data, it.meta) } } }
    LaunchedEffect(loaded.value) { loaded.value?.let { if (pages.items == null) { pages.items = it.data; pages.next = if (it.meta.lastPage > 1) 2 else null } } }
    Screen("Statement", loaded.value?.statement?.days, trailing = { loaded.value?.let { StatementTag(it.statement) } }) { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item { loaded.Show { a ->
                val s = a.statement
                CardColumn {
                    Small(if (s.opensAt != null) "${Show.time(s.opensAt)} to ${Show.time(s.closesAt)}" else "Everything up to ${Show.time(s.closesAt)}")
                    (listOf("Open from before" to s.openingBalance) + a.lines.map { it.label to it.amount }).forEach { (label, amount) -> Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) { Text(label, Modifier.weight(1f), color = Grey, fontSize = 14.sp); Text((if (amount.startsWith("-")) "– " else "") + Show.money(plain(amount)), fontSize = 14.sp, fontWeight = FontWeight.Medium) } }
                    HorizontalDivider()
                    val isPaid = s.status == "settled"
                    BillRow(if (Show.isZero(s.closingBalance)) "Nothing to pay" else if (s.isOwed) (if (isPaid) "You paid" else "You pay") else if (isPaid) "The platform paid you" else "The platform pays you", plain(s.closingBalance), total = true)
                    if (s.status == "open" && s.remaining != s.closingBalance) BillRow("Still to pay", plain(s.remaining))
                    if (s.isOverdue) Problem("The last date to pay was ${Show.lastDay(s.dueAt, zone)}. Your shop is locked until it is paid.") else s.dueAt?.let { Fact(Icons.Outlined.CalendarToday, "Pay by ${Show.lastDay(it, zone)}, or your shop is locked.", Orange) }
                    Small(when { s.isOverdue -> "No new statement is made until then."; s.status == "open" -> if (s.dueAt != null) "Not paid yet." else "Not paid yet. If it stays unpaid, it moves into the next statement."; isPaid -> "Settled. Nothing is left to pay."; else -> "This amount moved into a later statement, so it is not paid from here." })
                    if (s.isOwed && s.status == "open") PrimaryButton("Go to payments", icon = Icons.Default.Payments) { go(PaymentsRoute) }
                }
            } }
            if (pages.items?.isNotEmpty() == true) item { SectionTitle("What it is made of") }
            items(pages.items.orEmpty(), key = { it.id }) { e -> Box(Modifier.press(e.orderNumber != null) { e.orderNumber?.let { go(ShopOrderRoute(it)) } }) { WalletRow(e) } }
            if (pages.items != null) pageEnd(pages)
        }
    }
}
