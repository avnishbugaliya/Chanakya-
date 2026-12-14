package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

enum class ChanakyaThemePreset(val label: String) {
    AMOLED_COBALT_VIOLET("AMOLED Blue-Purple"),
    KRISHNA_FOCUS("Krishna Indigo-Gold"),
    CYBER_CYAN("Tactical Cyan")
}

private val CobaltVioletColorScheme = darkColorScheme(
    primary = ElectricCobalt,
    onPrimary = TextPrimary,
    primaryContainer = DeepIndigo,
    onPrimaryContainer = TextPrimary,
    secondary = RoyalViolet,
    onSecondary = TextPrimary,
    secondaryContainer = SlateCardElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = CyanTelemetry,
    onTertiary = AmoledBlack,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = ObsidianSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateCard,
    onSurfaceVariant = TextSecondary,
    outline = SubtleBorder,
    error = AlertRose,
    onError = TextPrimary
)

private val KrishnaColorScheme = CobaltVioletColorScheme.copy(
    primary = KrishnaSaffron,
    secondary = KrishnaPeacock,
    tertiary = RoyalViolet
)

private val CyanColorScheme = CobaltVioletColorScheme.copy(
    primary = CyanTelemetry,
    secondary = ElectricCobalt,
    tertiary = RoyalViolet
)

val ChanakyaShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(32.dp)
)

@Composable
fun ChanakyaTheme(
    preset: ChanakyaThemePreset = ChanakyaThemePreset.AMOLED_COBALT_VIOLET,
    content: @Composable () -> Unit
) {
    val colorScheme = when (preset) {
        ChanakyaThemePreset.AMOLED_COBALT_VIOLET -> CobaltVioletColorScheme
        ChanakyaThemePreset.KRISHNA_FOCUS -> KrishnaColorScheme
        ChanakyaThemePreset.CYBER_CYAN -> CyanColorScheme
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = ChanakyaTypography,
        shapes = ChanakyaShapes,
        content = content
    )
}
