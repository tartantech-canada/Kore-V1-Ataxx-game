package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.R
import com.example.game.CELL_BLOCK
import com.example.game.CELL_HAZARD
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.GRID_SIZE
import com.example.game.GameUiState
import com.example.game.GridPos
import com.example.game.MoveAnimKind
import com.example.game.PieceStyle
import com.example.ui.theme.CloneGreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HeroBlue
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

private const val STEP = 1.2f
private const val TILE_HALF = 0.55f
private const val TILE_TOP_Y = 0.05f
private const val TILE_BOTTOM_Y = -0.14f
private const val PIECE_Y = 0.50f
private const val PIECE_RADIUS = 0.44f
private const val FOV_RAD = (45.0 * PI / 180.0)

private data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun dot(o: Vec3): Float = x * o.x + y * o.y + z * o.z
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x
    )
    fun length(): Float = sqrt(x * x + y * y + z * z)
    fun normalized(): Vec3 {
        val len = length()
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 0f, 0f)
    }
}

private class Camera3D(
    val viewportW: Float,
    val viewportH: Float,
    val gridSize: Int = GRID_SIZE
) {
    val halfOffset: Float = (gridSize - 1) * STEP / 2f
    private val sizeScale: Float = gridSize.toFloat() / GRID_SIZE.toFloat()
    val aspect: Float = if (viewportH > 0f) viewportW / viewportH else 1f
    val tanHalfFov: Float = tan(FOV_RAD / 2.0).toFloat()
    val dist: Float = (if (aspect < 1f) max(12.8f, 9.7f / aspect) else 11.4f) * sizeScale

    val eye = Vec3(0f, dist, dist * 0.65f)
    private val target = Vec3(0f, -0.5f, 0f)
    val forward: Vec3 = (target - eye).normalized()
    val right: Vec3 = forward.cross(Vec3(0f, 1f, 0f)).normalized()
    val up: Vec3 = right.cross(forward).normalized()

    fun project(p: Vec3): Offset? {
        val rel = p - eye
        val zCam = rel.dot(forward)
        if (zCam <= 0.1f) return null
        val xCam = rel.dot(right)
        val yCam = rel.dot(up)
        val ndcX = xCam / (zCam * tanHalfFov * aspect)
        val ndcY = yCam / (zCam * tanHalfFov)
        return Offset(
            x = (ndcX + 1f) * 0.5f * viewportW,
            y = (1f - ndcY) * 0.5f * viewportH
        )
    }

    fun projectedRadius(p: Vec3, worldRadius: Float): Float {
        val rel = p - eye
        val zCam = rel.dot(forward).coerceAtLeast(0.1f)
        val ndcHalfH = worldRadius / (zCam * tanHalfFov)
        return ndcHalfH * 0.5f * viewportH
    }

    fun raycastToBoardTile(sx: Float, sy: Float): GridPos? {
        val ndcX = (2f * sx / viewportW) - 1f
        val ndcY = 1f - (2f * sy / viewportH)
        val dir = (forward + right * (ndcX * aspect * tanHalfFov) + up * (ndcY * tanHalfFov)).normalized()
        if (abs(dir.y) < 1e-5f) return null
        val t = (TILE_TOP_Y - eye.y) / dir.y
        if (t <= 0f) return null
        val hit = eye + dir * t

        var closest: GridPos? = null
        var bestDist = Float.MAX_VALUE
        for (r in 0 until gridSize) {
            for (c in 0 until gridSize) {
                val tx = c * STEP - halfOffset
                val tz = r * STEP - halfOffset
                val dx = abs(hit.x - tx)
                val dz = abs(hit.z - tz)
                if (dx <= STEP * 0.5f && dz <= STEP * 0.5f) {
                    val d = dx * dx + dz * dz
                    if (d < bestDist) {
                        bestDist = d
                        closest = GridPos(r, c)
                    }
                }
            }
        }
        return closest
    }
}

@Composable
fun Board3DCanvas(
    state: GameUiState,
    onTileTapped: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val visual = remember(state.boardTheme) { visualSpecFor(state.boardTheme) }

    val popScale = remember { Animatable(1f) }
    val fxProgress = remember { Animatable(1f) }

    val infiniteTransition = rememberInfiniteTransition(label = "board_pulse")
    val hazardPulse by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "hazard_pulse"
    )
    val shieldSpin by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "shield_spin"
    )

    LaunchedEffect(state.moveVersion) {
        if (state.moveVersion > 0) {
            fxProgress.snapTo(0f)
            popScale.snapTo(0.35f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }
    LaunchedEffect(state.moveVersion) {
        if (state.moveVersion > 0) {
            fxProgress.animateTo(1f, animationSpec = tween(durationMillis = 520, easing = FastOutSlowInEasing))
        }
    }

    val cdBoard = stringResource(R.string.cd_game_board)
    val boardGridSize = state.board.size.coerceAtLeast(GRID_SIZE)
    val isOthello = state.isOthelloPuzzle

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(colors = listOf(visual.bgTop, visual.bgBottom))
            )
            .semantics { contentDescription = cdBoard }
            .testTag("game_board_canvas")
            .pointerInput(state.board, state.screen, state.isBusy, state.currentTurn, state.armedAbility, boardGridSize) {
                detectTapGestures { tapOffset ->
                    val cam = Camera3D(size.width.toFloat(), size.height.toFloat(), boardGridSize)
                    val hit = cam.raycastToBoardTile(tapOffset.x, tapOffset.y)
                    if (hit != null) {
                        onTileTapped(hit.r, hit.c)
                    }
                }
            }
    ) {
        val cam = Camera3D(size.width, size.height, boardGridSize)

        // Theme-specific atmospheric backdrop
        drawThemeBackdrop(visual, state.heroColor, cam)

        val selectedColor = if (state.isPassPlayMode) {
            if (state.currentTurn == CELL_KORE) state.koreColor else state.heroColor
        } else if (state.isOnlineMode && state.localPlayer == CELL_KORE) {
            state.koreColor
        } else {
            state.heroColor
        }

        // 1. Draw tiles back-to-front
        for (r in 0 until boardGridSize) {
            for (c in 0 until boardGridSize) {
                val cellValue = state.board.getOrNull(r)?.getOrNull(c) ?: 0
                val pos = GridPos(r, c)
                val isSelected = state.selectedCell == pos
                // In Othello puzzle mode, all legal moves highlight uniformly as green placement squares
                val rawMoveMeta = state.validMoves[pos]
                val moveDistance = if (isOthello && rawMoveMeta != null) 1 else rawMoveMeta
                val isCheckerAlt = (r + c) % 2 == 1
                drawTile3D(
                    cam = cam,
                    visual = visual,
                    r = r,
                    c = c,
                    cellValue = cellValue,
                    isAlt = isCheckerAlt,
                    isSelected = isSelected,
                    accentColor = selectedColor,
                    moveDistance = moveDistance,
                    hazardPulse = hazardPulse
                )
            }
        }

        // 2. Draw jump arc trail between origin and destination
        if (state.lastAnimKind == MoveAnimKind.JUMP && fxProgress.value < 0.99f &&
            state.lastOriginCell != null && state.lastMovedCell != null
        ) {
            drawJumpArcTrail(
                cam = cam,
                from = state.lastOriginCell,
                to = state.lastMovedCell,
                progress = fxProgress.value,
                color = selectedColor
            )
        }

        // 3. Draw effect rings (clone ripple, hazard blast, pulse crosswave)
        if (fxProgress.value < 0.99f && state.lastMovedCell != null) {
            drawEffectRings(
                cam = cam,
                visual = visual,
                centerCell = state.lastMovedCell,
                convertedCells = state.lastConvertedCells,
                blastedCells = state.lastBlastedCells,
                kind = state.lastAnimKind,
                progress = fxProgress.value,
                color = selectedColor
            )
        }

        // 4. Draw pieces back-to-front with cosmetic style & Shield barrier
        for (r in 0 until boardGridSize) {
            for (c in 0 until boardGridSize) {
                val cellValue = state.board.getOrNull(r)?.getOrNull(c) ?: 0
                if (cellValue != CELL_HERO && cellValue != CELL_KORE) continue
                val pos = GridPos(r, c)
                val isMoved = pos == state.lastMovedCell
                val isConverted = state.lastConvertedCells.contains(pos)
                val scale = if (isMoved || isConverted) popScale.value else 1f
                val flash = if (isConverted && fxProgress.value < 0.7f) (1f - fxProgress.value / 0.7f) else 0f
                val baseColor = if (cellValue == CELL_HERO) state.heroColor else state.koreColor
                val armedHighlight = state.armedAbility != null && cellValue == (
                    if (state.isPassPlayMode) state.currentTurn
                    else if (state.isOnlineMode) state.localPlayer
                    else CELL_HERO
                )

                drawStyledPiece3D(
                    cam = cam,
                    r = r,
                    c = c,
                    style = state.pieceStyle,
                    baseColor = baseColor,
                    scale = scale,
                    flipFlash = flash,
                    isSelected = state.selectedCell == pos || armedHighlight,
                    isShielded = state.shieldedCells.contains(pos),
                    shieldSpin = shieldSpin
                )
            }
        }
    }
}

private fun DrawScope.drawThemeBackdrop(
    visual: BoardVisualSpec,
    glowColor: Color,
    cam: Camera3D
) {
    val centerProj = cam.project(Vec3(0f, 0f, 0f))
    if (centerProj != null) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(visual.accent.copy(alpha = 0.12f), glowColor.copy(alpha = 0.04f), Color.Transparent),
                center = centerProj,
                radius = size.minDimension * 0.65f
            ),
            radius = size.minDimension * 0.65f,
            center = centerProj
        )
    }

    if (visual.drawScanlines) {
        // Subtle sci-fi terminal CRT scanlines
        var y = 0f
        while (y < size.height) {
            drawLine(
                color = visual.accent.copy(alpha = 0.028f),
                start = Offset(0f, y),
                end = Offset(size.width, y),
                strokeWidth = 1f
            )
            y += 6f
        }
        // Tactical framing corner brackets
        val m = 28f
        val len = 36f
        val stroke = 2.2f
        val bracketColor = visual.accent.copy(alpha = 0.25f)
        drawLine(bracketColor, Offset(m, m), Offset(m + len, m), stroke)
        drawLine(bracketColor, Offset(m, m), Offset(m, m + len), stroke)
        drawLine(bracketColor, Offset(size.width - m, m), Offset(size.width - m - len, m), stroke)
        drawLine(bracketColor, Offset(size.width - m, m), Offset(size.width - m, m + len), stroke)
        drawLine(bracketColor, Offset(m, size.height - m), Offset(m + len, size.height - m), stroke)
        drawLine(bracketColor, Offset(m, size.height - m), Offset(m, size.height - m - len), stroke)
        drawLine(bracketColor, Offset(size.width - m, size.height - m), Offset(size.width - m - len, size.height - m), stroke)
        drawLine(bracketColor, Offset(size.width - m, size.height - m), Offset(size.width - m, size.height - m - len), stroke)
    }

    if (visual.drawWoodGrain) {
        // Subtle carved plank lines for Timber aesthetic
        var y = 18f
        while (y < size.height) {
            drawLine(
                color = Color(0xFF3E2615).copy(alpha = 0.25f),
                start = Offset(0f, y),
                end = Offset(size.width, y + (if ((y.toInt() / 18) % 2 == 0) 6f else -6f)),
                strokeWidth = 1.6f
            )
            y += 28f
        }
    }
}

private fun DrawScope.drawTile3D(
    cam: Camera3D,
    visual: BoardVisualSpec,
    r: Int,
    c: Int,
    cellValue: Int,
    isAlt: Boolean,
    isSelected: Boolean,
    accentColor: Color,
    moveDistance: Int?,
    hazardPulse: Float
) {
    val isBlocked = cellValue == CELL_BLOCK
    val isHazard = cellValue == CELL_HAZARD

    val cx = c * STEP - cam.halfOffset
    val cz = r * STEP - cam.halfOffset

    val tl = cam.project(Vec3(cx - TILE_HALF, TILE_TOP_Y, cz - TILE_HALF)) ?: return
    val tr = cam.project(Vec3(cx + TILE_HALF, TILE_TOP_Y, cz - TILE_HALF)) ?: return
    val br = cam.project(Vec3(cx + TILE_HALF, TILE_TOP_Y, cz + TILE_HALF)) ?: return
    val bl = cam.project(Vec3(cx - TILE_HALF, TILE_TOP_Y, cz + TILE_HALF)) ?: return
    val brB = cam.project(Vec3(cx + TILE_HALF, TILE_BOTTOM_Y, cz + TILE_HALF)) ?: return
    val blB = cam.project(Vec3(cx - TILE_HALF, TILE_BOTTOM_Y, cz + TILE_HALF)) ?: return

    val baseTop = when {
        isBlocked -> visual.blockTop
        isAlt -> visual.tileAlt
        else -> visual.tileSurface
    }
    val topColor = when {
        isBlocked -> visual.blockTop
        isHazard -> lerp(baseTop, visual.hazardCore, 0.26f + hazardPulse * 0.25f)
        isSelected -> lerp(baseTop, accentColor, 0.68f)
        moveDistance == 1 -> lerp(baseTop, CloneGreen, 0.52f)
        moveDistance == 2 -> lerp(baseTop, HeroBlue, 0.52f)
        else -> baseTop
    }
    val sideColor = when {
        isBlocked -> visual.blockSide
        isHazard -> lerp(visual.tileSide, visual.hazardCore, 0.35f)
        isSelected -> lerp(visual.tileSide, accentColor, 0.48f)
        moveDistance == 1 -> lerp(visual.tileSide, CloneGreen, 0.30f)
        moveDistance == 2 -> lerp(visual.tileSide, HeroBlue, 0.30f)
        else -> visual.tileSide
    }

    // Front bevel face
    val frontFace = Path().apply {
        moveTo(bl.x, bl.y); lineTo(br.x, br.y); lineTo(brB.x, brB.y); lineTo(blB.x, blB.y); close()
    }
    drawPath(frontFace, color = sideColor)

    // Left/right bevel face
    val midCol = cam.gridSize / 2
    if (c < midCol) {
        val trB = cam.project(Vec3(cx + TILE_HALF, TILE_BOTTOM_Y, cz - TILE_HALF))
        if (trB != null) {
            val sideFace = Path().apply {
                moveTo(tr.x, tr.y); lineTo(br.x, br.y); lineTo(brB.x, brB.y); lineTo(trB.x, trB.y); close()
            }
            drawPath(sideFace, color = sideColor.copy(alpha = 0.85f))
        }
    } else if (cam.gridSize % 2 == 0 || c > midCol) {
        val tlB = cam.project(Vec3(cx - TILE_HALF, TILE_BOTTOM_Y, cz - TILE_HALF))
        if (tlB != null) {
            val sideFace = Path().apply {
                moveTo(tl.x, tl.y); lineTo(bl.x, bl.y); lineTo(blB.x, blB.y); lineTo(tlB.x, tlB.y); close()
            }
            drawPath(sideFace, color = sideColor.copy(alpha = 0.85f))
        }
    }

    // Top face
    val topFace = Path().apply {
        moveTo(tl.x, tl.y); lineTo(tr.x, tr.y); lineTo(br.x, br.y); lineTo(bl.x, bl.y); close()
    }
    drawPath(topFace, color = topColor)

    // Border outline
    val strokeColor = when {
        isBlocked -> visual.borderColor.copy(alpha = 0.14f)
        isHazard -> lerp(visual.hazardCore, visual.hazardRim, hazardPulse)
        isSelected -> Color.White.copy(alpha = 0.82f)
        moveDistance == 1 -> CloneGreen.copy(alpha = 0.92f)
        moveDistance == 2 -> HeroBlue.copy(alpha = 0.92f)
        else -> visual.borderColor
    }
    drawPath(
        topFace,
        color = strokeColor,
        style = Stroke(width = if (isSelected || moveDistance != null || isHazard) 2.4f else if (visual.drawPixelFrame) 1.8f else 1.1f)
    )

    // Pulsing Hazard Mine symbol (diamond + crosshairs)
    if (isHazard) {
        val center = cam.project(Vec3(cx, TILE_TOP_Y + 0.02f, cz))
        if (center != null) {
            val rad = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), 0.24f + hazardPulse * 0.06f)
            val diamond = Path().apply {
                moveTo(center.x, center.y - rad)
                lineTo(center.x + rad * 1.15f, center.y)
                lineTo(center.x, center.y + rad)
                lineTo(center.x - rad * 1.15f, center.y)
                close()
            }
            drawPath(diamond, color = visual.hazardCore.copy(alpha = 0.72f))
            drawPath(diamond, color = visual.hazardRim, style = Stroke(width = 2f))
            drawCircle(
                color = visual.hazardRim,
                radius = (rad * 0.25f).coerceAtLeast(2.5f),
                center = center
            )
        }
    }

    // Valid target marker dot
    if (moveDistance != null && !isHazard) {
        val center = cam.project(Vec3(cx, TILE_TOP_Y + 0.01f, cz))
        if (center != null) {
            val dotR = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), if (moveDistance == 1) 0.14f else 0.11f)
            drawCircle(
                color = if (moveDistance == 1) Color(0xFF86EFAC) else Color(0xFF93C5FD),
                radius = dotR.coerceAtLeast(3f),
                center = center
            )
        }
    }
}

private fun DrawScope.drawJumpArcTrail(
    cam: Camera3D,
    from: GridPos,
    to: GridPos,
    progress: Float,
    color: Color
) {
    val x1 = from.c * STEP - cam.halfOffset
    val z1 = from.r * STEP - cam.halfOffset
    val x2 = to.c * STEP - cam.halfOffset
    val z2 = to.r * STEP - cam.halfOffset

    val path = Path()
    var started = false
    val steps = 16
    for (i in 0..steps) {
        val t = i.toFloat() / steps
        val x = x1 + (x2 - x1) * t
        val z = z1 + (z2 - z1) * t
        val y = PIECE_Y + sin(t * PI).toFloat() * 1.45f
        val pt = cam.project(Vec3(x, y, z)) ?: continue
        if (!started) {
            path.moveTo(pt.x, pt.y)
            started = true
        } else {
            path.lineTo(pt.x, pt.y)
        }
    }
    if (started) {
        drawPath(
            path = path,
            color = color.copy(alpha = (1f - progress) * 0.85f),
            style = Stroke(width = 6f * (1f - progress * 0.5f), cap = StrokeCap.Round)
        )
    }
}

private fun DrawScope.drawEffectRings(
    cam: Camera3D,
    visual: BoardVisualSpec,
    centerCell: GridPos,
    convertedCells: Set<GridPos>,
    blastedCells: Set<GridPos>,
    kind: MoveAnimKind,
    progress: Float,
    color: Color
) {
    val cx = centerCell.c * STEP - cam.halfOffset
    val cz = centerCell.r * STEP - cam.halfOffset
    val center = cam.project(Vec3(cx, TILE_TOP_Y + 0.05f, cz)) ?: return
    val fade = 1f - progress

    when (kind) {
        MoveAnimKind.CLONE -> {
            val r = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), 0.35f + progress * 0.95f)
            drawCircle(
                color = CloneGreen.copy(alpha = fade * 0.8f),
                radius = r,
                center = center,
                style = Stroke(width = 4f * fade)
            )
        }

        MoveAnimKind.HAZARD_BLAST -> {
            val r = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), 0.45f + progress * 1.95f)
            drawCircle(
                color = visual.hazardCore.copy(alpha = fade * 0.95f),
                radius = r,
                center = center,
                style = Stroke(width = 8f * fade)
            )
            for (b in blastedCells) {
                val bp = cam.project(Vec3(b.c * STEP - cam.halfOffset, PIECE_Y, b.r * STEP - cam.halfOffset)) ?: continue
                drawCircle(
                    color = visual.hazardRim.copy(alpha = fade * 0.85f),
                    radius = cam.projectedRadius(Vec3(b.c * STEP - cam.halfOffset, PIECE_Y, b.r * STEP - cam.halfOffset), 0.25f + progress * 0.5f),
                    center = bp
                )
            }
        }

        MoveAnimKind.PULSE -> {
            val r = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), 0.5f + progress * 2.5f)
            drawCircle(
                color = color.copy(alpha = fade * 0.95f),
                radius = r,
                center = center,
                style = Stroke(width = 7f * fade)
            )
        }

        MoveAnimKind.SHIELD -> {
            val r = cam.projectedRadius(Vec3(cx, PIECE_Y, cz), 0.45f + progress * 0.65f)
            drawCircle(
                color = GoldAccent.copy(alpha = fade),
                radius = r,
                center = center,
                style = Stroke(width = 5f * fade)
            )
        }

        else -> Unit
    }

    // Conversion flash rings on newly flipped opponent nodes
    for (cell in convertedCells) {
        val cp = cam.project(Vec3(cell.c * STEP - cam.halfOffset, PIECE_Y, cell.r * STEP - cam.halfOffset)) ?: continue
        val cr = cam.projectedRadius(Vec3(cell.c * STEP - cam.halfOffset, PIECE_Y, cell.r * STEP - cam.halfOffset), 0.4f + progress * 0.5f)
        drawCircle(
            color = Color.White.copy(alpha = fade * 0.7f),
            radius = cr,
            center = cp,
            style = Stroke(width = 3f * fade)
        )
    }
}

private fun DrawScope.drawStyledPiece3D(
    cam: Camera3D,
    r: Int,
    c: Int,
    style: PieceStyle,
    baseColor: Color,
    scale: Float,
    flipFlash: Float,
    isSelected: Boolean,
    isShielded: Boolean,
    shieldSpin: Float
) {
    val cx = c * STEP - cam.halfOffset
    val cz = r * STEP - cam.halfOffset

    // Soft contact shadow directly beneath piece
    val shadowCenter = cam.project(Vec3(cx, TILE_TOP_Y + 0.01f, cz))
    if (shadowCenter != null) {
        val shadowR = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), PIECE_RADIUS * 0.95f * scale)
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent),
                center = shadowCenter,
                radius = shadowR.coerceAtLeast(4f)
            ),
            radius = shadowR.coerceAtLeast(4f),
            center = shadowCenter
        )
    }

    val elevatedY = if (isSelected) PIECE_Y + 0.16f else PIECE_Y
    val center = cam.project(Vec3(cx, elevatedY, cz)) ?: return
    val radius = cam.projectedRadius(Vec3(cx, elevatedY, cz), PIECE_RADIUS * scale).coerceAtLeast(4f)
    val renderColor = if (flipFlash > 0f) lerp(baseColor, Color.White, flipFlash * 0.8f) else baseColor
    val light = lerp(renderColor, Color.White, 0.72f)
    val dark = lerp(renderColor, Color.Black, 0.62f)

    if (isSelected) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(renderColor.copy(alpha = 0.55f), Color.Transparent),
                center = center,
                radius = radius * 1.65f
            ),
            radius = radius * 1.65f,
            center = center
        )
    }

    when (style) {
        PieceStyle.ORB -> {
            val highlightOffset = Offset(center.x - radius * 0.32f, center.y - radius * 0.36f)
            drawCircle(
                brush = Brush.radialGradient(listOf(light, renderColor, dark), center = highlightOffset, radius = radius * 1.45f),
                radius = radius,
                center = center
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = (radius * 0.18f).coerceAtLeast(1.5f),
                center = Offset(center.x - radius * 0.34f, center.y - radius * 0.36f)
            )
            drawCircle(
                color = Color.White.copy(alpha = if (isSelected) 0.75f else 0.22f),
                radius = radius,
                center = center,
                style = Stroke(width = if (isSelected) 2.2f else 1f)
            )
        }

        PieceStyle.CORE -> {
            // Hexagonal reactor core with glowing center node
            val hex = polygonPath(center, radius, sides = 6, rotation = -PI.toFloat() / 6f)
            drawPath(hex, brush = Brush.radialGradient(listOf(light, renderColor, dark), center = center, radius = radius * 1.25f))
            drawPath(hex, color = Color.White.copy(alpha = if (isSelected) 0.9f else 0.38f), style = Stroke(width = 2f))
            val innerHex = polygonPath(center, radius * 0.48f, sides = 6, rotation = 0f)
            drawPath(innerHex, color = lerp(renderColor, Color.White, 0.8f))
            drawCircle(color = renderColor, radius = (radius * 0.2f).coerceAtLeast(2f), center = center)
        }

        PieceStyle.PRISM -> {
            // Faceted crystal diamond
            val top = Offset(center.x, center.y - radius * 1.1f)
            val right = Offset(center.x + radius * 0.92f, center.y)
            val bottom = Offset(center.x, center.y + radius * 0.96f)
            val left = Offset(center.x - radius * 0.92f, center.y)
            val mid = Offset(center.x, center.y - radius * 0.1f)

            drawPath(Path().apply { moveTo(top.x, top.y); lineTo(left.x, left.y); lineTo(mid.x, mid.y); close() }, color = light)
            drawPath(Path().apply { moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(mid.x, mid.y); close() }, color = renderColor)
            drawPath(Path().apply { moveTo(left.x, left.y); lineTo(bottom.x, bottom.y); lineTo(mid.x, mid.y); close() }, color = lerp(renderColor, Color.Black, 0.28f))
            drawPath(Path().apply { moveTo(right.x, right.y); lineTo(bottom.x, bottom.y); lineTo(mid.x, mid.y); close() }, color = dark)
            drawPath(
                Path().apply { moveTo(top.x, top.y); lineTo(right.x, right.y); lineTo(bottom.x, bottom.y); lineTo(left.x, left.y); close() },
                color = Color.White.copy(alpha = if (isSelected) 0.9f else 0.4f),
                style = Stroke(width = 1.6f)
            )
        }

        PieceStyle.PIXEL -> {
            // Chunky retro 8-bit beveled sprite cube
            val side = radius * 1.65f
            val tl = Offset(center.x - side / 2f, center.y - side / 2f)
            drawRoundRect(color = dark, topLeft = Offset(tl.x, tl.y + 4f), size = Size(side, side), cornerRadius = CornerRadius(4f, 4f))
            drawRoundRect(color = renderColor, topLeft = tl, size = Size(side, side), cornerRadius = CornerRadius(4f, 4f))
            // Top-left 8-bit highlight bar
            drawRect(color = light.copy(alpha = 0.85f), topLeft = Offset(tl.x + 4f, tl.y + 4f), size = Size(side * 0.45f, side * 0.22f))
            drawRoundRect(
                color = Color.White.copy(alpha = if (isSelected) 0.95f else 0.45f),
                topLeft = tl,
                size = Size(side, side),
                cornerRadius = CornerRadius(4f, 4f),
                style = Stroke(width = 2.4f)
            )
        }
    }

    // Golden rotating Aegis Shield hexagonal barrier
    if (isShielded) {
        val shieldHex = polygonPath(center, radius * 1.24f, sides = 6, rotation = shieldSpin)
        drawPath(shieldHex, color = GoldAccent.copy(alpha = 0.22f))
        drawPath(shieldHex, color = GoldAccent, style = Stroke(width = 2.8f))
    }
}

private fun polygonPath(center: Offset, radius: Float, sides: Int, rotation: Float): Path {
    return Path().apply {
        for (i in 0 until sides) {
            val angle = rotation + (2.0 * PI * i / sides).toFloat()
            val x = center.x + cos(angle) * radius
            val y = center.y + sin(angle) * radius
            if (i == 0) moveTo(x, y) else lineTo(x, y)
        }
        close()
    }
}
