package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val KoreDarkColorScheme = darkColorScheme(
    primary = HeroBlue,
    onPrimary = TextWhite,
    primaryContainer = HeroBlueCta,
    onPrimaryContainer = TextWhite,
    secondary = KorePink,
    onSecondary = TextWhite,
    tertiary = GoldAccent,
    onTertiary = ObsidianVoid,
    background = ObsidianVoid,
    onBackground = TextWhite,
    surface = GladeCenter,
    onSurface = TextWhite,
    surfaceVariant = GlassPanelFill,
    onSurfaceVariant = TextGray400,
    outline = GlassBorder,
    error = DangerRed,
    onError = TextWhite
)

@Composable
fun KoreV1Theme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = KoreDarkColorScheme,
        typography = Typography,
        content = content
    )
}
