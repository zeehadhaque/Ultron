package com.ultron.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object UltronColors {
    val BgTop = Color(0xFF1A0A10)
    val BgBottom = Color(0xFF05060B)
    val CardBg = Color(0x14FFFFFF)
    val CardBorder = Color(0x26FFFFFF)
    val RedCore = Color(0xFFE0102A)
    val RedHighlight = Color(0xFFFF5A66)
    val RedDeep = Color(0xFF5A0010)
    val UserBubble = Color(0xFF1D7CF2)
    val AiBubble = Color(0x14FFFFFF)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextMuted = Color(0x99FFFFFF)
    val SuccessGreen = Color(0xFF34D399)
    val WarningAmber = Color(0xFFFBBF24)
    val ErrorRed = Color(0xFFF87171)
}

private val DarkScheme = darkColorScheme(
    primary = UltronColors.RedCore,
    secondary = UltronColors.RedHighlight,
    background = UltronColors.BgBottom,
    surface = Color(0xFF100C12),
    onPrimary = Color.White,
    onBackground = Color.White,
    onSurface = Color.White
)

@Composable
fun UltronTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkScheme,
        content = content
    )
}
