package com.backcaps.delicaciasphere.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.StarHalf
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.*

val LocalApp = staticCompositionLocalOf<AppState> { error("No AppState") }
val LocalGo = staticCompositionLocalOf<(Any) -> Unit> { error("No navigation") }
val LocalBack = staticCompositionLocalOf<() -> Unit> { error("No navigation") }

val accent @Composable get() = MaterialTheme.colorScheme.primary
val cardShape = RoundedCornerShape(16.dp)

/** White, with a hairline border and a soft shadow. */
fun Modifier.card(shape: androidx.compose.ui.graphics.Shape = cardShape) = shadow(3.dp, shape, ambientColor = Color(0x330B1437), spotColor = Color(0x330B1437)).background(Color.White, shape).border(0.8.dp, Line, shape).clip(shape)

/** Springy press feedback for cards and round buttons. */
@Composable fun Modifier.press(enabled: Boolean = true, label: String? = null, onClick: () -> Unit): Modifier {
    val source = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(if (pressed) 0.97f else 1f, androidx.compose.animation.core.spring(0.6f, 900f), label = "press")
    return graphicsLayer { scaleX = scale; scaleY = scale }.clickable(source, null, enabled, label, Role.Button, onClick)
}

@Composable fun ScreenTitle(text: String, modifier: Modifier = Modifier) = Text(text, modifier.fillMaxWidth().semantics { heading() }, fontSize = 28.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta)
@Composable fun SectionTitle(text: String, modifier: Modifier = Modifier, note: String? = null) = Column(modifier) {
    Text(text, Modifier.semantics { heading() }, fontSize = 16.sp, lineHeight = 23.sp, fontWeight = FontWeight.SemiBold)
    note?.let { Small(it) }
}
@Composable fun Small(text: String, modifier: Modifier = Modifier, color: Color = Grey, lines: Int = Int.MAX_VALUE, align: TextAlign? = null) =
    Text(text, modifier, fontSize = 12.5.sp, lineHeight = 18.sp, color = color, maxLines = lines, overflow = TextOverflow.Ellipsis, textAlign = align)

/** The wide main button, with the design's large lower corners. */
@Composable fun PrimaryButton(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, busy: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) =
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 54.dp), enabled = enabled && !busy, shape = RoundedCornerShape(14.dp, 14.dp, 26.dp, 26.dp),
        colors = ButtonDefaults.buttonColors(disabledContainerColor = accent.copy(alpha = 0.45f), disabledContentColor = Color.White)) {
        if (busy) CircularProgressIndicator(Modifier.size(20.dp), Color.White, 2.dp) else icon?.let { Icon(it, null, Modifier.size(20.dp)) }
        if (busy || icon != null) Spacer(Modifier.width(8.dp))
        Text(title, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }

/** The pale button for second choices; red for the ones that take something away. */
@Composable fun SoftButton(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, red: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) {
    val color = if (red) Red else accent
    Button(onClick, modifier.fillMaxWidth().heightIn(min = 50.dp), enabled = enabled, shape = RoundedCornerShape(14.dp), colors = ButtonDefaults.buttonColors(color.copy(alpha = 0.10f), color)) {
        icon?.let { Icon(it, null, Modifier.size(20.dp)); Spacer(Modifier.width(8.dp)) }
        Text(title, fontSize = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** The small rounded button used in rows. */
@Composable fun ChipButton(title: String, modifier: Modifier = Modifier, icon: ImageVector? = null, soft: Boolean = false, enabled: Boolean = true, onClick: () -> Unit) =
    Row(modifier.alpha(if (enabled) 1f else 0.5f).heightIn(min = 38.dp).clip(CircleShape).background(if (soft) accent.copy(alpha = 0.10f) else accent).clickable(enabled, role = Role.Button, onClick = onClick).padding(horizontal = 14.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
        val color = if (soft) accent else Color.White
        icon?.let { Icon(it, null, Modifier.size(16.dp), color) }
        Text(title, color = color, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
    }

@Composable fun RoundIcon(icon: ImageVector, description: String, modifier: Modifier = Modifier, solid: Boolean = false, size: Dp = 42.dp, tint: Color = Ink, enabled: Boolean = true, onClick: () -> Unit) =
    Box(modifier.minimumInteractiveComponentSize().size(size).shadow(2.dp, CircleShape, spotColor = Color(0x330B1437)).background(if (solid) accent else Color.White, CircleShape).then(if (solid) Modifier else Modifier.border(0.8.dp, Line, CircleShape)).press(enabled, onClick = onClick), Alignment.Center) {
        Icon(icon, description, Modifier.size(size * 0.46f), if (solid) Color.White else tint)
    }

/** An icon on a pale circle, in rows and cards. */
@Composable fun IconCircle(icon: ImageVector, color: Color = accent, size: Dp = 42.dp) = Icon(icon, null, Modifier.size(size).background(color.copy(alpha = 0.10f), CircleShape).padding(size * 0.26f), color)

@Composable fun InitialAvatar(name: String, size: Dp = 46.dp) = Box(Modifier.size(size).background(accent.copy(alpha = 0.12f), CircleShape), Alignment.Center) {
    Text(name.split(' ').filter(String::isNotEmpty).take(2).joinToString("") { it.take(1).uppercase() }, color = accent, fontSize = (size.value * 0.34f).sp, fontWeight = FontWeight.SemiBold)
}

/** The grey track with a white pill on the chosen option. */
@Composable fun <T> PillPicker(options: List<Pair<T, String>>, selected: T, modifier: Modifier = Modifier, onSelect: (T) -> Unit) =
    Row(modifier.fillMaxWidth().clip(CircleShape).background(Fill).padding(3.dp)) {
        options.forEach { (value, label) ->
            val on = value == selected
            Box(Modifier.weight(1f).heightIn(min = 42.dp).then(if (on) Modifier.shadow(2.dp, CircleShape) else Modifier).clip(CircleShape)
                .background(animateColorAsState(if (on) Color.White else Color.Transparent, label = "pill").value)
                .selectable(on, role = Role.Tab) { onSelect(value) }.padding(horizontal = 4.dp), Alignment.Center) {
                Text(label, fontSize = 13.sp, color = if (on) accent else Grey, fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }

@Composable fun Money(amount: String, size: Int = 15) = Text(Show.money(amount), fontSize = size.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)

@Composable fun Stepper(quantity: Int, busy: Boolean = false, minimum: Int = 1, onChange: (Int) -> Unit) =
    Row(Modifier.alpha(if (busy) 0.5f else 1f).background(accent.copy(alpha = 0.09f), CircleShape).padding(3.dp), verticalAlignment = Alignment.CenterVertically) {
        @Composable fun button(icon: ImageVector, label: String, on: Boolean, change: Int) = Box(Modifier.alpha(if (on) 1f else 0.4f).size(34.dp).background(Color.White, CircleShape).clip(CircleShape).clickable(on && !busy, role = Role.Button) { onChange(quantity + change) }, Alignment.Center) { Icon(icon, label, Modifier.size(17.dp), accent) }
        button(Icons.Default.Remove, "Less", quantity > minimum, -1)
        Text("$quantity", Modifier.widthIn(min = 28.dp), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        button(Icons.Default.Add, "More", quantity < 50, 1)
    }

@Composable fun Doodle(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) = Box(modifier.background(Canvas)) {
    Image(painterResource(R.drawable.doodle), null, Modifier.matchParentSize(), contentScale = ContentScale.Crop)
    content()
}

@Composable fun Field(
    value: String, onChange: (String) -> Unit, label: String, icon: ImageVector? = null, modifier: Modifier = Modifier, type: KeyboardType = KeyboardType.Text,
    prefix: String? = null, lines: Int = 1, prompt: String = "", onDone: (() -> Unit)? = null,
) = Column(modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp)) {
    var visible by rememberSaveable { mutableStateOf(false) }
    val secret = type == KeyboardType.Password
    Text(label, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    OutlinedTextField(value, onChange, Modifier.fillMaxWidth().semantics { contentDescription = label }, placeholder = { Text(prompt, color = Grey.copy(alpha = 0.7f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }, shape = RoundedCornerShape(12.dp),
        textStyle = MaterialTheme.typography.bodyLarge, leadingIcon = icon?.let { { Icon(it, null, Modifier.size(20.dp)) } }, prefix = prefix?.let { { Text("$it  ", color = Grey) } },
        trailingIcon = if (secret) ({ IconButton({ visible = !visible }) { Icon(if (visible) Icons.Default.Visibility else Icons.Default.VisibilityOff, if (visible) "Hide password" else "Show password") } }) else null,
        visualTransformation = if (secret && !visible) PasswordVisualTransformation() else VisualTransformation.None,
        singleLine = lines == 1, minLines = if (lines > 1) 2 else 1, maxLines = lines, keyboardOptions = KeyboardOptions(keyboardType = type),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onDone = { onDone?.invoke(); defaultKeyboardAction(androidx.compose.ui.text.input.ImeAction.Done) }),
        colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White, unfocusedBorderColor = Line, unfocusedLeadingIconColor = Grey, focusedLeadingIconColor = accent, unfocusedTrailingIconColor = Grey))
}

/** A switch that also looks usable while it is off. */
@Composable fun Toggle(on: Boolean, onChange: (Boolean) -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) =
    Switch(on, onChange, modifier, enabled = enabled, colors = SwitchDefaults.colors(uncheckedThumbColor = Color.White, uncheckedTrackColor = Grey.copy(alpha = 0.55f), uncheckedBorderColor = Color.Transparent, disabledUncheckedThumbColor = Color.White, disabledUncheckedTrackColor = Grey.copy(alpha = 0.18f), disabledUncheckedBorderColor = Color.Transparent))

@Composable fun Problem(text: String?) { if (text != null) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) { Icon(Icons.Default.Error, null, Modifier.size(17.dp), Red); Small(text, color = Red) } }

/** The stars of a shop. A shop nobody rated yet says so instead of showing a star. */
@Composable fun Rating(rating: String?, count: Int) = if (rating != null && count > 0) Row(verticalAlignment = Alignment.CenterVertically) {
    Icon(Icons.Default.Star, null, Modifier.size(16.dp), Yellow)
    Text(" $rating", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
    Small(" ($count)")
} else Tag("New", Teal)

@Composable fun Stars(rating: Double, size: Dp = 16.dp) = Row(Modifier.semantics { contentDescription = "$rating of 5 stars" }) {
    (1..5).forEach { Icon(if (rating >= it) Icons.Default.Star else if (rating >= it - 0.5) Icons.AutoMirrored.Outlined.StarHalf else Icons.Default.StarBorder, null, Modifier.size(size), Yellow) }
}

@Composable fun Tag(text: String, color: Color) = Text(text, Modifier.background(color.copy(alpha = 0.11f), CircleShape).padding(horizontal = 9.dp, vertical = 4.dp), color, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false)
@Composable fun OpenTag(open: Boolean) = Row(Modifier.background(Color.White, CircleShape).padding(horizontal = 10.dp, vertical = 5.dp), Arrangement.spacedBy(5.dp), Alignment.CenterVertically) {
    val color = if (open) Green else Red
    Box(Modifier.size(6.dp).background(color, CircleShape))
    Text(if (open) "Open now" else "Closed", color = color, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.SemiBold)
}
@Composable fun CountBadge(count: Int, modifier: Modifier = Modifier) { if (count > 0) Text(if (count > 99) "99+" else "$count", modifier.bounceOn(count).background(Color.White, CircleShape).padding(1.5.dp).background(Red, CircleShape).defaultMinSize(17.dp).padding(horizontal = 4.dp), Color.White, fontSize = 10.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center) }

/** Soft rings around a symbol, a line on what is missing, and what to do about it. */
@Composable fun Empty(icon: ImageVector, title: String, text: String, action: Pair<String, () -> Unit>? = null) =
    Column(Modifier.fillMaxWidth().padding(vertical = 36.dp, horizontal = 24.dp), Arrangement.spacedBy(6.dp), Alignment.CenterHorizontally) {
        Box(Modifier.size(116.dp).background(accent.copy(alpha = 0.06f), CircleShape), Alignment.Center) { Box(Modifier.size(82.dp).background(accent.copy(alpha = 0.10f), CircleShape), Alignment.Center) { }; motionFor(icon)?.let { Motion(it, Modifier.size(104.dp)) } ?: Icon(icon, null, Modifier.size(32.dp), accent) }
        Text(title, Modifier.padding(top = 8.dp), fontSize = 18.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
        Text(text, color = Grey, fontSize = 14.sp, textAlign = TextAlign.Center)
        action?.let { (label, run) -> ChipButton(label, Modifier.padding(top = 8.dp), onClick = run) }
    }

@Composable fun SignInPrompt(text: String) { val app = LocalApp.current; Empty(Icons.Default.Person, "Sign in to continue", text, "Login or Signup" to { app.phase = Phase.Welcome }) }
@Composable fun Spinner() = Box(Modifier.fillMaxWidth().padding(24.dp), Alignment.Center) { CircularProgressIndicator() }
/** Grey shapes in place of what is loading. */
@Composable fun Skeleton(rows: Int = 4) {
    val glow by androidx.compose.animation.core.rememberInfiniteTransition(label = "glow").animateFloat(0.5f, 1f, androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(800), androidx.compose.animation.core.RepeatMode.Reverse), label = "glow")
    Column(Modifier.alpha(glow).semantics { contentDescription = "Loading" }, Arrangement.spacedBy(14.dp)) {
        repeat(rows) {
            Row(Modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(14.dp), Alignment.CenterVertically) {
                Box(Modifier.size(62.dp).background(Fill, CircleShape))
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { Box(Modifier.fillMaxWidth(0.8f).height(13.dp).background(Fill, CircleShape)); Box(Modifier.fillMaxWidth(0.5f).height(11.dp).background(Fill, CircleShape)) }
            }
        }
    }
}

/** Something loaded from the API, with its problem and a way to load it again. */
class Loaded<T>(private val load: suspend () -> T, private val keep: (T) -> Unit = {}) {
    var value by mutableStateOf<T?>(null)
    var problem by mutableStateOf<String?>(null)
    /** Takes an answer that came with a change. */
    fun set(new: T) { value = new; problem = null; keep(new) }
    suspend fun reload() { try { set(load()) } catch (e: ApiException) { problem = e.message } }
}
/**
 * With a [name] the answer is kept, so the page opens with it next time, unless it no longer [holds].
 * It is asked for again, without grey shapes, when [keys] changed, when it is no longer fresh, or always for what changes by itself.
 */
@Suppress("UNCHECKED_CAST")
@Composable fun <T> rememberLoaded(vararg keys: Any?, name: String? = null, alwaysAsks: Boolean = false, holds: (T) -> Boolean = { true }, load: suspend () -> T): Loaded<T> {
    val app = LocalApp.current
    val now by rememberUpdatedState(keys.toList())
    val loaded = remember {
        val visit = app.visit
        Loaded(load) { if (name != null && it != null) app.keep(name, it, visit, now) }.apply { value = name?.let { app.kept[it]?.value as T? }?.takeIf(holds) }
    }
    LaunchedEffect(*keys) {
        val kept = name?.let { app.kept[it] }
        if (loaded.value != null && kept != null && !alwaysAsks && kept.isFresh && kept.keys == keys.toList()) return@LaunchedEffect
        loaded.reload()
    }
    return loaded
}
/** The pages of a list, kept as they are while the customer looks at something else. */
@Suppress("UNCHECKED_CAST")
@Composable fun <T> rememberPages(name: String, alwaysAsks: Boolean = false, make: () -> Pages<T>): Pages<T> {
    val app = LocalApp.current
    val pages = remember(name) { app.kept[name]?.value as Pages<T>? ?: make() }
    LaunchedEffect(pages) {
        if (pages.items != null && !alwaysAsks && app.kept[name]?.isFresh == true) return@LaunchedEffect
        val visit = app.visit
        pages.refresh()
        if (pages.items != null && pages.problem == null) app.keep(name, pages, visit)
    }
    return pages
}
@Composable fun <T> Loaded<T>.Show(content: @Composable (T) -> Unit) {
    val scope = rememberCoroutineScope()
    val v = value
    if (v != null) content(v) else problem?.let { Empty(Icons.Outlined.WifiOff, "That did not load", it, "Try again" to { scope.launchIn { problem = null; reload() } }) } ?: Skeleton()
}

/** Collects pages of a list as the customer scrolls. */
class Pages<T>(private val id: (T) -> Any, private val fetch: suspend (Int) -> PagedAnswer<T>) {
    var items by mutableStateOf<List<T>?>(null)
    var next by mutableStateOf<Int?>(1)
    var problem by mutableStateOf<String?>(null)
    private var loading = false
    /** Asks for the first page again, and keeps what the customer already scrolled to. */
    suspend fun refresh() {
        val old = items ?: run { next = 1; loading = false; more(); return }
        loading = true
        try {
            val answer = fetch(1)
            items = (answer.data + if (old.size > answer.data.size) old else emptyList()).distinctBy(id)
            if (old.size <= answer.data.size) next = if (answer.meta.lastPage > 1) 2 else null
            problem = null
        } catch (_: ApiException) { /* The old list stays. */ } finally { loading = false }
    }
    suspend fun more() {
        val page = next ?: return
        if (loading) return
        loading = true
        try {
            val answer = fetch(page)
            items = ((if (page == 1) emptyList() else items.orEmpty()) + answer.data).distinctBy(id)
            next = if (answer.meta.currentPage < answer.meta.lastPage) page + 1 else null
            problem = null
        } catch (e: ApiException) { problem = e.message } finally { loading = false }
    }
}
fun <T> LazyListScope.pageEnd(pages: Pages<T>) = item(key = "end-${pages.items?.size}") {
    if (pages.problem != null) { val scope = rememberCoroutineScope(); Empty(Icons.Outlined.WifiOff, "That did not load", pages.problem!!, "Try again" to { scope.launchIn { pages.more() } }) }
    else if (pages.next != null) { Spinner(); LaunchedEffect(pages.items?.size) { if (pages.items != null) pages.more() } }
}

/** Every pushed page: a round back button, the title, one line of context, and a white bar for the main action. */
@Composable fun Screen(title: String = "", subtitle: String? = null, trailing: @Composable () -> Unit = {}, bottom: (@Composable ColumnScope.() -> Unit)? = null, floating: @Composable () -> Unit = {}, content: @Composable (PaddingValues) -> Unit) = Scaffold(
    topBar = {
        val back = LocalBack.current
        PageHeader(title, subtitle, back, trailing = trailing)
    },
    bottomBar = {
        if (bottom != null) Box(Modifier.fillMaxWidth().shadow(12.dp).background(Color.White).navigationBarsPadding().imePadding(), Alignment.Center) { Column(Modifier.widthIn(max = 640.dp).padding(16.dp, 12.dp), Arrangement.spacedBy(10.dp), content = bottom) }
        else Box(Modifier.fillMaxWidth().navigationBarsPadding(), Alignment.Center) { Box(Modifier.widthIn(max = 640.dp)) { floating() } }
    }, containerColor = Canvas, content = content)

@Composable fun PageHeader(title: String, subtitle: String?, onBack: () -> Unit, modifier: Modifier = Modifier, close: Boolean = false, trailing: @Composable () -> Unit = {}) =
    Row(modifier.fillMaxWidth().background(Canvas).statusBarsPadding().padding(10.dp, 6.dp), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
        RoundIcon(if (close) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack, if (close) "Close" else "Back", onClick = onBack)
        Column(Modifier.weight(1f)) {
            Text(title, Modifier.semantics { heading() }, fontSize = 20.sp, lineHeight = 26.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta, maxLines = 1, overflow = TextOverflow.Ellipsis)
            subtitle?.let { Small(it, lines = 1) }
        }
        trailing()
    }

@Composable fun Scroll(padding: PaddingValues, width: Dp = 640.dp, content: @Composable ColumnScope.() -> Unit) =
    Box(Modifier.fillMaxSize().padding(padding), Alignment.TopCenter) {
        Column(Modifier.widthIn(max = width).fillMaxWidth().scrollable().padding(16.dp, 6.dp, 16.dp, 16.dp), Arrangement.spacedBy(14.dp), content = content)
    }
@Composable fun CardColumn(modifier: Modifier = Modifier, space: Dp = 10.dp, content: @Composable ColumnScope.() -> Unit) = Column(modifier.fillMaxWidth().card().padding(14.dp), Arrangement.spacedBy(space), content = content)

@Composable fun ShopCardView(shop: ShopCard, modifier: Modifier = Modifier) {
    val go = LocalGo.current
    Column(modifier.press { go(ShopRoute(shop.slug)) }.card()) {
        Box {
            RemoteImage(shop.coverUrl, Modifier.fillMaxWidth().height(128.dp), 800, shop.name, grey = !shop.isOpen)
            Box(Modifier.padding(10.dp)) { OpenTag(shop.isOpen) }
            RemoteImage(shop.logoUrl, Modifier.padding(start = 14.dp, top = 104.dp).size(48.dp).border(3.dp, Color.White, RoundedCornerShape(12.dp)).clip(RoundedCornerShape(12.dp)), name = shop.name)
        }
        Column(Modifier.padding(14.dp, 6.dp, 14.dp, 14.dp), Arrangement.spacedBy(3.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(shop.name, Modifier.weight(1f), fontSize = 15.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Rating(shop.rating, shop.reviewCount)
            }
            Small(shop.address.orEmpty(), lines = 1)
            if (shop.distanceKm != null || shop.isTooFar || shop.fromPrice != null) Row(Modifier.padding(top = 3.dp), Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
                Show.distance(shop.distanceKm)?.let { Fact(Icons.Default.NearMe, it) }
                if (shop.isTooFar) Tag(if (shop.takesPickup) "Pickup only" else "Too far", Orange)
                shop.fromPrice?.let { Fact(Icons.Default.LocalOffer, "From ${Show.money(it)}") }
            }
        }
    }
}

/** The design's dish card: a round photo rising out of a box. The heart has the corner beside the photo to itself. */
@Composable fun DishCardView(dish: DishCard, modifier: Modifier = Modifier) {
    val go = LocalGo.current
    Box(modifier) {
        Box(Modifier.press { go(DishRoute(dish.shop.slug, dish.id)) }.semantics(mergeDescendants = true) {}) {
            Column(Modifier.padding(top = 46.dp).fillMaxWidth().card().padding(start = 12.dp, end = 12.dp, top = 62.dp, bottom = 12.dp), Arrangement.spacedBy(2.dp), Alignment.CenterHorizontally) {
                Box(Modifier.heightIn(min = 42.dp), Alignment.Center) { Text(dish.title, fontSize = 14.5.sp, lineHeight = 20.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis) }
                Small(dish.shop.name, lines = 1)
                Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), Arrangement.SpaceBetween, Alignment.Bottom) {
                    Column { if (dish.hasSizes) Text("From", color = Grey, fontSize = 10.sp, lineHeight = 12.sp); Money(dish.price) }
                    dish.preparationTimeMins?.let { Fact(Icons.Outlined.Schedule, "$it min") }
                }
            }
            DishPhoto(dish.imageUrl, dish.title, 104.dp, Modifier.align(Alignment.TopCenter))
        }
        Heart(dish.id, Modifier.align(Alignment.TopEnd).offset(x = 6.dp, y = (-6).dp), 32.dp)
    }
}

@Composable fun Heart(id: Int, modifier: Modifier = Modifier, size: Dp = 42.dp) {
    val app = LocalApp.current
    val on = id in app.favoriteIds
    RoundIcon(if (on) Icons.Default.Favorite else Icons.Default.FavoriteBorder, if (on) "Remove from favorites" else "Add to favorites", modifier.bounceOn(on), size = size, tint = if (on) Red else Grey) { app.toggleFavorite(id) }
}

@Composable fun DishGrid(dishes: List<DishCard>) = BoxWithConstraints {
    val columns = (maxWidth / 170.dp).toInt().coerceAtLeast(2)
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        dishes.chunked(columns).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                row.forEach { DishCardView(it, Modifier.weight(1f)) }
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

/** An ingredient or topping: its drawing on a tile, ticked when chosen or crossed when left out. */
@Composable fun OptionTile(title: String, subtitle: String? = null, selected: Boolean = false, crossed: Boolean = false, onClick: () -> Unit) =
    Column(Modifier.width(80.dp).clip(RoundedCornerShape(16.dp)).selectable(selected, onClick = onClick).padding(vertical = 6.dp).semantics { if (crossed) contentDescription = "$title, left out" }, Arrangement.spacedBy(4.dp), Alignment.CenterHorizontally) {
        Box {
            val shape = RoundedCornerShape(16.dp)
            Image(painterResource(Art.food(title)), null, Modifier.size(66.dp).background(if (selected) accent.copy(alpha = 0.14f) else TileColor, shape)
                .border(1.8.dp, if (selected) accent else if (crossed) Red.copy(alpha = 0.6f) else Color.Transparent, shape).padding(9.dp).alpha(if (crossed) 0.3f else 1f))
            if (selected || crossed) Icon(if (crossed) Icons.Default.Close else Icons.Default.Check, null, Modifier.align(Alignment.TopEnd).offset(6.dp, (-6).dp).size(20.dp).background(Color.White, CircleShape).padding(2.dp).background(if (crossed) Red else accent, CircleShape).padding(2.dp), Color.White)
        }
        Text(title, fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium, color = if (crossed) Grey else Ink, textAlign = TextAlign.Center, maxLines = 2, overflow = TextOverflow.Ellipsis, textDecoration = if (crossed) TextDecoration.LineThrough else null)
        subtitle?.let { Text(it, fontSize = 10.5.sp, lineHeight = 13.sp, color = Green, fontWeight = FontWeight.Medium) }
    }

/** An icon with a word or two: time, distance, delivery. */
@Composable fun Fact(icon: ImageVector, text: String, color: Color = Grey) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
    Icon(icon, null, Modifier.size(15.dp), color); Text(text, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, color = Grey, maxLines = 1, overflow = TextOverflow.Ellipsis)
}

@Composable fun BillRow(title: String, amount: String, minus: Boolean = false, total: Boolean = false, taken: Boolean = false) = Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Text(title, fontSize = if (total) 15.5.sp else 14.sp, fontWeight = if (total) FontWeight.SemiBold else FontWeight.Normal, color = if (minus) Green else if (total) Ink else Grey)
    if (total) Money(amount, 18) else Text((if (minus || taken) "– " else "") + Show.money(amount), fontSize = 14.sp, fontWeight = FontWeight.Medium, color = if (minus) Green else Ink)
}
