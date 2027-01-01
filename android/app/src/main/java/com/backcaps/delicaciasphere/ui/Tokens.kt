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

/** The website's `bg-brand-gradient`, for banners without colors of their own. */
fun brandGradient(scheme: String?) = when (scheme) {
    "green" -> listOf(Color(0xFF0A7D4B), Color(0xFF0C6B64), Color(0xFF0E7490))
    "orange" -> listOf(Color(0xFFC2410C), Color(0xFFB93416), Color(0xFFB8326A))
    "purple" -> listOf(Color(0xFF7C3AED), Color(0xFF8420DA), Color(0xFFA821B8))
    "berry" -> listOf(Color(0xFFBE185D), Color(0xFFB81F7A), Color(0xFF9D2EC4))
    "graphite" -> listOf(Color(0xFF475569), Color(0xFF3F4F7A), Color(0xFF5B5A8C))
    else -> listOf(Color(0xFF007AFF), Color(0xFF4361EE), Color(0xFF6D4AFF))
}

/** "#c2410c", as the server writes a color. */
fun hexColor(text: String?): Color? = text?.takeIf { Regex("#[0-9a-fA-F]{6}").matches(it) }?.let { Color(0xFF000000 or it.drop(1).toLong(16)) }

/** The website's ready-made gradients for banners. */
class BannerPreset(val name: String, val from: String, val to: String, val text: String)
val bannerPresets = listOf(
    BannerPreset("Sunset", "#c2410c", "#9f1239", "light"), BannerPreset("Berry", "#be185d", "#6d28d9", "light"), BannerPreset("Ocean", "#0369a1", "#1e3a8a", "light"), BannerPreset("Forest", "#166534", "#134e4a", "light"),
    BannerPreset("Night", "#1f2937", "#0f172a", "light"), BannerPreset("Mango", "#fde047", "#fb923c", "dark"), BannerPreset("Peach", "#ffedd5", "#fda4af", "dark"), BannerPreset("Mint", "#d1fae5", "#7dd3fc", "dark"),
)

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
