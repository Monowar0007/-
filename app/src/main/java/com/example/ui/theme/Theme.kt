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
    primary = EmeraldDeep,
    onPrimary = CrispWhite,
    primaryContainer = MintContainer,
    onPrimaryContainer = EmeraldDeep,
    secondary = TealSecondary,
    onSecondary = CrispWhite,
    secondaryContainer = TealContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = GoldAccent,
    onTertiary = CrispWhite,
    tertiaryContainer = GoldContainer,
    onTertiaryContainer = Color(0xFF4A3100),
    background = MintSurface,
    onBackground = TextPrimary,
    surface = CrispWhite,
    onSurface = TextPrimary,
    surfaceVariant = Color(0xFFE7F1EB),
    onSurfaceVariant = TextSecondary,
    outline = SoftBorder,
    error = ErrorRed,
    onError = CrispWhite,
    errorContainer = ErrorContainerLight,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldLight,
    onPrimary = Color(0xFF003822),
    primaryContainer = EmeraldDeep,
    onPrimaryContainer = MintContainer,
    secondary = Color(0xFF7FD5C9),
    onSecondary = Color(0xFF003731),
    secondaryContainer = Color(0xFF005048),
    onSecondaryContainer = TealContainer,
    tertiary = Color(0xFFF3BF65),
    onTertiary = Color(0xFF422C00),
    background = DarkSurface,
    onBackground = DarkMintText,
    surface = DarkSurfaceVariant,
    onSurface = DarkMintText,
    surfaceVariant = Color(0xFF21382C),
    onSurfaceVariant = Color(0xFFB5CCBF),
    outline = Color(0xFF335242),
    error = Color(0xFFFFB4AB),
    onError = Color(0xFF690005)
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun JannatSamityTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AppTypography,
        shapes = AppShapes,
        content = content
    )
}
