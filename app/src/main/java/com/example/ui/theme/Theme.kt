package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val ColorTokenPrimaryContainer = androidx.compose.ui.graphics.Color(0xFF472112)

private val EmberbladeColorScheme = darkColorScheme(
    primary = MoltenOrange,
    onPrimary = InkBlack,
    primaryContainer = ColorTokenPrimaryContainer,
    onPrimaryContainer = EmberGold,
    secondary = AdventureCerulean,
    onSecondary = InkBlack,
    secondaryContainer = PanelSurfaceElevated,
    onSecondaryContainer = WarmCream,
    tertiary = EmeraldVitality,
    onTertiary = InkBlack,
    background = DeepSlate,
    onBackground = WarmCream,
    surface = PanelSurface,
    onSurface = WarmCream,
    surfaceVariant = PanelSurfaceElevated,
    onSurfaceVariant = SoftStone,
    outline = InkBlack,
    outlineVariant = MutedSlate,
    error = ForgeRed,
    onError = WarmCream,
)

val EmberbladeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

@Composable
fun EmberbladeTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = EmberbladeColorScheme,
        typography = Typography,
        shapes = EmberbladeShapes,
        content = content,
    )
}
