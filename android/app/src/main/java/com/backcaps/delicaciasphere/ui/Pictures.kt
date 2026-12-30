package com.backcaps.delicaciasphere.ui

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.backcaps.delicaciasphere.R
import com.backcaps.delicaciasphere.core.Show

/** Finds the drawing for a food, drink or dish by its name. The longest matching words win. */
object Art {
    @DrawableRes fun food(name: String): Int = find(name, ArtNames.foods + ArtNames.meals) ?: R.drawable.meal_plate
    @DrawableRes fun meal(name: String): Int = find(name, ArtNames.meals + ArtNames.foods) ?: R.drawable.meal_plate
    /** The volume matters: a small cola is a can and a large one a big bottle. */
    @DrawableRes fun drink(name: String, volume: String?): Int? = find(name, ArtNames.brands) ?: find(listOfNotNull(name, volume).joinToString(" "), ArtNames.drinks)

    private fun find(name: String, table: List<Pair<String, Int>>): Int? = name.lowercase().let { n -> table.filter { it.first in n }.maxByOrNull { it.first.length }?.second }
}

/** A photo that fills its frame, over a soft tile. Without one, the drawing that fits the name. */
@Composable fun RemoteImage(url: String?, modifier: Modifier = Modifier, width: Int = 400, name: String = "", grey: Boolean = false) {
    var failed by remember(url) { mutableStateOf(url == null) }
    Box(modifier.background(TileColor), Alignment.Center) {
        if (failed) Image(painterResource(Art.meal(name)), null, Modifier.fillMaxSize().padding(8.dp))
        else AsyncImage(Show.image(url, width), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, onError = { failed = true },
            colorFilter = if (grey) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0.1f) }) else null)
    }
}

/** A dish photo, round as in the design. */
@Composable fun DishPhoto(url: String?, name: String, size: Dp, modifier: Modifier = Modifier) =
    RemoteImage(url, modifier.size(size).shadow(size / 14, CircleShape).border(if (size > 100.dp) 4.dp else 2.dp, Color.White, CircleShape).clip(CircleShape), if (size > 180.dp) 800 else 400, name)

/** The drawing for a drink, or the shop's own photo of one we do not know. */
@Composable fun DrinkPicture(name: String, volume: String?, url: String?, modifier: Modifier = Modifier) {
    val picture = Art.drink(name, volume)
    if (picture == null && url != null) RemoteImage(url, modifier.clip(RoundedCornerShape(10.dp)), name = name) else Image(painterResource(picture ?: R.drawable.drink_drink), null, modifier)
}
