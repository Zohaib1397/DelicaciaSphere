package com.backcaps.delicaciasphere.ui

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.backcaps.delicaciasphere.R

// Colors are the website's tokens (resources/css/theme.css). Type, cards and motion follow the Loaders app.
val Ink = Color(0xFF111114)
val Grey = Color(0xFF6B6B76)
val Line = Color(0xFFE4E5EC)
val Fill = Color(0xFFEDEDF0)
val Canvas = Color(0xFFF6F7FB)
val Green = Color(0xFF1B7A3D)
val Red = Color(0xFFC62828)
val Orange = Color(0xFFB86E00)
val Yellow = Color(0xFFFBBF24)
val Teal = Color(0xFF0F7F86)
/** Behind drawings, so white foods stand out. */
val TileColor = Color(0xFFEEF2FF)

/** The admin's color scheme, from `GET /app-config`. All are dark enough for white text. */
fun accentOf(scheme: String?) = when (scheme) {
    "green" -> Color(0xFF0C6B64)
    "orange" -> Color(0xFFB93416)
    "purple" -> Color(0xFF8420DA)
    "berry" -> Color(0xFFB81F7A)
    "graphite" -> Color(0xFF3F4F7A)
    else -> Color(0xFF4361EE)
}

val Poppins = FontFamily(Font(R.font.poppins_regular), Font(R.font.poppins_medium, FontWeight.Medium), Font(R.font.poppins_semibold, FontWeight.SemiBold))
val Jakarta = FontFamily(Font(R.font.jakarta_bold, FontWeight.Bold))
val butterChicken = FontFamily(Font(R.font.butter_chicken))
val futura = FontFamily(Font(R.font.futura_normal), Font(R.font.futura_bold, FontWeight.Bold))

fun appColors(accent: Color): ColorScheme = lightColorScheme(
    primary = accent, onPrimary = Color.White, secondary = accent, secondaryContainer = accent.copy(alpha = 0.12f), onSecondaryContainer = accent, error = Red,
    background = Canvas, surface = Color.White, onSurface = Ink, onBackground = Ink, onSurfaceVariant = Grey, surfaceVariant = Fill, outline = Line, outlineVariant = Line,
    // Dialogs and menus stay white instead of Material's lilac.
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White, surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Fill, surfaceTint = Color.Transparent,
)

private fun style(size: Double, line: Double, weight: FontWeight = FontWeight.Normal) = TextStyle(fontFamily = Poppins, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)
val appType = Typography(
    headlineSmall = style(20.0, 27.0, FontWeight.SemiBold), titleLarge = style(18.0, 25.0, FontWeight.SemiBold), titleMedium = style(15.5, 22.0, FontWeight.SemiBold), titleSmall = style(14.0, 20.0, FontWeight.Medium),
    bodyLarge = style(15.0, 22.0), bodyMedium = style(14.0, 20.0), bodySmall = style(12.5, 18.0), labelLarge = style(14.0, 20.0, FontWeight.Medium), labelMedium = style(12.0, 17.0, FontWeight.Medium), labelSmall = style(11.0, 15.0, FontWeight.Medium),
)
