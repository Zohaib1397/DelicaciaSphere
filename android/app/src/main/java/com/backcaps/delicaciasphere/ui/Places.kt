package com.backcaps.delicaciasphere.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*
import kotlinx.coroutines.*



fun Modifier.sheet() = fillMaxSize().background(Canvas).navigationBarsPadding().imePadding()

/** The page behind "Deliver to": saved addresses, or a new place on the map. */
@Composable fun PlacePicker(area: ShopArea? = null, onClose: () -> Unit) {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    @Suppress("UNCHECKED_CAST")
    var addresses by remember { mutableStateOf((app.kept["addresses"]?.value as List<Address>?)?.takeIf { it.isNotEmpty() }) }
    var map by remember { mutableStateOf(false) }
    var isKnown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { if (app.isSignedIn) app.attempt { val visit = app.visit; addresses = app.api.get<ListAnswer<Address>>("addresses").data.also { app.keep("addresses", it, visit) }; isKnown = true }; if (addresses == null) addresses = emptyList() }
    val use: suspend (DeliveryPlace) -> Unit = { place ->
        // A place moved on the map is no longer the saved address it came from.
        val isSaved = place.addressId != null && (!isKnown || addresses.orEmpty().any { DeliveryPlace(it) == place })
        val new = if (isSaved) place else place.copy(addressId = null)
        // A new place joins the customer's addresses, as "Save as" says.
        app.choose(if (app.isSignedIn && !isSaved) DeliveryPlace(app.saveAddress(new)) else new)
        onClose()
    }
    Dialog(onClose, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Column(Modifier.sheet()) {
            val list = addresses
            val picks = list != null && (list.isEmpty() || map)
            PageHeader("Deliver to", if (picks) "Move the map to your place" else null, onClose, close = true)
            if (list == null) Box(Modifier.padding(16.dp)) { Skeleton() }
            else if (list.isEmpty() || map) AddressForm(if (map) DeliveryPlace() else app.place ?: DeliveryPlace(), "Deliver here", area, save = use)
            else Scroll(PaddingValues()) {
                list.forEach { a -> Row(Modifier.press { scope.launch { use(DeliveryPlace(a)) } }.fillMaxWidth().card().padding(14.dp), verticalAlignment = Alignment.CenterVertically) { AddressLabel(a, Modifier.weight(1f)); if (app.place?.addressId == a.id) Icon(Icons.Default.CheckCircle, "Chosen", tint = accent) } }
                SoftButton("Somewhere else", icon = Icons.Outlined.Map) { map = true }
            }
        }
    }
}

@Composable fun AddressLabel(a: Address, modifier: Modifier = Modifier) = Row(modifier, Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
    IconCircle(when (a.label.lowercase()) { "home" -> Icons.Default.Home; "work", "office" -> Icons.Default.Work; else -> Icons.Default.Place })
    Column {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { Text(a.label, fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold); if (a.isDefault) Tag("Default", Teal) }
        Small(listOfNotNull(a.houseApartmentNo, a.addressDetails).joinToString(", "))
    }
}

@Composable fun AddressesScreen() {
    val app = LocalApp.current
    var editing by remember { mutableStateOf<DeliveryPlace?>(null) }
    var removing by remember { mutableStateOf<Address?>(null) }
    val (work, run) = rememberWork()
    val loaded = rememberLoaded(name = "addresses", alwaysAsks = true) { app.api.get<ListAnswer<Address>>("addresses").data }

    Screen("Addresses", "Where we bring your food", bottom = { PrimaryButton("Add new address", icon = Icons.Default.Add) { editing = DeliveryPlace() } }) { padding ->
        Scroll(padding) {
            Problem(work.problem)
            loaded.Show { list -> Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (list.isEmpty()) Empty(Icons.Outlined.Map, "No addresses yet", "Save one to order faster next time.")
                list.forEach { a ->
                    CardColumn {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            AddressLabel(a, Modifier.weight(1f))
                            RoundIcon(Icons.Outlined.Edit, "Edit ${a.label}", size = 38.dp) { editing = DeliveryPlace(a) }
                            RoundIcon(Icons.Outlined.Delete, "Remove ${a.label}", size = 38.dp, tint = Red) { removing = a }
                        }
                        if (!a.isDefault) ChipButton("Make default", Modifier.padding(start = 56.dp), soft = true) { run { app.api.put<AddressAnswer>("addresses/${a.id}", DeliveryPlace(a).full() + ("is_default" to true)); loaded.reload() } }
                    }
                }
            } }
        }
    }
    editing?.let { start ->
        Dialog({ editing = null }, DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
            Column(Modifier.sheet()) {
                PageHeader(if (start.addressId == null) "New address" else "Change address", "Move the map to your place", { editing = null }, close = true)
                AddressForm(start, if (start.addressId == null) "Add address" else "Save changes", null) { place ->
                    val saved = app.saveAddress(place)
                    if (app.place == null || app.place?.addressId == saved.id) app.choose(DeliveryPlace(saved))
                    loaded.reload()
                    editing = null
                }
            }
        }
    }
    removing?.let { a ->
        AlertDialog({ removing = null }, title = { Text("Remove ${a.label}?") }, text = { Text(a.addressDetails) }, dismissButton = { TextButton({ removing = null }) { Text("Keep it") } },
            confirmButton = { TextButton({ removing = null; run { app.api.call("DELETE", "addresses/${a.id}"); if (app.place?.addressId == a.id) app.choose(null); loaded.reload() } }) { Text("Remove", color = Red) } })
    }
}

/** The map with the pin in the middle, and the address under it. */
@Composable fun AddressForm(start: DeliveryPlace, title: String, area: ShopArea?, isShop: Boolean = false, save: suspend (DeliveryPlace) -> Unit) {
    val app = LocalApp.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var place by remember { mutableStateOf(start) }
    var finding by remember { mutableStateOf(false) }
    var lookup by remember { mutableStateOf<Job?>(null) }
    var moveTo by remember { mutableStateOf<Point?>(null) }
    val (work, run) = rememberWork()
    fun settle(p: Point) {
        place = place.copy(latitude = p.latitude, longitude = p.longitude)
        // Asks for the street address once, after the pin stops, because each lookup may cost money.
        lookup?.cancel()
        lookup = scope.launch {
            delay(600)
            finding = true
            app.attempt { app.api.post<MapAddressAnswer>("maps/address", mapOf("latitude" to p.latitude, "longitude" to p.longitude)).address?.let { place = place.copy(details = it) } }
            finding = false
        }
    }
    fun locate() = scope.launch { val here = currentPlace(context); if (here != null) { moveTo = here; settle(here) } else app.notice = "Your location is not available. Move the map to your place instead." }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted -> if (granted.values.any { it }) locate() else app.notice = "Move the map to your place instead." }

    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().height(250.dp)) {
            val center = if (start.latitude != null && start.longitude != null) Point(start.latitude, start.longitude) else area?.let { Point(it.latitude, it.longitude) } ?: Point(33.6844, 73.0479)
            PickerMap(center, if (start.latitude != null) 17.0 else 13.0, area, moveTo, Modifier.fillMaxSize(), ::settle)
            Icon(Icons.Default.Place, null, Modifier.align(Alignment.Center).offset(y = (-23).dp).size(56.dp), accent)
            RoundIcon(Icons.Default.MyLocation, "Use my location", Modifier.align(Alignment.BottomEnd).padding(12.dp), solid = true, size = 48.dp) {
                if (ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED) locate()
                else ask.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
            if (place.latitude == null) Text("Move the map to your place", Modifier.align(Alignment.TopCenter).padding(12.dp).shadow(4.dp, CircleShape).background(Color.White, CircleShape).padding(14.dp, 7.dp), fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        }
        Column(Modifier.weight(1f).scrollable().padding(16.dp), Arrangement.spacedBy(10.dp)) {
            Field(place.details, { place = place.copy(details = it) }, if (finding) "Finding the address…" else "Address", lines = 3, prompt = "Area and road")
            if (!isShop) Field(place.house, { place = place.copy(house = it) }, "House or apartment", Icons.Outlined.Home, prompt = "House 91, floor 2")
            if (!isShop) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Field(place.street, { place = place.copy(street = it) }, "Street", modifier = Modifier.weight(1f), prompt = "Street 5")
                Field(place.postalCode, { place = place.copy(postalCode = it) }, "Postal code", modifier = Modifier.weight(1f), type = KeyboardType.Number, prompt = "44000")
            }
            if (!isShop) SectionTitle("Save as")
            if (!isShop) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { (listOf("Home", "Work", "Other") + place.label).distinct().forEach { l -> ChipButton(l, icon = when (l) { "Home" -> Icons.Default.Home; "Work" -> Icons.Default.Work; else -> Icons.Default.Place }, soft = place.label != l) { place = place.copy(label = l) } } }
        }
        Column(Modifier.fillMaxWidth().shadow(12.dp).background(Color.White).padding(16.dp, 12.dp), Arrangement.spacedBy(8.dp)) {
            Problem(work.problem)
            PrimaryButton(title, busy = work.busy) {
                if (place.latitude == null) work.problem = "Move the map so the pin is on your place."
                else if (place.details.isBlank()) work.problem = "Enter the address."
                else run { save(place) }
            }
        }
    }
}

@SuppressLint("MissingPermission")
suspend fun currentPlace(context: Context): Point? {
    val manager = context.getSystemService(LocationManager::class.java)
    val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER).firstOrNull { runCatching { manager.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
    return withTimeoutOrNull(15_000) {
        suspendCancellableCoroutine { c ->
            val cancel = androidx.core.os.CancellationSignal()
            c.invokeOnCancellation { cancel.cancel() }
            runCatching {
                LocationManagerCompat.getCurrentLocation(manager, provider, cancel, ContextCompat.getMainExecutor(context)) { l -> if (c.isActive) c.resumeWith(Result.success(l?.let { Point(it.latitude, it.longitude) })) }
            }.onFailure { if (c.isActive) c.resumeWith(Result.success(null)) }
        }
    }
}
