package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private val OrbitLightColorScheme = lightColorScheme(
    primary = SunsetCoral,
    onPrimary = Color.White,
    primaryContainer = SunsetBlush,
    onPrimaryContainer = SunsetCoralDark,
    secondary = AtlanticTeal,
    onSecondary = Color.White,
    secondaryContainer = AtlanticTealSoft,
    onSecondaryContainer = SpaceIndigo,
    tertiary = RocketGold,
    onTertiary = SpaceIndigo,
    tertiaryContainer = RocketGoldSoft,
    onTertiaryContainer = SpaceIndigo,
    background = WarmSand,
    onBackground = InkCharcoal,
    surface = CardCream,
    onSurface = InkCharcoal,
    surfaceVariant = SoftDriftwood,
    onSurfaceVariant = SlateMuted,
    outline = OutlineSand,
    outlineVariant = SoftDriftwood
)

private val OrbitDarkColorScheme = darkColorScheme(
    primary = CoralLight,
    onPrimary = SpaceIndigo,
    primaryContainer = SunsetCoralDark,
    onPrimaryContainer = Color.White,
    secondary = TealLight,
    onSecondary = SpaceIndigo,
    secondaryContainer = SpaceNavy,
    onSecondaryContainer = TealLight,
    tertiary = RocketGold,
    onTertiary = SpaceIndigo,
    tertiaryContainer = SpaceNavy,
    onTertiaryContainer = RocketGold,
    background = DarkCosmos,
    onBackground = DarkTextPrimary,
    surface = DarkSurface,
    onSurface = DarkTextPrimary,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkTextSecondary,
    outline = DarkSurfaceElevated,
    outlineVariant = SpaceNavy
)

val OrbitShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun Orbit321Theme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> OrbitDarkColorScheme
        else -> OrbitLightColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = OrbitTypography,
        shapes = OrbitShapes,
        content = content
    )
}
