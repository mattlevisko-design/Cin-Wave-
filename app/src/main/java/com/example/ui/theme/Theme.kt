package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val CineWaveDarkColorScheme = darkColorScheme(
    primary = CineOrange,
    onPrimary = OnCineOrange,
    primaryContainer = Color(0xFF3D1E00),
    onPrimaryContainer = Color(0xFFFFDCC2),
    secondary = WaveCyan,
    onSecondary = OnCineOrange,
    secondaryContainer = WaveCyanDim,
    onSecondaryContainer = Color(0xFFFFE5CC),
    tertiary = CinemaGold,
    onTertiary = Color(0xFF2B1C00),
    background = PureBlack,
    onBackground = TextPrimary,
    surface = DeepSlate,
    onSurface = TextPrimary,
    surfaceVariant = ElevatedCard,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = PureBlack,
    surfaceContainerLow = DeepSlate,
    surfaceContainer = CardDark,
    surfaceContainerHigh = GlassSurface,
    surfaceContainerHighest = Color(0xFF2B2B2B),
    outline = OutlineSubtle,
    outlineVariant = Color(0xFF1F1F1F),
    error = Color(0xFFFF5E6C),
    onError = Color(0xFF330008),
    errorContainer = Color(0xFF520A16),
    onErrorContainer = Color(0xFFFFD6DA)
)

val CineWaveShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun CineWaveTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = CineWaveDarkColorScheme,
        typography = CineWaveTypography,
        shapes = CineWaveShapes,
        content = content
    )
}
