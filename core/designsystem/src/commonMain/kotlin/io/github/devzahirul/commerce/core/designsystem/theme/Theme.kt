package io.github.devzahirul.commerce.core.designsystem.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val Indigo = Color(0xFF3D3BF3)
private val IndigoDark = Color(0xFFBDC2FF)
private val Coral = Color(0xFFFF6B4A)

private val LightColors =
    lightColorScheme(
        primary = Indigo,
        onPrimary = Color.White,
        primaryContainer = Color(0xFFE0E0FF),
        onPrimaryContainer = Color(0xFF0B0A6B),
        secondary = Coral,
        onSecondary = Color.White,
        background = Color(0xFFFBF8FF),
        surface = Color(0xFFFBF8FF),
        surfaceVariant = Color(0xFFE4E1EC),
        error = Color(0xFFBA1A1A),
    )

private val DarkColors =
    darkColorScheme(
        primary = IndigoDark,
        onPrimary = Color(0xFF1A1690),
        primaryContainer = Color(0xFF2B28C9),
        onPrimaryContainer = Color(0xFFE0E0FF),
        secondary = Color(0xFFFFB4A1),
        background = Color(0xFF131318),
        surface = Color(0xFF131318),
        surfaceVariant = Color(0xFF46464F),
        error = Color(0xFFFFB4AB),
    )

private val AppTypography =
    Typography().let { base ->
        base.copy(
            headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            titleMedium = base.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            labelLarge = base.labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.2.sp),
        )
    }

private val AppShapes =
    Shapes(
        small = RoundedCornerShape(8.dp),
        medium = RoundedCornerShape(14.dp),
        large = RoundedCornerShape(20.dp),
    )

/** Price emphasis style shared by every screen showing money. */
val PriceTextStyle = TextStyle(fontWeight = FontWeight.Bold, fontSize = 16.sp)

@Composable
fun CommerceTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = AppShapes,
        content = content,
    )
}
