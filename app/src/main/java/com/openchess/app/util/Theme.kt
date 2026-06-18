package com.openchess.app.util

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.openchess.app.ui.Typography

// --- Base Color Palettes ---
private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFFBB86FC),
    secondary = Color(0xFF03DAC6),
    tertiary = Color(0xFF3700B3)
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF6200EE),
    secondary = Color(0xFF03DAC6),
    tertiary = Color(0xFF3700B3),
    background = Color(0xFFFFFBFE),
    surface = Color(0xFFFFFBFE),
    onPrimary = Color.White,
    onSecondary = Color.Black,
    onTertiary = Color.White,
    onBackground = Color(0xFF1C1B1F),
    onSurface = Color(0xFF1C1B1F),
)

// --- Board Theme Data Class ---
data class BoardColors(
    val lightSquare: Color,
    val darkSquare: Color,
    val selectedSquare: Color = Color(0x99B4C6E7),
    val lastMoveHighlight: Color = Color(0xB3F4F680),
    val validMoveIndicator: Color = Color(0x993A3A3A),
    val winnerKing: Color = Color(0x9966BB6A),
    val loserKing: Color = Color(0x99EF5350),
    val stalemateKing: Color = Color(0x999E9E9E)
) {
    // Colors for board coordinates, derived from the square colors for contrast.
    val lightSquareTextColor: Color get() = darkSquare.copy(alpha = 0.9f)
    val darkSquareTextColor: Color get() = lightSquare.copy(alpha = 0.9f)
}

// --- Predefined Board Themes ---
object BoardThemes {
    private val Green = BoardColors(lightSquare = Color(0xFFEBECD0), darkSquare = Color(0xFF779556))
    private val Blue = BoardColors(lightSquare = Color(0xFFDEE3E6), darkSquare = Color(0xFF8CA2AD))
    private val Brown = BoardColors(lightSquare = Color(0xFFF0D9B5), darkSquare = Color(0xFFB58863))

    private val themes = mapOf(
        "green" to Green,
        "blue" to Blue,
        "brown" to Brown
    )

    fun getTheme(themeName: String): BoardColors {
        return themes[themeName.lowercase()] ?: Green
    }
}


@Composable
fun OpenChessTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography, // Assuming Typography.kt is defined elsewhere
        content = content
    )
}
