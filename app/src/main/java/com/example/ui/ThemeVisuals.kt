package com.example.ui

import androidx.compose.ui.graphics.Color
import com.example.game.BoardTheme

/**
 * Distinct visual aesthetic tokens for each selectable board theme:
 * TERMINAL (Sci-Fi Phosphor HUD), OBSIDIAN (Minimalist Dark Glass),
 * PIXEL (Retro 8-Bit Arcade Cabinet), TIMBER (Tactile Carved Wood & Stone).
 */
data class BoardVisualSpec(
    val bgTop: Color,
    val bgBottom: Color,
    val tileSurface: Color,
    val tileSide: Color,
    val tileAlt: Color,
    val blockTop: Color,
    val blockSide: Color,
    val borderColor: Color,
    val accent: Color,
    val glassFill: Color,
    val glassPanelFill: Color,
    val glassBorder: Color,
    val hazardCore: Color,
    val hazardRim: Color,
    val drawScanlines: Boolean = false,
    val drawWoodGrain: Boolean = false,
    val drawCoordinates: Boolean = false,
    val drawPixelFrame: Boolean = false
)

fun visualSpecFor(theme: BoardTheme): BoardVisualSpec = when (theme) {
    BoardTheme.TERMINAL -> BoardVisualSpec(
        bgTop = Color(0xFF041410),
        bgBottom = Color(0xFF010605),
        tileSurface = Color(0xFF08201B),
        tileSide = Color(0xFF04110E),
        tileAlt = Color(0xFF0B2922),
        blockTop = Color(0xFF020706),
        blockSide = Color(0xFF010403),
        borderColor = Color(0xFF14B8A6).copy(alpha = 0.28f),
        accent = Color(0xFF00E5FF),
        glassFill = Color(0x0D00E5FF),
        glassPanelFill = Color(0x1406211B),
        glassBorder = Color(0x3314B8A6),
        hazardCore = Color(0xFFFF5722),
        hazardRim = Color(0xFFFFC107),
        drawScanlines = true,
        drawCoordinates = true
    )

    BoardTheme.OBSIDIAN -> BoardVisualSpec(
        bgTop = Color(0xFF111318),
        bgBottom = Color(0xFF040507),
        tileSurface = Color(0xFF171A21),
        tileSide = Color(0xFF0D0F14),
        tileAlt = Color(0xFF1C2029),
        blockTop = Color(0xFF06070A),
        blockSide = Color(0xFF030406),
        borderColor = Color.White.copy(alpha = 0.14f),
        accent = Color(0xFF3B82F6),
        glassFill = Color(0x0BFFFFFF),
        glassPanelFill = Color(0x10FFFFFF),
        glassBorder = Color(0x22FFFFFF),
        hazardCore = Color(0xFFEF4444),
        hazardRim = Color(0xFFF59E0B),
        drawCoordinates = false
    )

    BoardTheme.PIXEL -> BoardVisualSpec(
        bgTop = Color(0xFF1C1030),
        bgBottom = Color(0xFF0C0617),
        tileSurface = Color(0xFF2D1E4F),
        tileSide = Color(0xFF1A1030),
        tileAlt = Color(0xFF372560),
        blockTop = Color(0xFF120B21),
        blockSide = Color(0xFF090512),
        borderColor = Color(0xFFA78BFA).copy(alpha = 0.42f),
        accent = Color(0xFFFACC15),
        glassFill = Color(0x1A2D1E4F),
        glassPanelFill = Color(0x263B2768),
        glassBorder = Color(0x55A78BFA),
        hazardCore = Color(0xFFFF2E63),
        hazardRim = Color(0xFFFACC15),
        drawPixelFrame = true,
        drawCoordinates = true
    )

    BoardTheme.TIMBER -> BoardVisualSpec(
        bgTop = Color(0xFF2B1D14),
        bgBottom = Color(0xFF140D09),
        tileSurface = Color(0xFF6B482C),
        tileSide = Color(0xFF422A18),
        tileAlt = Color(0xFF7A5334),
        blockTop = Color(0xFF262320),
        blockSide = Color(0xFF171513),
        borderColor = Color(0xFFD4AF37).copy(alpha = 0.34f),
        accent = Color(0xFFD4AF37),
        glassFill = Color(0x185B3C24),
        glassPanelFill = Color(0x243D2818),
        glassBorder = Color(0x44D4AF37),
        hazardCore = Color(0xFFDC2626),
        hazardRim = Color(0xFFFBBF24),
        drawWoodGrain = true,
        drawCoordinates = true
    )
}
