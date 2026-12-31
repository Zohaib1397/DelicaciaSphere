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

@Composable fun ShopsScreen(categoryId: Int?, name: String) {
    val app = LocalApp.current
    var openOnly by rememberSaveable { mutableStateOf(false) }
    var sort by rememberSaveable { mutableStateOf("popular") }
    val open = if (openOnly) "1" else "0"
    val order = sort
    val pages = rememberPages("shops/$categoryId/$open/$order/${app.reloadKey}") {
        Pages<ShopCard>({ it.id }) { page ->
            if (categoryId != null) app.api.get("categories/$categoryId/shops", mapOf("page" to "$page"))
            else app.api.get("shops", mapOf("page" to "$page", "open" to open, "sort" to order))
        }
    }
    Screen(name, if (categoryId == null) "Everything that delivers or serves near you" else "Shops that sell it") { padding ->
        LazyVerticalGrid(GridCells.Adaptive(300.dp), Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            if (categoryId == null) item(span = { GridItemSpan(maxLineSpan) }) {
                Row(Modifier.horizontalScroll(rememberScrollState()), Arrangement.spacedBy(8.dp)) {
                    ChipButton("Open now", icon = if (openOnly) Icons.Default.Check else null, soft = !openOnly) { openOnly = !openOnly }
                    VerticalDivider(Modifier.height(38.dp).padding(vertical = 8.dp))
                    (listOf("popular" to "Popular", "name" to "A to Z") + if (app.place?.latitude != null) listOf("nearest" to "Nearest") else emptyList())
                        .forEach { (value, label) -> ChipButton(label, soft = sort != value) { sort = value } }
                }
            }
            pages.items?.let { shops ->
                items(shops.size, key = { shops[it].id }) { ShopCardView(shops[it]) }
                if (shops.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) { Empty(Icons.Outlined.Storefront, "No shops here yet", "Try another category or turn off the filter.") }
            }
            item(key = "end-${pages.items?.size}", span = { GridItemSpan(maxLineSpan) }) {
                val scope = rememberCoroutineScope()
                if (pages.problem != null) Empty(Icons.Outlined.WifiOff, "That did not load", pages.problem!!, "Try again" to { scope.launchIn { pages.more() } })
                else if (pages.next != null) { if (pages.items == null) Skeleton() else Spinner(); LaunchedEffect(pages.items?.size) { if (pages.items != null) pages.more() } }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable fun SearchScreen() {
    val app = LocalApp.current
    val scope = rememberCoroutineScope()
    var text by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf(app.kept["search/${text.trim()}"]?.value as SearchResults?) }
    @Suppress("UNCHECKED_CAST")
    var recent by remember { mutableStateOf(app.kept["recent"]?.value as List<String>? ?: emptyList()) }
    var dishes by remember { mutableStateOf((app.kept["home"]?.value as HomeAnswer?)?.dishes.orEmpty().take(6)) }
    var problem by remember { mutableStateOf<String?>(null) }
    val query = text.trim()

    suspend fun loadRecent() { if (app.isSignedIn) app.attempt { val visit = app.visit; recent = app.api.get<ListAnswer<String>>("search/recent").data.also { app.keep("recent", it, visit) } } }
    suspend fun search(path: String) {
        val visit = app.visit
        try { results = app.api.get<SearchResults>(path, mapOf("q" to query)).also { app.favoriteIds += it.favoriteIds; app.keep("search/$query", it, visit) }; problem = null } catch (e: ApiException) { problem = e.message }
    }
    LaunchedEffect(Unit) { loadRecent(); if (dishes.isEmpty()) app.attempt { dishes = app.api.get<HomeAnswer>("home").dishes.take(6) } }
    LaunchedEffect(query) { 
        val kept = app.kept["search/$query"]
        if (query.length < 2) results = null
        else if (kept?.isFresh == true) results = kept.value as SearchResults
        else { delay(350); search("search/live") }
     }

    Screen("Search") { padding ->
        Scroll(padding, 840.dp) {
            OutlinedTextField(text, { text = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search dishes and shops", color = Grey) }, singleLine = true, shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(unfocusedContainerColor = Color.White, focusedContainerColor = Color.White, unfocusedBorderColor = Line, unfocusedLeadingIconColor = accent, focusedLeadingIconColor = accent),
                leadingIcon = { Icon(Icons.Default.Search, null) }, trailingIcon = { if (text.isNotEmpty()) IconButton({ text = "" }) { Icon(Icons.Default.Cancel, "Clear") } },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = { if (query.length >= 2) scope.launch { search("search"); loadRecent() } }))
            Problem(problem)
            val found = results
            if (query.length >= 2 && found != null) {
                if (found.shops.isEmpty() && found.dishes.isEmpty()) Empty(Icons.Default.SearchOff, "Nothing found", "Nothing matches “$query”. Try another word.")
                if (found.shops.isNotEmpty()) { SectionTitle("Shops"); found.shops.forEach { ShopCardView(it) } }
                if (found.dishes.isNotEmpty()) { SectionTitle("Dishes"); DishGrid(found.dishes) }
            } else {
                if (recent.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        SectionTitle("Recent searches", Modifier.weight(1f))
                        ChipButton("Clear", soft = true) { scope.launch { try { app.api.call("DELETE", "search/recent"); recent = emptyList(); app.kept.remove("recent") } catch (e: ApiException) { app.show(e) } } }
                    }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { recent.forEach { word -> Box(Modifier.press { text = word }.background(Color.White, CircleShape).border(0.8.dp, Line, CircleShape).padding(14.dp, 9.dp)) { Fact(Icons.Default.History, word) } } }
                }
                if (dishes.isNotEmpty()) { SectionTitle("Fresh dishes to try"); DishGrid(dishes) }
            }
        }
    }
}

@Composable fun ReviewsScreen(slug: String) {
    val app = LocalApp.current
    var rating by remember { mutableStateOf(app.kept["rating/$slug"]?.value as RatingSummary?) }
    val visit = app.visit
    val pages = rememberPages("reviews/$slug") { Pages<Review>({ it.id }) { page -> app.api.get<ReviewsAnswer>("shops/$slug/reviews", mapOf("page" to "$page")).let { rating = it.rating; app.keep("rating/$slug", it.rating, visit); PagedAnswer(it.data, it.meta) } } }
    Screen("Reviews") { padding ->
        LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(16.dp, 6.dp, 16.dp, 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            rating?.let { r ->
                item {
                    Row(Modifier.fillMaxWidth().card().padding(16.dp), Arrangement.spacedBy(24.dp), Alignment.CenterVertically) {
                        Column { Text(r.average ?: "–", fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, fontFamily = Jakarta); Stars(r.average?.toDoubleOrNull() ?: 0.0); Small("${r.count} reviews") }
                        Column(Modifier.weight(1f), Arrangement.spacedBy(6.dp)) {
                            (5 downTo 1).forEach { star -> Row(verticalAlignment = Alignment.CenterVertically) { Small("$star  "); LinearProgressIndicator({ (r.stars["$star"] ?: 0) / maxOf(r.count, 1).toFloat() }, Modifier.weight(1f).height(6.dp), accent, Fill, gapSize = 0.dp, drawStopIndicator = {}) } }
                        }
                    }
                }
            }
            pages.items?.let { list -> items(list, key = { it.id }) { ReviewCard(it) }; if (list.isEmpty()) item { Empty(Icons.Default.StarBorder, "No reviews yet", "Be the first to review after an order.") } }
            pageEnd(pages)
        }
    }
}

@Composable fun ReviewCard(review: Review) = CardColumn(space = 5.dp) {
    Row { Text(review.customerName, Modifier.weight(1f), fontWeight = FontWeight.SemiBold); Small(Show.time(review.createdAt)) }
    Stars(review.rating.toDouble())
    review.comment?.let { Text(it, fontSize = 14.sp, color = Grey) }
    review.reply?.let { Text("The shop: $it", Modifier.fillMaxWidth().background(Canvas, RoundedCornerShape(10.dp)).padding(10.dp), fontSize = 14.sp) }
}
