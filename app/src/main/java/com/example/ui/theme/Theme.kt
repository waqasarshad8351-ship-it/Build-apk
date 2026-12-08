package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NexaDarkColorScheme = darkColorScheme(
    primary = NexaPurple,
    onPrimary = NexaObsidian,
    primaryContainer = NexaPurpleContainer,
    onPrimaryContainer = NexaPurpleBright,
    secondary = NexaBlue,
    onSecondary = NexaObsidian,
    secondaryContainer = NexaBlueContainer,
    onSecondaryContainer = NexaBlueBright,
    tertiary = NexaCyan,
    onTertiary = NexaObsidian,
    background = NexaObsidian,
    onBackground = NexaTextPrimary,
    surface = NexaSurface,
    onSurface = NexaTextPrimary,
    surfaceVariant = NexaSurfaceElevated,
    onSurfaceVariant = NexaTextSecondary,
    surfaceContainerLowest = NexaObsidian,
    surfaceContainerLow = NexaSurface,
    surfaceContainer = NexaSurfaceElevated,
    surfaceContainerHigh = NexaSurfaceHigh,
    outline = NexaOutline,
    outlineVariant = NexaOutlineSoft,
    error = NexaRose,
    onError = NexaObsidian,
    errorContainer = NexaRoseContainer,
    onErrorContainer = NexaRose
)

val NexaShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NexaAiStudioTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NexaDarkColorScheme,
        typography = NexaTypography,
        shapes = NexaShapes,
        content = content
    )
}
