package com.backcaps.delicaciasphere.core

import android.app.Application
import android.os.Build
import com.backcaps.delicaciasphere.BuildConfig
import android.os.SystemClock
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class Phase { Splash, Welcome, Waiting, Main }

/** A bucket holds one shop. This waits for the customer to say whether to start a new one. */
class PendingAdd(val message: String, val path: String, val body: Map<String, Any?>, val done: () -> Unit)

/** An answer kept while the app runs, so a page that was open before shows at once. */
class Kept(val value: Any, val keys: List<Any?> = emptyList()) {
    private val at = SystemClock.elapsedRealtime()
    val isFresh get() = SystemClock.elapsedRealtime() - at < 120_000
}

/** What the customer typed at checkout, until the order is placed. */
class CheckoutDraft {
    var name by mutableStateOf("")
    var phone by mutableStateOf("")
    var table by mutableStateOf("")
    var note by mutableStateOf("")
    var savesAddress by mutableStateOf(true)
}

class AppState(app: Application, val api: Api, val isPartner: Boolean = BuildConfig.IS_PARTNER) : AndroidViewModel(app) {
    constructor(app: Application) : this(app, Api())

    private val store = Store(app)
    val live = LiveUpdates(api, viewModelScope)
    private val alerts = Alerts(app)
    private val push = Push(app)

    var phase by mutableStateOf(Phase.Splash)
    var config by mutableStateOf<AppConfig?>(null); private set
    var user by mutableStateOf<AccountUser?>(null)
    var needsEmailVerification by mutableStateOf(false); private set
    var bucket by mutableStateOf<Bucket?>(null)
    var favoriteIds by mutableStateOf(emptySet<Int>())
    var unread by mutableStateOf(UnreadCounts())
    var notice by mutableStateOf<String?>(null)
    /** A screen to open from outside, such as an order from a notification. */
    var opening by mutableStateOf<Any?>(null)
    var pendingAdd by mutableStateOf<PendingAdd?>(null)
    var startProblem by mutableStateOf<String?>(null); private set
    /** Goes up when what is on the screens may have changed: sign-in, sign-out, new place. */
    var reloadKey by mutableIntStateOf(0); private set
    var place by mutableStateOf<DeliveryPlace?>(null); private set
    /** False while an admin has not approved this shop or driver yet. */
    var isApproved by mutableStateOf(true); private set

    /** Answers by name. Emptied at sign-out. */
    val kept = mutableMapOf<String, Kept>()
    /** Goes up at sign-in and sign-out, so an answer for one customer is never kept for the next. */
    var visit = 0; private set
    var draft by mutableStateOf(CheckoutDraft()); private set

    fun keep(name: String, value: Any, visit: Int, keys: List<Any?> = emptyList()) { if (visit == this.visit) kept[name] = Kept(value, keys) }
    private fun forgetPages() { visit++; kept.clear(); draft = CheckoutDraft() }

    val isSignedIn get() = user != null

    init {
        api.token = store.secret("token") ?: api.token
        api.guestToken = store.secret("guest") ?: api.guestToken
        keepPlace(store["place"]?.let { runCatching { api.json.decodeFromString<DeliveryPlace>(it) }.getOrNull() })
        api.onSignedOut = { viewModelScope.launch { forgetUser(); phase = Phase.Welcome; notice = "Please sign in again." } }
        start()
    }

    private fun keepPlace(new: DeliveryPlace?) {
        place = new
        api.place = new
        store["place"] = new?.let { api.json.encodeToString(DeliveryPlace.serializer(), it) }
    }

    fun start() = viewModelScope.launch {
        startProblem = null
        try {
            val pause = async { delay(1_000) }
            config = api.get("app-config")
            if (!isPartner) ensureGuest()
            if (api.token != null) {
                try {
                    val me = api.get<MeAnswer>("auth/me")
                    if (!accepts(me.user)) { turnAway(); return@launch }
                    isApproved = me.isApproved
                    enter(me.user, me.needsEmailVerification)
                } catch (e: ApiException) { if (e.status == 401) return@launch else throw e }
            }
            pause.await()
            phase = if (isSignedIn && !isApproved) Phase.Waiting else if (isSignedIn || !isPartner && store["is_guest"] != null) Phase.Main else Phase.Welcome
            refreshBucket()
        } catch (e: ApiException) { startProblem = e.message }
    }

    /** One guest code per phone. It stays after login and logout. */
    private suspend fun ensureGuest() {
        if (api.guestToken != null) return
        val token = api.post<GuestAnswer>("guest").guestToken
        api.guestToken = token
        store.setSecret("guest", token)
    }

    suspend fun login(login: String, password: String) = signIn("auth/login", mapOf("login" to login, "password" to password))
    suspend fun register(name: String, email: String, phone: String, password: String) =
        signIn("auth/register", mapOf("full_name" to name, "email" to email, "phone_number" to phone, "password" to password, "terms" to true))

    private suspend fun signIn(path: String, body: Map<String, Any?>) {
        if (!isPartner) attempt { ensureGuest() }
        val answer = api.post<AuthToken>(path, body + ("device_name" to "${Build.MANUFACTURER} ${Build.MODEL}"))
        api.token = answer.token
        if (!accepts(answer.user)) { turnAway(); return }
        if (isPartner) isApproved = api.get<MeAnswer>("auth/me").isApproved
        store.setSecret("token", answer.token)
        if (place?.addressId != null) keepPlace(null)
        forgetPages()
        enter(answer.user, false)
        phase = if (isApproved) Phase.Main else Phase.Waiting
        reloadKey++
        attempt { needsEmailVerification = api.get<MeAnswer>("auth/me").needsEmailVerification }
        refreshBucket()
    }

    /** Shops and drivers have their own app. */
    private fun accepts(user: AccountUser) = if (isPartner) user.role == "vendor" || user.role == "driver" else user.role == "customer"

    /** A shop or driver who wants to join. An admin decides, and until then the app waits. */
    suspend fun applyAs(kind: String, body: Map<String, Any?>) = signIn("applications/$kind", body + ("terms" to true))

    suspend fun checkApproval() { if (api.get<MeAnswer>("auth/me").isApproved) { isApproved = true; phase = Phase.Main; reloadKey++ } }

    private suspend fun turnAway() {
        attempt { api.call("POST", "auth/logout") }
        forgetUser()
        phase = Phase.Welcome
        notice = if (isPartner) "This app is for shops and drivers. Please order in the Delicacia Sphere app." else "Please use the Partner app"
    }

    fun continueAsGuest() {
        store["is_guest"] = "1"
        phase = Phase.Main
        viewModelScope.launch { refreshBucket() }
    }

    fun logout() = viewModelScope.launch {
        attempt { api.call("POST", "auth/logout") }
        forgetUser()
        phase = Phase.Welcome
    }

    suspend fun deleteAccount(password: String) {
        api.call("DELETE", "account", mapOf("current_password" to password))
        forgetUser()
        phase = Phase.Welcome
    }

    private fun enter(user: AccountUser, needsVerification: Boolean) {
        this.user = user
        needsEmailVerification = needsVerification
        live.start(config?.live)
        viewModelScope.launch {
            if (!isPartner) attempt {
                val list = api.get<ListAnswer<Address>>("addresses").data
                val here = place
                if (here == null) (list.find { it.isDefault } ?: list.firstOrNull())?.let { choose(DeliveryPlace(it)) }
                // Chosen before signing in: it becomes the first saved address.
                else if (here.addressId == null && here.latitude != null && list.isEmpty()) choose(DeliveryPlace(saveAddress(here)))
            }
            refreshUnread()
            checkAlerts()
        }
        if (api.demo == null) {
            alerts.watchInBackground()
            if (config?.push?.isOn == true) viewModelScope.launch { push.register(api) }
        }
    }

    /** Shows what is new as phone notifications. */
    suspend fun checkAlerts() { if (api.demo == null) alerts.check(api) }

    private fun forgetUser() {
        live.stop()
        api.token = null
        if (api.demo == null) { alerts.forget(); viewModelScope.launch { push.forget(api) } }
        store.setSecret("token", null)
        store["is_guest"] = null
        forgetPages()
        user = null
        isApproved = true
        needsEmailVerification = false
        bucket = null
        favoriteIds = emptySet()
        unread = UnreadCounts()
        keepPlace(null)
        reloadKey++
    }

    @Suppress("UNCHECKED_CAST")
    suspend fun saveAddress(place: DeliveryPlace): Address {
        val saved = (if (place.addressId != null) api.put<AddressAnswer>("addresses/${place.addressId}", place.full()) else api.post("addresses", place.full())).address
        (kept["addresses"]?.value as List<Address>?)?.let { list -> keep("addresses", if (list.any { it.id == saved.id }) list.map { if (it.id == saved.id) saved else it } else list + saved, visit) }
        return saved
    }

    /** True once per phone, when the app first opens. */
    fun shouldAskForAlerts(): Boolean {
        if (api.demo != null || Build.VERSION.SDK_INT < 33 || store["asked_alerts"] != null) return false
        store["asked_alerts"] = "1"
        return true
    }

    suspend fun choose(new: DeliveryPlace?) { keepPlace(new); reloadKey++; refreshBucket() }
    suspend fun refreshBucket() { if (!isPartner) attempt { bucket = api.get<BucketAnswer>("bucket").bucket } }
    suspend fun refreshUnread() { if (isSignedIn) attempt { unread = api.get("unread-counts") } }

    /** Adds a dish or drink. When the bucket has another shop's items, asks first. */
    suspend fun add(path: String, body: Map<String, Any?>, done: () -> Unit = {}) {
        try {
            bucket = api.post<BucketAnswer>(path, body).bucket
            done()
        } catch (e: ApiException) {
            if (e.isDifferentShop) pendingAdd = PendingAdd(e.message.orEmpty(), path, body, done) else show(e)
        }
    }

    /**
     * Finds what was ordered on the shop's menu of today and puts it in the bucket with the same choices.
     * A dish the shop no longer offers like that is left out, and the customer is told.
     */
    suspend fun reorder(number: String, done: () -> Unit) {
        try {
            val old = api.get<OrderAnswer>("orders/$number").order
            val slug = old.shop?.slug ?: run { notice = "This shop is no longer here."; return }
            val menu = api.get<ShopAnswer>("shops/$slug")
            val adds = old.items.map { it.title to Reorder.find(it, menu) }
            addAgain(adds.mapNotNull { it.second }, adds.filter { it.second == null }.map { it.first }, false, done)
        } catch (e: ApiException) { show(e) }
    }

    private suspend fun addAgain(adds: List<Reorder.Add>, left: List<String>, begun: Boolean, done: () -> Unit) {
        val missing = left.toMutableList()
        var hasAdded = begun
        adds.forEachIndexed { index, add ->
            try {
                bucket = api.post<BucketAnswer>(add.path, add.body).bucket
                hasAdded = true
            } catch (e: ApiException) {
                if (e.isDifferentShop) {
                    pendingAdd = PendingAdd(e.message.orEmpty(), add.path, add.body) { viewModelScope.launch { addAgain(adds.drop(index + 1), missing, true, done) } }
                    return
                }
                if (e.status != 404 && e.status != 422) { show(e); return }
                missing += add.title
            }
        }
        if (hasAdded) done()
        if (missing.isNotEmpty()) notice = (if (hasAdded) "Not added, because the shop does not offer it like that now: " else "The shop does not offer this now: ") + missing.joinToString(", ")
    }

    suspend fun changeBucket(work: suspend (Api) -> BucketAnswer) {
        try { bucket = work(api).bucket } catch (e: ApiException) { show(e); refreshBucket() }
    }

    fun toggleFavorite(id: Int) {
        if (!isSignedIn) { notice = "Sign in to keep your favorite dishes."; return }
        val was = id in favoriteIds
        favoriteIds = if (was) favoriteIds - id else favoriteIds + id
        viewModelScope.launch {
            try { api.call(if (was) "DELETE" else "POST", "favorites/$id") } catch (e: ApiException) {
                favoriteIds = if (was) favoriteIds + id else favoriteIds - id
                show(e)
            }
        }
    }

    fun show(e: ApiException) { if (e.status != 401) notice = e.message }

    /** For work that may quietly fail. */
    suspend fun attempt(work: suspend () -> Unit) { try { work() } catch (e: CancellationException) { throw e } catch (_: ApiException) {} }
}
