package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = SlateNavy,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCE5EE),
    onPrimaryContainer = SlateNavyDeep,
    secondary = TerracottaBrass,
    onSecondary = Color.White,
    secondaryContainer = TerracottaSoft,
    onSecondaryContainer = TerracottaDark,
    tertiary = BlueprintTeal,
    onTertiary = Color.White,
    tertiaryContainer = BlueprintTealSoft,
    onTertiaryContainer = Color(0xFF0E3E45),
    background = LimestoneBg,
    onBackground = InkPrimary,
    surface = LimestoneSurface,
    onSurface = InkPrimary,
    surfaceVariant = LimestoneVariant,
    onSurfaceVariant = InkSecondary,
    outline = LimestoneOutline,
    outlineVariant = Color(0xFFE3DDD1),
    error = StatusError,
    onError = Color.White,
    errorContainer = StatusErrorSoft,
    onErrorContainer = Color(0xFF69120D)
)

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF9AC0E0),
    onPrimary = SlateNavyDeep,
    primaryContainer = SlateNavyLight,
    onPrimaryContainer = Color(0xFFDCE8F3),
    secondary = Color(0xFFE59568),
    onSecondary = Color(0xFF3F1D09),
    secondaryContainer = Color(0xFF5A2E14),
    onSecondaryContainer = TerracottaSoft,
    tertiary = Color(0xFF6CC0CC),
    onTertiary = Color(0xFF073138),
    tertiaryContainer = Color(0xFF174E56),
    onTertiaryContainer = BlueprintTealSoft,
    background = DarkBg,
    onBackground = InkLightPrimary,
    surface = DarkSurface,
    onSurface = InkLightPrimary,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = InkLightSecondary,
    outline = DarkOutline,
    outlineVariant = Color(0xFF283644),
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF8C1D18),
    onErrorContainer = Color(0xFFF9DEDC)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun SmartViewProTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
