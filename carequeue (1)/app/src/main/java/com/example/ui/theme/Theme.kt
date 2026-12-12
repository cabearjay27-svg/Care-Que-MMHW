package com.example.ui.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightSkyColorScheme = lightColorScheme(
    primary = SkyPrimary,
    onPrimary = SkyOnPrimary,
    primaryContainer = SkyPrimaryContainer,
    onPrimaryContainer = SkyOnPrimaryContainer,
    secondary = HealingTeal,
    onSecondary = Color.White,
    secondaryContainer = HealingTealContainer,
    onSecondaryContainer = OnHealingTealContainer,
    tertiary = PeakAmber,
    onTertiary = Color.White,
    tertiaryContainer = PeakAmberContainer,
    onTertiaryContainer = OnPeakAmberContainer,
    background = SkyCanvasMid,
    onBackground = DeepSlateInk,
    surface = CardWhite,
    onSurface = DeepSlateInk,
    surfaceVariant = SoftSkySurface,
    onSurfaceVariant = MutedSlateInk,
    outline = OutlineSky,
    error = ErrorRed,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer
)

private val DarkSkyColorScheme = darkColorScheme(
    primary = SkyDarkPrimary,
    onPrimary = SkyDarkOnPrimary,
    primaryContainer = SkyPrimary,
    onPrimaryContainer = Color.White,
    secondary = Color(0xFF5EEAD4),
    onSecondary = Color(0xFF042F2E),
    secondaryContainer = HealingTeal,
    onSecondaryContainer = Color.White,
    tertiary = Color(0xFFFCD34D),
    onTertiary = Color(0xFF451A03),
    background = SkyDarkBg,
    onBackground = Color(0xFFE0F2FE),
    surface = SkyDarkSurface,
    onSurface = Color(0xFFE0F2FE),
    surfaceVariant = Color(0xFF163854),
    onSurfaceVariant = Color(0xFFBAE6FD),
    outline = Color(0xFF38BDF8)
)

val CareQueueShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp)
)

@Composable
fun CareQueueTheme(
    darkTheme: Boolean = false, // Sky blue light palette by default for senior clarity
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme && isSystemInDarkTheme()) DarkSkyColorScheme else LightSkyColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = CareQueueTypography,
        shapes = CareQueueShapes,
        content = content
    )
}

@Composable
fun SkyBlueCanvas(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(SkyCanvasTop, SkyCanvasMid, SkyCanvasBottom)
                )
            ),
        content = content
    )
}
