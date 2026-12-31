package com.backcaps.delicaciasphere.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QuestionAnswer
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QuestionAnswer
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.AppState
import com.backcaps.delicaciasphere.core.Phase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable object HomeRoute
@Serializable object ChatsRoute
@Serializable object BucketRoute
@Serializable object ProfileRoute
@Serializable data class ShopRoute(val slug: String)
@Serializable data class DishRoute(val slug: String, val id: Int)
@Serializable data class ShopsRoute(val categoryId: Int? = null, val name: String = "All shops")
@Serializable data class ReviewsRoute(val slug: String)
@Serializable object SearchRoute
@Serializable object CheckoutRoute
@Serializable object OrdersRoute
@Serializable data class OrderRoute(val number: String)
@Serializable data class TrackRoute(val number: String)
@Serializable data class ChatRoute(val id: Int, val title: String)
@Serializable object AddressesRoute
@Serializable object FavoritesRoute
@Serializable object NotificationsRoute
@Serializable object PersonalInfoRoute
@Serializable object HelpRoute

fun CoroutineScope.launchIn(work: suspend () -> Unit) { launch { work() } }
@Composable fun Modifier.scrollable() = verticalScroll(rememberScrollState())
fun Context.open(link: String) { runCatching { startActivity(Intent(if (link.startsWith("tel:")) Intent.ACTION_DIAL else Intent.ACTION_VIEW, Uri.parse(link))) } }

@Composable fun Root(app: AppState) {
    // The design has no dark version.
    MaterialTheme(appColors(accentOf(app.config?.colorScheme)), typography = appType) {
        CompositionLocalProvider(LocalApp provides app) {
            Surface(Modifier.fillMaxSize(), color = Canvas) {
                Crossfade(app.phase, label = "phase") {
                    when (it) { Phase.Splash -> Splash(app); Phase.Welcome -> AuthFlow(); Phase.Waiting -> com.backcaps.delicaciasphere.partner.WaitingScreen(); Phase.Main -> if (app.isPartner) com.backcaps.delicaciasphere.partner.PartnerMain(app) else Main(app) }
                }
                Notice(app)
                AskForAlerts(app)
            }
        }
    }
}

/** Asked when the app first opens, never in the middle of an order. */
@Composable private fun AskForAlerts(app: AppState) {
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) {}
    val isOpen = app.phase != Phase.Splash
    LaunchedEffect(isOpen) { if (isOpen && app.shouldAskForAlerts()) ask.launch(android.Manifest.permission.POST_NOTIFICATIONS) }
}

@Composable private fun Notice(app: AppState) = Box(Modifier.fillMaxSize().safeDrawingPadding().padding(12.dp), Alignment.TopCenter) {
    var last by remember { mutableStateOf("") }
    app.notice?.let { last = it }
    LaunchedEffect(app.notice) { if (app.notice != null) { delay(4_000); app.notice = null } }
    AnimatedVisibility(app.notice != null) {
        Text(last, Modifier.shadow(10.dp, RoundedCornerShape(16.dp)).background(Ink).clickable { app.notice = null }.padding(16.dp, 12.dp).semantics { liveRegion = LiveRegionMode.Polite },
            Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable private fun Splash(app: AppState) = Doodle(Modifier.fillMaxSize()) {
    Column(Modifier.fillMaxSize().safeDrawingPadding().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Spacer(Modifier.weight(1f))
        Image(painterResource(R.drawable.logo), null, Modifier.width(280.dp))
        Text(if (app.isPartner) "Delicacia Partner" else "Delicacia Sphere", fontFamily = futura, fontWeight = FontWeight.Bold, fontSize = 23.sp)
        Spacer(Modifier.weight(1f))
        app.startProblem?.let { Text(it, textAlign = TextAlign.Center); Button({ app.start() }) { Text("Try again") }; Spacer(Modifier.height(24.dp)) }
        Text("POWERED BY", fontFamily = futura, fontSize = 14.sp)
        Image(painterResource(R.drawable.backcaps_logo), "BackCAPS", Modifier.width(60.dp))
    }
}

class Tab(val route: Any, val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector, val selected: androidx.compose.ui.graphics.vector.ImageVector)
private val tabs = listOf(
    Tab(HomeRoute, "Home", Icons.Outlined.Home, Icons.Default.Home), Tab(ChatsRoute, "Chat", Icons.Outlined.QuestionAnswer, Icons.Default.QuestionAnswer),
    Tab(BucketRoute, "Bucket", Icons.Outlined.ShoppingBag, Icons.Default.ShoppingBag), Tab(ProfileRoute, "Profile", Icons.Outlined.Person, Icons.Default.Person),
)

@Composable private fun Main(app: AppState) {
    val nav = rememberNavController()
    val scope = rememberCoroutineScope()
    val destination = nav.currentBackStackEntryAsState().value?.destination
    fun openTab(route: Any) = nav.navigate(route) { popUpTo(nav.graph.findStartDestination().id) { saveState = true }; launchSingleTop = true; restoreState = true }

    LaunchedEffect(app.opening) { app.opening?.let { route -> app.opening = null; if (tabs.any { it.route === route }) openTab(route) else nav.navigate(route) } }
    LaunchedEffect(app.user?.id) { app.user?.let { app.live.listen("private-user.${it.id}") { scope.launch { app.refreshUnread(); app.checkAlerts() } } } }
    CompositionLocalProvider(LocalGo provides { route -> if (tabs.any { it.route === route }) openTab(route) else nav.navigate(route) { launchSingleTop = true } }, LocalBack provides { nav.popBackStack() }) {
        Box(Modifier.fillMaxSize()) {
            // A page slides in over the one before it; tabs only fade.
            val isTab = { entry: androidx.navigation.NavBackStackEntry -> tabs.any { entry.destination.hasRoute(it.route::class) } }
            val fade = androidx.compose.animation.core.tween<Float>(220)
            val slide = androidx.compose.animation.core.tween<androidx.compose.ui.unit.IntOffset>(300, easing = androidx.compose.animation.core.FastOutSlowInEasing)
            NavHost(nav, HomeRoute,
                enterTransition = { if (isTab(targetState)) fadeIn(fade) else slideInHorizontally(slide) { it / 4 } + fadeIn(fade) },
                exitTransition = { if (isTab(targetState)) fadeOut(fade) else slideOutHorizontally(slide) { -it / 10 } + fadeOut(fade) },
                popEnterTransition = { if (isTab(initialState)) fadeIn(fade) else slideInHorizontally(slide) { -it / 10 } + fadeIn(fade) },
                popExitTransition = { if (isTab(initialState)) fadeOut(fade) else slideOutHorizontally(slide) { it / 4 } + fadeOut(fade) },
            ) {
                composable<HomeRoute> { HomeScreen() }
                composable<ChatsRoute> { ChatsScreen() }
                composable<BucketRoute> { BucketScreen() }
                composable<ProfileRoute> { ProfileScreen() }
                composable<ShopRoute> { ShopScreen(it.toRoute<ShopRoute>().slug) }
                composable<DishRoute> { val r = it.toRoute<DishRoute>(); DishScreen(r.slug, r.id) }
                composable<ShopsRoute> { val r = it.toRoute<ShopsRoute>(); ShopsScreen(r.categoryId, r.name) }
                composable<ReviewsRoute> { ReviewsScreen(it.toRoute<ReviewsRoute>().slug) }
                composable<SearchRoute> { SearchScreen() }
                composable<CheckoutRoute> { CheckoutScreen(onPlaced = { number -> nav.navigate(OrderRoute(number)) { popUpTo<BucketRoute>() } }, onHome = { nav.popBackStack(HomeRoute, false) }) }
                composable<OrdersRoute> { OrdersScreen() }
                composable<OrderRoute> { OrderScreen(it.toRoute<OrderRoute>().number) }
                composable<TrackRoute> { TrackScreen(it.toRoute<TrackRoute>().number) }
                composable<ChatRoute> { val r = it.toRoute<ChatRoute>(); ChatScreen(r.id, r.title) }
                composable<AddressesRoute> { AddressesScreen() }
                composable<FavoritesRoute> { FavoritesScreen() }
                composable<NotificationsRoute> { NotificationsScreen() }
                composable<PersonalInfoRoute> { PersonalInfoScreen() }
                composable<HelpRoute> { HelpScreen() }
            }
            TabBar(tabs, destination, { when (it) { ChatsRoute -> app.unread.chats; BucketRoute -> app.bucket?.itemCount ?: 0; else -> 0 } }, ::openTab)
        }
    }
    app.pendingAdd?.let { pending ->
        AlertDialog({ app.pendingAdd = null }, title = { Text("Start a new bucket?") }, text = { Text(pending.message) },
            confirmButton = { TextButton({ app.pendingAdd = null; scope.launch { app.add(pending.path, pending.body + ("start_new" to true), pending.done) } }) { Text("Start new", color = Red) } },
            dismissButton = { TextButton({ app.pendingAdd = null }) { Text("Keep my bucket") } })
    }
}

/** The floating bar at the bottom, with a pill on the current tab. */
@Composable fun BoxScope.TabBar(tabs: List<Tab>, destination: androidx.navigation.NavDestination?, count: (Any) -> Int, openTab: (Any) -> Unit) {
            val current = tabs.find { destination?.hasRoute(it.route::class) == true }
            // Fades what scrolls behind, so words never run through the bar.
            if (current != null) Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(132.dp).background(Brush.verticalGradient(0f to Canvas.copy(alpha = 0f), 0.45f to Canvas)))
            if (current != null) Row(
                Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(horizontal = 16.dp, vertical = 8.dp).widthIn(max = 420.dp).fillMaxWidth().shadow(12.dp, CircleShape, spotColor = Color(0x660B1437)).background(Color.White, CircleShape).border(0.8.dp, Line, CircleShape).padding(8.dp),
                Arrangement.SpaceBetween, Alignment.CenterVertically,
            ) {
                tabs.forEach { tab ->
                    val on = tab === current
                    val count = count(tab.route)
                    Box {
                        val fill by androidx.compose.animation.animateColorAsState(if (on) accent else accent.copy(alpha = 0f), label = "tab")
                        Row(Modifier.clip(CircleShape).background(fill).animateContentSize(androidx.compose.animation.core.spring(0.75f, 500f)).selectable(on, role = Role.Tab) { openTab(tab.route) }.padding(18.dp, 11.dp), Arrangement.spacedBy(6.dp), Alignment.CenterVertically) {
                            Icon(if (on) tab.selected else tab.icon, tab.title, Modifier.bounceOn(on), tint = if (on) Color.White else Color(0xFF8794B4))
                            if (on) Text(tab.title, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                        }
                        if (!on) CountBadge(count, Modifier.align(Alignment.TopEnd).padding(4.dp))
                    }
                }
            }
}

/** Room under tab screens for the floating bar. */
val tabBarSpace = 96.dp
@Composable fun TabScreen(content: @Composable ColumnScope.() -> Unit) = Box(Modifier.fillMaxSize().statusBarsPadding(), Alignment.TopCenter) {
    Column(Modifier.widthIn(max = 840.dp).fillMaxWidth().scrollable().padding(16.dp).navigationBarsPadding().padding(bottom = tabBarSpace), Arrangement.spacedBy(18.dp), content = content)
}
