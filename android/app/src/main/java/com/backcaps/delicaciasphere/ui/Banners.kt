package com.backcaps.delicaciasphere.ui

import android.graphics.BitmapFactory
import android.provider.Settings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.backcaps.delicaciasphere.core.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WIDE = 16f / 5f
/** How much of the shade's color covers the picture behind the words, as on the website. */
private val shades = mapOf("none" to 0f, "light" to 0.45f, "medium" to 0.65f, "strong" to 0.85f)

/** The banners of a page. The next one comes after 8 seconds, but not for people who ask for less motion. */
@Composable fun BannerPager(banners: List<Banner>) {
    val go = LocalGo.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isStill = LocalInspectionMode.current || remember { Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f }
    val pager = rememberPagerState { banners.size }
    LaunchedEffect(pager.settledPage, banners.size) { if (banners.size > 1 && !isStill) { delay(8_000); pager.animateScrollToPage((pager.settledPage + 1) % banners.size) } }
    fun open(b: Banner) {
        val href = b.href ?: return
        if (b.isExternal) { if (href.startsWith("https://")) context.open(href); return }
        val path = href.substringBefore('?').trim('/').split('/')
        val dish = href.substringAfter("dish=", "").substringBefore('&').toIntOrNull()
        if (path.size != 2) return
        if (path[0] == "shops") go(if (dish != null) DishRoute(path[1], dish) else ShopRoute(path[1]))
        if (path[0] == "categories") path[1].toIntOrNull()?.let { go(ShopsRoute(it, b.title)) }
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints {
            // Pictures alone keep their own flat shape. Next to words every banner gets the same height.
            val height = if (banners.all { it.style == "picture" }) maxWidth / WIDE else 184.dp
            HorizontalPager(pager, Modifier.fillMaxWidth(), pageSpacing = 12.dp) { i -> banners[i].let { b -> BannerSlide(b, height, onClick = if (b.href != null) ({ open(b) }) else null) } }
        }
        if (banners.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
            banners.forEachIndexed { i, b -> Box(Modifier.clip(CircleShape).clickable(onClickLabel = "Show ${b.title}") { scope.launch { pager.animateScrollToPage(i) } }.background(if (i == pager.currentPage) accent else Grey.copy(alpha = 0.3f)).size(if (i == pager.currentPage) 20.dp else 7.dp, 7.dp)) }
        }
    }
}

/** One banner. The form's preview draws the same thing, with the new picture before it is sent. */
@Composable fun BannerSlide(b: Banner, height: Dp, picture: ByteArray? = null, onClick: (() -> Unit)? = null) {
    val hasPicture = picture != null || b.bannerImageUrl != null
    Box(Modifier.press(onClick != null, b.title) { onClick?.invoke() }.fillMaxWidth().height(height).clip(RoundedCornerShape(18.dp)).semantics { if (b.style == "picture") contentDescription = b.title }) {
        if (b.style == "picture") {
            Picture(b, picture, Modifier.matchParentSize().scale(1.25f).blur(18.dp).alpha(0.75f), ContentScale.Crop)
            Picture(b, picture, if (b.pictureFit == "whole") Modifier.matchParentSize() else Modifier.align(Alignment.Center).fillMaxWidth().aspectRatio(WIDE, matchHeightConstraintsFirst = false), if (b.pictureFit == "whole") ContentScale.Fit else ContentScale.Crop)
            return@Box
        }
        val isLight = b.textColor == "light"
        val words = if (isLight) Color.White else Ink
        if (b.style == "color") { Box(Modifier.matchParentSize().background(fill(b))); Rings(isLight, b.textAlign == "right", Modifier.matchParentSize()) }
        else { Picture(b, picture, Modifier.matchParentSize().background(Fill), ContentScale.Crop); Shade(b, Modifier.matchParentSize()) }
        val isBeside = b.style == "color" && hasPicture
        val isMirrored = b.textAlign == "right"
        Row(Modifier.matchParentSize().padding(18.dp), Arrangement.spacedBy(12.dp), Alignment.CenterVertically) {
            if (isBeside && isMirrored) Picture(b, picture, Modifier.weight(0.7f).heightIn(max = 130.dp).rotate(3f), ContentScale.Fit)
            Column(if (b.textAlign == "center" || isBeside) Modifier.weight(1f) else Modifier.fillMaxWidth(), Arrangement.spacedBy(6.dp), when (b.textAlign) { "center" -> Alignment.CenterHorizontally; "right" -> Alignment.End; else -> Alignment.Start }) {
                val side = when (b.textAlign) { "center" -> TextAlign.Center; "right" -> TextAlign.End; else -> TextAlign.Start }
                Text(b.title, Modifier.widthIn(max = 260.dp), words, fontFamily = butterChicken, fontSize = 27.sp, lineHeight = 31.sp, maxLines = 3, overflow = TextOverflow.Ellipsis, textAlign = side)
                b.subtitle?.takeIf { it.isNotBlank() }?.let { Text(it, Modifier.widthIn(max = 260.dp), words.copy(alpha = 0.92f), fontSize = 13.sp, lineHeight = 18.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis, textAlign = side) }
                if (b.href != null) Text(if (b.isExternal) "Learn more" else if (b.type == "promotion") "View more" else "Order now", Modifier.padding(top = 2.dp).background(words, CircleShape).padding(15.dp, 7.dp), if (isLight) Ink else Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
            }
            if (isBeside && !isMirrored) Picture(b, picture, Modifier.weight(0.7f).heightIn(max = 130.dp).rotate(3f), ContentScale.Fit)
        }
        b.discountPercent?.takeUnless(Show::isZero)?.let { percent ->
            Column(Modifier.align(if (isMirrored) Alignment.TopStart else Alignment.TopEnd).padding(12.dp).rotate(12f).size(52.dp).background(Red, CircleShape), Arrangement.Center, Alignment.CenterHorizontally) {
                Text("${percent.toBigDecimalOrNull()?.stripTrailingZeros()?.toPlainString() ?: percent}%", color = Color.White, fontSize = 15.sp, lineHeight = 16.sp, fontWeight = FontWeight.Bold); Text("OFF", color = Color.White, fontSize = 9.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable private fun Picture(b: Banner, new: ByteArray?, modifier: Modifier, scale: ContentScale) {
    val shown = remember(new) { new?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() } }
    if (shown != null) Image(shown, null, modifier, contentScale = scale) else AsyncImage(Show.image(b.bannerImageUrl, 1200), null, modifier, contentScale = scale)
}

/** The banner's own colors, or those of the color scheme. */
@Composable private fun fill(b: Banner): Brush {
    val from = hexColor(b.colorFrom)
    val colors = if (from == null) brandGradient(LocalApp.current.config?.colorScheme) else listOf(from, hexColor(b.colorTo) ?: from)
    return when (if (from == null) 135 else b.gradientAngle) { 90 -> Brush.horizontalGradient(colors); 180 -> Brush.verticalGradient(colors); else -> Brush.linearGradient(colors) }
}

/** Shades the side with the words, so they can be read over any picture. Centered words shade all of it. */
@Composable private fun Shade(b: Banner, modifier: Modifier) {
    val cover = shades[b.shadeStrength] ?: 0f
    if (cover == 0f) return
    val color = hexColor(b.shadeColor) ?: if (b.textColor == "light") Color.Black else Color.White
    val stops = arrayOf(0f to color.copy(alpha = cover), 0.45f to color.copy(alpha = cover * 0.6f), 0.85f to color.copy(alpha = 0f))
    Box(modifier.background(when (b.textAlign) {
        "center" -> Brush.linearGradient(listOf(color.copy(alpha = cover * 0.6f), color.copy(alpha = cover * 0.6f)))
        "right" -> Brush.horizontalGradient(*stops.map { (at, c) -> (1 - at) to c }.reversed().toTypedArray())
        else -> Brush.horizontalGradient(*stops)
    }))
}

/** Soft light and rings behind the picture, so a color is not one flat block. */
@Composable private fun Rings(isLight: Boolean, isMirrored: Boolean, modifier: Modifier) = Canvas(modifier) {
    val center = Offset(size.width * if (isMirrored) 0.26f else 0.74f, size.height / 2)
    val ring = if (isLight) Color.White.copy(alpha = 0.15f) else Ink.copy(alpha = 0.10f)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.32f), Color.Transparent), center, size.height * 0.75f), size.height * 0.75f, center)
    listOf(0.525f, 0.75f).forEach { drawCircle(ring, size.height * it, center, style = Stroke(1.5.dp.toPx())) }
}
