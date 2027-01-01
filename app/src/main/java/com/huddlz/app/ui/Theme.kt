package com.huddlz.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.huddlz.app.R

// The website's look: sunflower and ink by day, indigo and sunflower by night.
// Keep these in step with the theme tokens in huddlz's assets/css/app.css.
val Sunflower = Color(0xFFFFD21F)
val Ink = Color(0xFF1B1503)
val Alert = Color(0xFFD63A25)

private val Day = lightColorScheme(
    primary = Ink,
    onPrimary = Sunflower,
    primaryContainer = Color(0xFFFFF0B0),
    onPrimaryContainer = Ink,
    secondaryContainer = Sunflower,
    onSecondaryContainer = Ink,
    background = Color(0xFFF6F4EE),
    onBackground = Ink,
    surface = Color.White,
    onSurface = Ink,
    onSurfaceVariant = Color(0xFF69614A),
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color.White,
    surfaceContainerHighest = Color(0xFFEFECE3),
    outline = Color(0xFF8B836B),
    outlineVariant = Color(0xFFE4E0D3),
    error = Color(0xFFB3261E),
    onError = Color.White,
    errorContainer = Color(0xFFFDE3DF),
    onErrorContainer = Color(0xFFB3261E),
)

private val Night = darkColorScheme(
    primary = Sunflower,
    onPrimary = Ink,
    primaryContainer = Color(0xFF3A2F1F),
    onPrimaryContainer = Sunflower,
    secondaryContainer = Sunflower,
    onSecondaryContainer = Ink,
    background = Color(0xFF120E24),
    onBackground = Color(0xFFF8F6FF),
    surface = Color(0xFF1B1636),
    onSurface = Color(0xFFF8F6FF),
    onSurfaceVariant = Color(0xFFA39BC6),
    surfaceContainerLow = Color(0xFF1B1636),
    surfaceContainer = Color(0xFF1B1636),
    surfaceContainerHigh = Color(0xFF1B1636),
    surfaceContainerHighest = Color(0xFF261F49),
    outline = Color(0xFF6F65A0),
    outlineVariant = Color(0xFF2F2854),
    error = Color(0xFFFF9D8F),
    onError = Color(0xFF35100A),
    errorContainer = Color(0xFF3A2236),
    onErrorContainer = Color(0xFFFF9D8F),
)

/** Colors Material has no name for. */
@Immutable
data class Extras(val header: Color, val onHeader: Color, val success: Color, val warn: Color)

private val DayExtras = Extras(header = Sunflower, onHeader = Ink, success = Color(0xFF0F7A52), warn = Color(0xFF8F4300))
private val NightExtras = Extras(header = Color(0xFF2C2170), onHeader = Color.White, success = Color(0xFF5FDCA0), warn = Color(0xFFFFB27D))

private val LocalExtras = staticCompositionLocalOf { DayExtras }

val MaterialTheme.extras: Extras
    @Composable get() = LocalExtras.current

@OptIn(ExperimentalTextApi::class)
private fun archivo(weight: Int, width: Float) = Font(
    R.font.archivo,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(FontVariation.weight(weight), FontVariation.width(width)),
)

private val Text = FontFamily(archivo(450, 100f), archivo(600, 100f), archivo(700, 100f))

/** The wide, heavy voice for names of pages, huddlz and groups. */
private val Display = FontFamily(archivo(800, 116f))

private fun display(size: Int, line: Int) = TextStyle(
    fontFamily = Display, fontWeight = FontWeight(800), fontSize = size.sp, lineHeight = line.sp, letterSpacing = (-0.03).em,
)

private fun text(size: Int, line: Int, weight: Int = 450) =
    TextStyle(fontFamily = Text, fontWeight = FontWeight(weight), fontSize = size.sp, lineHeight = line.sp)

private val Type = Typography(
    headlineLarge = display(34, 38),
    headlineMedium = display(28, 32),
    headlineSmall = display(22, 26),
    titleLarge = display(20, 24),
    titleMedium = text(16, 22, 700),
    titleSmall = text(14, 20, 600),
    bodyLarge = text(16, 24),
    bodyMedium = text(15, 21),
    bodySmall = text(13, 18),
    labelLarge = text(16, 20, 700),
    labelMedium = text(13, 16, 700),
    labelSmall = text(12, 14, 700),
)

@Composable
fun HuddlzTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    CompositionLocalProvider(LocalExtras provides if (dark) NightExtras else DayExtras) {
        MaterialTheme(
            colorScheme = if (dark) Night else Day,
            shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(18.dp)),
            typography = Type,
            content = content,
        )
    }
}
