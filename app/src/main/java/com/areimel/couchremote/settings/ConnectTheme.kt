package com.areimel.couchremote.settings

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

// The connect screen is not skinned; its whole look is defined here.
private val Background = Color(0xFF101014)
private val Surface = Color(0xFF18181F)
private val SurfaceRaised = Color(0xFF1F1F28)
private val Violet = Color(0xFF8B5CF6)
private val OnSurface = Color(0xFFF2F1F7)
private val Muted = Color(0xFFA4A2B3)

private val ConnectColors = darkColorScheme(
    primary = Violet,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF2D2150),
    onPrimaryContainer = Color(0xFFE6DCFF),
    secondary = Violet,
    onSecondary = Color.White,
    background = Background,
    onBackground = OnSurface,
    surface = Background,
    onSurface = OnSurface,
    surfaceVariant = SurfaceRaised,
    onSurfaceVariant = Muted,
    surfaceContainerLowest = Background,
    surfaceContainerLow = Surface,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceRaised,
    surfaceContainerHighest = SurfaceRaised,
    outline = Color(0xFF4A4858),
    outlineVariant = Color(0xFF2C2B36),
    error = Color(0xFFFF8A8A),
    onError = Color(0xFF3B0A0A),
)

private val ConnectShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
)

internal object ConnectSpacing {
    val screen = 24.dp
    val item = 12.dp
    val section = 28.dp
    val card = 20.dp
    val touchTarget = 56.dp
}

@Composable
internal fun ConnectTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = ConnectColors, shapes = ConnectShapes, content = content)
}
