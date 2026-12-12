package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val BenchLabColorScheme = darkColorScheme(
    primary = LabCyan,
    onPrimary = LabObsidian,
    primaryContainer = LabCyanContainer,
    onPrimaryContainer = LabCyanSoft,
    secondary = LabOrange,
    onSecondary = LabObsidian,
    secondaryContainer = LabOrangeContainer,
    onSecondaryContainer = LabOrangeSoft,
    tertiary = LabEmerald,
    onTertiary = LabObsidian,
    tertiaryContainer = LabEmeraldContainer,
    onTertiaryContainer = LabEmerald,
    error = LabCrimson,
    onError = LabTextPrimary,
    errorContainer = LabCrimsonContainer,
    onErrorContainer = LabCrimson,
    background = LabObsidian,
    onBackground = LabTextPrimary,
    surface = LabSurface,
    onSurface = LabTextPrimary,
    surfaceVariant = LabSurfaceElevated,
    onSurfaceVariant = LabTextSecondary,
    surfaceContainerLowest = LabObsidian,
    surfaceContainerLow = LabDeepNavy,
    surfaceContainer = LabSurface,
    surfaceContainerHigh = LabSurfaceElevated,
    surfaceContainerHighest = LabSurfaceBright,
    outline = LabOutline,
    outlineVariant = LabOutlineSubtle
)

private val BenchLabShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(24.dp)
)

@Composable
fun BenchLabTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BenchLabColorScheme,
        typography = BenchLabTypography,
        shapes = BenchLabShapes,
        content = content
    )
}
