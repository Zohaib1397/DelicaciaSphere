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

@Composable fun ProfileScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    var asks by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { app.refreshUnread() }
    TabScreen {
        val user = app.user
        ScreenTitle("Profile")
        if (user != null) Row(Modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
            UserPicture(user, 64.dp)
            Column { Text(user.fullName, fontSize = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis); Small(user.email, lines = 1) }
        } else Column(Modifier.fillMaxWidth().card().padding(16.dp), Arrangement.spacedBy(8.dp), Alignment.CenterHorizontally) {
            Image(painterResource(R.drawable.logo), null, Modifier.width(110.dp))
            Text("You are ordering as a guest", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
            Text("Sign in to save addresses and favorites, chat and review. Your bucket and orders come with you.", color = Grey, fontSize = 14.sp, textAlign = TextAlign.Center)
            PrimaryButton("Login or Signup") { app.phase = Phase.Welcome }
        }
        if (user != null) {
            if (app.needsEmailVerification) VerifyEmail()
            Group { Entry("Personal info", Icons.Default.Person, Teal) { go(PersonalInfoRoute) }; Entry("Addresses", Icons.Default.Place, accent) { go(AddressesRoute) } }
        }
        Group {
            Entry("My orders", Icons.AutoMirrored.Filled.Assignment, Orange) { go(OrdersRoute) }
            if (user != null) { Entry("Favorites", Icons.Default.Favorite, Red) { go(FavoritesRoute) }; Entry("Notifications", Icons.Default.Notifications, Color(0xFF6D4AFF), app.unread.notifications) { go(NotificationsRoute) } }
            Entry("Help", Icons.AutoMirrored.Filled.Help, Green) { go(HelpRoute) }
        }
        if (user != null) Group { Entry("Log out", Icons.AutoMirrored.Outlined.Logout, Red) { asks = true } }
    }
    if (asks) AlertDialog({ asks = false }, title = { Text("Log out on this phone?") }, dismissButton = { TextButton({ asks = false }) { Text("Stay") } }, confirmButton = { TextButton({ asks = false; app.logout() }) { Text("Log out", color = Red) } })
}

@Composable fun Group(content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth().card().padding(vertical = 5.dp), content = content)
@Composable fun Entry(title: String, icon: ImageVector, color: Color, count: Int = 0, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(14.dp, 9.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
        IconCircle(icon, color, 38.dp)
        Text(title, Modifier.weight(1f), fontWeight = FontWeight.Medium); CountBadge(count); Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Grey)
    }

@Composable fun FavoritesScreen() {
    val app = LocalApp.current
    val loaded = rememberLoaded(app.reloadKey, name = "favorites", alwaysAsks = true) { app.api.get<ListAnswer<DishCard>>("favorites").data.also { list -> app.favoriteIds = list.map { it.id }.toSet() } }
    Screen("Favorites", "Dishes you marked with a heart") { padding ->
        Scroll(padding, 840.dp) {
            loaded.Show { dishes ->
                val shown = dishes.filter { it.id in app.favoriteIds }
                if (shown.isEmpty()) Empty(Icons.Default.FavoriteBorder, "No favorites yet", "Tap the heart on a dish to keep it here.") else DishGrid(shown)
            }
        }
    }
}

@Composable fun NotificationsScreen() {
    val app = LocalApp.current
    val go = LocalGo.current
    Screen("Notifications") { padding ->
        Scroll(padding) {
            if (!app.isSignedIn) { SignInPrompt("Get news about your orders here."); return@Scroll }
            val loaded = rememberLoaded(name = "notifications", alwaysAsks = true) {
                app.api.get<ListAnswer<AppNotification>>("notifications").data.also { list ->
                    if (list.any { !it.isRead }) app.attempt { app.api.call("PUT", "notifications/read"); app.unread = app.unread.copy(notifications = 0) }
                }
            }
            loaded.Show { list -> Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (list.isEmpty()) Empty(Icons.Outlined.Notifications, "Nothing new", "News about your orders shows up here.")
                list.forEach { n ->
                    Row(Modifier.press(n.orderNumber != null) { go(OrderRoute(n.orderNumber!!)) }.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(12.dp)) {
                        IconCircle(if (n.orderNumber != null) Icons.Default.TakeoutDining else Icons.Default.Notifications)
                        Column(Modifier.weight(1f)) { Text(n.title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold); n.body?.let { Small(it) }; Text(Show.time(n.createdAt), fontSize = 11.sp, color = Grey) }
                        if (!n.isRead) Box(Modifier.size(8.dp).background(Red, CircleShape))
                    }
                }
            } }
        }
    }
}
