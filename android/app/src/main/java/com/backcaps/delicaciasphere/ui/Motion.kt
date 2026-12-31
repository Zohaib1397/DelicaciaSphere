package com.backcaps.delicaciasphere.ui

import androidx.annotation.RawRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import com.airbnb.lottie.LottieProperty
import com.airbnb.lottie.compose.*
import com.backcaps.delicaciasphere.R

/** One of our Lottie drawings from art/animations.py, in the color scheme's color. It stands still when the phone has animations turned off. */
@Composable fun Motion(@RawRes drawing: Int, modifier: Modifier = Modifier, once: Boolean = false) {
    val composition by rememberLottieComposition(LottieCompositionSpec.RawRes(drawing))
    val color = accent.toArgb()
    val colors = rememberLottieDynamicProperties(
        rememberLottieDynamicProperty(LottieProperty.COLOR, color, "**", "accent", "**"),
        rememberLottieDynamicProperty(LottieProperty.STROKE_COLOR, color, "**", "accent", "**"),
    )
    LottieAnimation(composition, modifier, iterations = if (once) 1 else LottieConstants.IterateForever, dynamicProperties = colors)
}

/** The moving drawing for a symbol of an empty page, when there is one. */
fun motionFor(icon: ImageVector): Int? = when (icon.name.substringAfterLast('.')) {
    "TakeoutDining" -> R.raw.anim_orders
    "WifiOff" -> R.raw.anim_offline
    "QuestionAnswer" -> R.raw.anim_chat
    "Storefront" -> R.raw.anim_shop
    "SearchOff" -> R.raw.anim_search
    "StarBorder" -> R.raw.anim_star
    "Map" -> R.raw.anim_pin
    "FavoriteBorder" -> R.raw.anim_heart
    "Notifications" -> R.raw.anim_bell
    "HelpOutline" -> R.raw.anim_question
    else -> null
}

/** What is happening to an order now. */
fun motionForStatus(status: String): Int? = when (status) {
    "accepted", "preparing" -> R.raw.anim_cooking
    "placed", "ready" -> R.raw.anim_orders
    "picked_up" -> R.raw.anim_riding
    else -> null
}

/** A small jump whenever [value] changes, but not when the page opens. */
@Composable fun Modifier.bounceOn(value: Any?): Modifier {
    val scale = remember { Animatable(1f) }
    var last by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        if (value == last) return@LaunchedEffect
        last = value
        scale.snapTo(0.7f)
        scale.animateTo(1f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessMedium))
    }
    return graphicsLayer { scaleX = scale.value; scaleY = scale.value }
}

/** Swings like a bell when [count] goes up. */
@Composable fun Modifier.ringOn(count: Int): Modifier {
    val turn = remember { Animatable(0f) }
    var last by remember { mutableIntStateOf(0) }
    LaunchedEffect(count) {
        val rings = count > last
        last = count
        if (rings) turn.animateTo(0f, keyframes { durationMillis = 900; 16f at 120; -14f at 280; 10f at 440; -7f at 600; 3f at 750 })
    }
    return graphicsLayer { rotationZ = turn.value; transformOrigin = TransformOrigin(0.5f, 0.15f) }
}

/** Breathes slowly, for the step that is happening now. */
@Composable fun Modifier.breathe(on: Boolean): Modifier {
    if (!on) return this
    val scale by rememberInfiniteTransition(label = "breathe").animateFloat(1f, 1.12f, infiniteRepeatable(tween(850), RepeatMode.Reverse), label = "breathe")
    return graphicsLayer { scaleX = scale; scaleY = scale }
}
