package com.backcaps.delicaciasphere.partner

import androidx.compose.foundation.layout.*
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import com.backcaps.delicaciasphere.ui.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object ShopHomeRoute
@Serializable object ShopOrdersRoute
@Serializable data class ShopOrderRoute(val number: String)
@Serializable object MenuRoute
@Serializable object ShopReviewsRoute
@Serializable data class DishEditRoute(val id: Int? = null)
@Serializable object ShopProfileRoute
@Serializable object ShopDeliveryRoute
@Serializable object OwnDriversRoute
@Serializable object OffersRoute
@Serializable data class OfferEditRoute(val id: Int? = null)
@Serializable object ExtrasRoute
@Serializable object PaymentsRoute
@Serializable object ShopAccountRoute
@Serializable object StatementsRoute
@Serializable data class StatementRoute(val id: Int)
@Serializable object DriverHomeRoute
@Serializable object JobsRoute
@Serializable data class JobRoute(val number: String)
@Serializable object WalletRoute

private val shopTabs = listOf(
    Tab(ShopHomeRoute, "Home", Icons.Outlined.Home, Icons.Default.Home), Tab(ShopOrdersRoute, "Orders", Icons.AutoMirrored.Outlined.Assignment, Icons.AutoMirrored.Filled.Assignment),
    Tab(MenuRoute, "Menu", Icons.Outlined.RestaurantMenu, Icons.Default.RestaurantMenu), Tab(ChatsRoute, "Chat", Icons.Outlined.QuestionAnswer, Icons.Default.QuestionAnswer),
    Tab(ProfileRoute, "Profile", Icons.Outlined.Person, Icons.Default.Person),
)
private val driverTabs = listOf(
    Tab(DriverHomeRoute, "Home", Icons.Outlined.Home, Icons.Default.Home), Tab(JobsRoute, "Jobs", Icons.Outlined.DeliveryDining, Icons.Default.DeliveryDining),
    Tab(ChatsRoute, "Chat", Icons.Outlined.QuestionAnswer, Icons.Default.QuestionAnswer), Tab(ProfileRoute, "Profile", Icons.Outlined.Person, Icons.Default.Person),
)

/** The shop's or the driver's side, by the account that signed in. */
@Composable fun PartnerMain(app: AppState) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    // Kept while the page fades out after signing out.
    val isShop = remember { app.user?.role == "vendor" }
    val tabs = if (isShop) shopTabs else driverTabs
    val destination = nav.currentBackStackEntryAsState().value?.destination
    fun openTab(route: Any) = nav.navigate(route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }
    fun open(route: Any) {
        // Notifications and chats name an order; here it is the shop's order or the driver's job.
        val to = if (route is OrderRoute) { if (isShop) ShopOrderRoute(route.number) else JobRoute(route.number) } else route
        if (tabs.any { it.route === to }) openTab(to) else nav.navigate(to) { launchSingleTop = true }
    }
    LaunchedEffect(app.opening) { app.opening?.let { app.opening = null; open(it) } }
    LaunchedEffect(app.user?.id) { app.user?.let { app.live.listen("private-user.${it.id}") { scope.launch { app.refreshUnread(); app.checkAlerts() } } } }
    CompositionLocalProvider(LocalGo provides ::open, LocalBack provides { nav.popBackStack() }) {
        Box(Modifier.fillMaxSize()) {
            NavHost(nav, tabs.first().route) {
                composable<ShopHomeRoute> { ShopHomeScreen() }
                composable<ShopOrdersRoute> { ShopOrdersScreen() }
                composable<ShopOrderRoute> { ShopOrderScreen(it.toRoute<ShopOrderRoute>().number) }
                composable<MenuRoute> { MenuScreen() }
                composable<ShopReviewsRoute> { ShopReviewsScreen() }
                composable<DishEditRoute> { DishEditScreen(it.toRoute<DishEditRoute>().id) }
                composable<ShopProfileRoute> { ShopProfileScreen() }
                composable<ShopDeliveryRoute> { ShopDeliveryScreen() }
                composable<OwnDriversRoute> { OwnDriversScreen() }
                composable<OffersRoute> { OffersScreen() }
                composable<OfferEditRoute> { OfferEditScreen(it.toRoute<OfferEditRoute>().id) }
                composable<ExtrasRoute> { ExtrasScreen() }
                composable<PaymentsRoute> { PaymentsScreen() }
                composable<ShopAccountRoute> { ShopAccountScreen() }
                composable<StatementsRoute> { StatementsScreen() }
                composable<StatementRoute> { StatementScreen(it.toRoute<StatementRoute>().id) }
                composable<DriverHomeRoute> { DriverHomeScreen() }
                composable<JobsRoute> { JobsScreen() }
                composable<JobRoute> { JobScreen(it.toRoute<JobRoute>().number) }
                composable<WalletRoute> { WalletScreen() }
                composable<ChatsRoute> { ChatsScreen() }
                composable<ChatRoute> { val r = it.toRoute<ChatRoute>(); ChatScreen(r.id, r.title) }
                composable<ProfileRoute> { PartnerProfile(isShop) }
                composable<NotificationsRoute> { NotificationsScreen() }
                composable<PersonalInfoRoute> { PersonalInfoScreen() }
                composable<HelpRoute> { HelpScreen() }
            }
            TabBar(tabs, destination, { if (it === ChatsRoute) app.unread.chats else 0 }, ::openTab)
        }
    }
}

@Composable private fun PartnerProfile(isShop: Boolean) {
    val app = LocalApp.current
    val go = LocalGo.current
    var asks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { app.refreshUnread() }
    TabScreen {
        ScreenTitle("Profile")
        app.user?.let { user ->
            Row(Modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                UserPicture(user, 64.dp)
                Column { Text(user.fullName, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); Small(user.email, lines = 1); Small(if (isShop) "Shop" else "Driver", color = accent) }
            }
            if (app.needsEmailVerification) VerifyEmail()
        }
        Group {
            Entry("Personal info", Icons.Default.Person, Teal) { go(PersonalInfoRoute) }
            if (isShop) { Entry("Shop profile", Icons.Default.Storefront, accent) { go(ShopProfileRoute) }; Entry("Orders and delivery", Icons.Default.DeliveryDining, Green) { go(ShopDeliveryRoute) }; Entry("Offers", Icons.Default.LocalOffer, Red) { go(OffersRoute) }; Entry("Sizes and extras", Icons.Default.Tune, Color(0xFF6D4AFF)) { go(ExtrasRoute) }; Entry("My drivers", Icons.Default.Groups, Teal) { go(OwnDriversRoute) }; Entry("Payments", Icons.Default.Payments, Orange) { go(PaymentsRoute) }; Entry("Account", Icons.Default.AccountBalanceWallet, Green) { go(ShopAccountRoute) } }
            if (isShop) Entry("Reviews", Icons.Default.Star, Orange) { go(ShopReviewsRoute) } else Entry("Wallet", Icons.Default.AccountBalanceWallet, Orange) { go(WalletRoute) }
            Entry("Notifications", Icons.Default.Notifications, Color(0xFF6D4AFF), app.unread.notifications) { go(NotificationsRoute) }
            Entry("Help", Icons.AutoMirrored.Filled.Help, Green) { go(HelpRoute) }
        }
        Group { Entry("Log out", Icons.AutoMirrored.Outlined.Logout, Red) { asks = true } }
    }
    if (asks) AlertDialog({ asks = false }, title = { Text("Log out on this phone?") }, dismissButton = { TextButton({ asks = false }) { Text("Stay") } }, confirmButton = { TextButton({ asks = false; app.logout() }) { Text("Log out", color = Red) } })
}

/** The form for a new shop or driver. */
@Composable fun Apply(onLogin: () -> Unit) {
    val app = LocalApp.current
    var kind by rememberSaveable { mutableStateOf("vendor") }
    var name by rememberSaveable { mutableStateOf("") }
    var email by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var shop by rememberSaveable { mutableStateOf("") }
    var address by rememberSaveable { mutableStateOf("") }
    var vehicle by rememberSaveable { mutableStateOf("bike") }
    var plate by rememberSaveable { mutableStateOf("") }
    var licence by rememberSaveable { mutableStateOf("") }
    var agrees by rememberSaveable { mutableStateOf(false) }
    val (work, run) = rememberWork()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        FormTitle("Work with us", "We look at every application ourselves")
        PillPicker(listOf("vendor" to "I have a shop", "driver" to "I deliver"), kind) { kind = it }
        Field(name, { name = it }, "Full name", Icons.Outlined.Person, prompt = "Ayesha Khan")
        Field(email, { email = it }, "Email address", Icons.Outlined.Email, type = KeyboardType.Email, prompt = "you@example.com")
        Field(phone, { phone = it }, "Phone number", type = KeyboardType.Phone, prefix = "+92", prompt = "3XX XXXXXXX")
        if (kind == "vendor") {
            Field(shop, { shop = it }, "Shop name", Icons.Outlined.Storefront, prompt = "Biryani Darbar")
            Field(address, { address = it }, "Shop address", Icons.Outlined.Place, prompt = "Area and road", lines = 3)
        } else {
            PillPicker(listOf("bike" to "Bike", "car" to "Car", "van" to "Van"), vehicle) { vehicle = it }
            Field(plate, { plate = it }, "Number plate", Icons.Outlined.Pin, prompt = "ABC-123")
            Field(licence, { licence = it }, "Driving licence number", Icons.Outlined.Badge)
        }
        Field(password, { password = it }, "Password", Icons.Outlined.Lock, type = KeyboardType.Password, prompt = "Your password")
        Small("At least 8 characters, with letters and numbers.", Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Checkbox(agrees, { agrees = it }); Text("I agree to the terms & conditions", color = Grey) }
        Problem(work.problem)
        PrimaryButton("Send application", busy = work.busy) {
            if (!agrees) work.problem = "Please agree to the terms & conditions."
            else run {
                app.applyAs(kind, mapOf("full_name" to name.trim(), "email" to email.trim(), "phone_number" to Show.localPhone(phone), "password" to password) +
                    if (kind == "vendor") mapOf("shop_name" to shop.trim(), "address" to address.trim()) else mapOf("vehicle_type" to vehicle, "vehicle_number" to plate.trim(), "licence_number" to licence.trim()))
            }
        }
        TextButton(onLogin) { Text("Already have an account? Login") }
    }
}

/** While an admin has not decided yet, or after a no. */
@Composable fun WaitingScreen() {
    val app = LocalApp.current
    var answer by remember { mutableStateOf<Application?>(null) }
    val (work, run) = rememberWork()
    val check: suspend () -> Unit = { answer = app.api.get("application"); if (answer?.status == "approved") app.checkApproval() }
    LaunchedEffect(Unit) { while (true) { app.attempt(check); delay(30_000) } }
    Doodle(Modifier.fillMaxSize()) {
        Column(Modifier.align(Alignment.Center).widthIn(max = 480.dp).safeDrawingPadding().padding(24.dp), Arrangement.spacedBy(12.dp), Alignment.CenterHorizontally) {
            val isRejected = answer?.status == "rejected"
            Motion(if (isRejected) R.raw.anim_question else R.raw.anim_shop, Modifier.size(170.dp))
            Text(if (isRejected) "Not approved this time" else "We are looking at it", fontSize = 24.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta, textAlign = TextAlign.Center)
            Text(if (isRejected) answer?.reason ?: "Our team can tell you more." else "Our team checks every application. We will send you a notification and an email.", color = Grey, textAlign = TextAlign.Center)
            Problem(work.problem)
            if (!isRejected) PrimaryButton("Check again", busy = work.busy) { run(check) }
            SoftButton("Log out") { app.logout() }
        }
    }
}
