package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat

private val ZenshinDarkColorScheme = darkColorScheme(
    primary = CrimsonPrimary,
    onPrimary = OnCrimson,
    primaryContainer = CrimsonContainer,
    onPrimaryContainer = TextPrimary,
    secondary = AmberGold,
    onSecondary = ObsidianBg,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = AmberGold,
    tertiary = JadePositive,
    onTertiary = ObsidianBg,
    tertiaryContainer = JadeContainer,
    onTertiaryContainer = JadePositive,
    background = ObsidianBg,
    onBackground = TextPrimary,
    surface = SlateSurface,
    onSurface = TextPrimary,
    surfaceVariant = SlateElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = SlateSurface,
    surfaceContainer = SlateElevated,
    surfaceContainerHigh = SlateOverlay,
    surfaceContainerHighest = SlateOverlay,
    outline = HairlineBorder,
    outlineVariant = SubtleDivider,
    error = CoralNegative,
    onError = ObsidianBg,
    errorContainer = CoralContainer,
    onErrorContainer = CoralNegative
)

val ZenshinShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ZenshinRepTheme(
    content: @Composable () -> Unit
) {
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = false
                    isAppearanceLightNavigationBars = false
                }
            }
        }
    }

    MaterialTheme(
        colorScheme = ZenshinDarkColorScheme,
        typography = AppTypography,
        shapes = ZenshinShapes,
        content = content
    )
}
