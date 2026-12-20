package com.example.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.GRID_SIZE
import com.example.game.GameUiState
import com.example.game.GridPos
import com.example.ui.theme.CloneGreen
import com.example.ui.theme.HeroBlue
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.TileSurface
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.sqrt
import kotlin.math.tan

private const val STEP = 1.2f
private const val HALF_OFFSET = (GRID_SIZE - 1) * STEP / 2f
private const val TILE_HALF = 0.55f
private const val TILE_TOP_Y = 0.05f
private const val TILE_BOTTOM_Y = -0.10f
private const val PIECE_Y = 0.50f
private const val PIECE_RADIUS = 0.45f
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

private class Camera3D(val viewportW: Float, val viewportH: Float) {
    val aspect: Float = if (viewportH > 0f) viewportW / viewportH else 1f
    val tanHalfFov: Float = tan(FOV_RAD / 2.0).toFloat()

    // Fit all 7x7 tiles cleanly on portrait phones, foldables, and tablets
    val dist: Float = if (aspect < 1f) {
        max(12.5f, 9.6f / aspect)
    } else {
        11.2f
    }

    val eye = Vec3(0f, dist, dist * 0.65f)
    private val target = Vec3(0f, -0.6f, 0f)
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
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                val tx = c * STEP - HALF_OFFSET
                val tz = r * STEP - HALF_OFFSET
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
    val popScale = remember { Animatable(1f) }
    LaunchedEffect(state.moveVersion) {
        if (state.moveVersion > 0) {
            popScale.snapTo(0.45f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val cdBoard = stringResource(R.string.cd_game_board)

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(ObsidianVoid)
            .semantics { contentDescription = cdBoard }
            .testTag("game_board_canvas")
            .pointerInput(state.board, state.screen, state.isBusy, state.currentTurn) {
                detectTapGestures { tapOffset ->
                    val cam = Camera3D(size.width.toFloat(), size.height.toFloat())
                    val hit = cam.raycastToBoardTile(tapOffset.x, tapOffset.y)
                    if (hit != null) {
                        onTileTapped(hit.r, hit.c)
                    }
                }
            }
    ) {
        val cam = Camera3D(size.width, size.height)

        // Subtle atmospheric glow underneath the board
        val centerProj = cam.project(Vec3(0f, 0f, 0f))
        if (centerProj != null) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        state.heroColor.copy(alpha = 0.08f),
                        Color.Transparent
                    ),
                    center = centerProj,
                    radius = size.minDimension * 0.6f
                ),
                radius = size.minDimension * 0.6f,
                center = centerProj
            )
        }

        // Draw tiles back-to-front (row 0 is furthest away along -Z, row 6 is closest along +Z)
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                val cellValue = state.board.getOrNull(r)?.getOrNull(c) ?: 0
                val pos = GridPos(r, c)
                val isSelected = state.selectedCell == pos
                val moveDistance = state.validMoves[pos]
                val selectedColor = if (state.isOnlineMode && state.localPlayer == CELL_KORE) {
                    state.koreColor
                } else {
                    state.heroColor
                }
                drawTile3D(
                    cam = cam,
                    r = r,
                    c = c,
                    isBlocked = cellValue == CELL_BLOCK,
                    isSelected = isSelected,
                    heroColor = selectedColor,
                    moveDistance = moveDistance
                )
            }
        }

        // Draw contact shadows and 3D glossy spheres back-to-front
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                val cellValue = state.board.getOrNull(r)?.getOrNull(c) ?: 0
                if (cellValue != CELL_HERO && cellValue != CELL_KORE) continue
                val pos = GridPos(r, c)
                val isAnimated = (pos == state.lastMovedCell) || state.lastConvertedCells.contains(pos)
                val scale = if (isAnimated) popScale.value else 1f
                val color = if (cellValue == CELL_HERO) state.heroColor else state.koreColor
                drawSpherePiece3D(
                    cam = cam,
                    r = r,
                    c = c,
                    baseColor = color,
                    scale = scale,
                    isSelected = state.selectedCell == pos
                )
            }
        }
    }
}

private fun DrawScope.drawTile3D(
    cam: Camera3D,
    r: Int,
    c: Int,
    isBlocked: Boolean,
    isSelected: Boolean,
    heroColor: Color,
    moveDistance: Int?
) {
    val cx = c * STEP - HALF_OFFSET
    val cz = r * STEP - HALF_OFFSET

    // Top 4 corners: back-left, back-right, front-right, front-left
    val tl = cam.project(Vec3(cx - TILE_HALF, TILE_TOP_Y, cz - TILE_HALF)) ?: return
    val tr = cam.project(Vec3(cx + TILE_HALF, TILE_TOP_Y, cz - TILE_HALF)) ?: return
    val br = cam.project(Vec3(cx + TILE_HALF, TILE_TOP_Y, cz + TILE_HALF)) ?: return
    val bl = cam.project(Vec3(cx - TILE_HALF, TILE_TOP_Y, cz + TILE_HALF)) ?: return

    // Bottom front corners for 3D slab thickness
    val brB = cam.project(Vec3(cx + TILE_HALF, TILE_BOTTOM_Y, cz + TILE_HALF)) ?: return
    val blB = cam.project(Vec3(cx - TILE_HALF, TILE_BOTTOM_Y, cz + TILE_HALF)) ?: return

    val topColor = when {
        isBlocked -> ObsidianVoid
        isSelected -> lerp(TileSurface, heroColor, 0.72f)
        moveDistance == 1 -> lerp(TileSurface, CloneGreen, 0.55f)
        moveDistance == 2 -> lerp(TileSurface, HeroBlue, 0.55f)
        else -> TileSurface
    }

    val frontSideColor = when {
        isBlocked -> Color(0xFF040404)
        isSelected -> lerp(ObsidianVoid, heroColor, 0.45f)
        moveDistance == 1 -> lerp(ObsidianVoid, CloneGreen, 0.32f)
        moveDistance == 2 -> lerp(ObsidianVoid, HeroBlue, 0.32f)
        else -> Color(0xFF09090B)
    }

    // Front bevel face
    val frontFace = Path().apply {
        moveTo(bl.x, bl.y)
        lineTo(br.x, br.y)
        lineTo(brB.x, brB.y)
        lineTo(blB.x, blB.y)
        close()
    }
    drawPath(frontFace, color = frontSideColor)

    // Left / right visible side bevel faces depending on column position relative to center
    if (c < GRID_SIZE / 2) {
        val trB = cam.project(Vec3(cx + TILE_HALF, TILE_BOTTOM_Y, cz - TILE_HALF))
        if (trB != null) {
            val sideFace = Path().apply {
                moveTo(tr.x, tr.y)
                lineTo(br.x, br.y)
                lineTo(brB.x, brB.y)
                lineTo(trB.x, trB.y)
                close()
            }
            drawPath(sideFace, color = frontSideColor.copy(alpha = 0.85f))
        }
    } else if (c > GRID_SIZE / 2) {
        val tlB = cam.project(Vec3(cx - TILE_HALF, TILE_BOTTOM_Y, cz - TILE_HALF))
        if (tlB != null) {
            val sideFace = Path().apply {
                moveTo(tl.x, tl.y)
                lineTo(bl.x, bl.y)
                lineTo(blB.x, blB.y)
                lineTo(tlB.x, tlB.y)
                close()
            }
            drawPath(sideFace, color = frontSideColor.copy(alpha = 0.85f))
        }
    }

    // Top face
    val topFace = Path().apply {
        moveTo(tl.x, tl.y)
        lineTo(tr.x, tr.y)
        lineTo(br.x, br.y)
        lineTo(bl.x, bl.y)
        close()
    }
    drawPath(topFace, color = topColor)

    // Crisp border stroke to accentuate 3D tile geometry
    val borderColor = when {
        isBlocked -> Color.White.copy(alpha = 0.04f)
        isSelected -> Color.White.copy(alpha = 0.65f)
        moveDistance == 1 -> CloneGreen.copy(alpha = 0.90f)
        moveDistance == 2 -> HeroBlue.copy(alpha = 0.90f)
        else -> Color.White.copy(alpha = 0.12f)
    }
    drawPath(topFace, color = borderColor, style = Stroke(width = if (isSelected || moveDistance != null) 2.2f else 1f))

    // Subtle target indicator dot for clone / jump destinations
    if (moveDistance != null) {
        val center = cam.project(Vec3(cx, TILE_TOP_Y + 0.01f, cz))
        if (center != null) {
            val dotRadius = cam.projectedRadius(Vec3(cx, TILE_TOP_Y, cz), if (moveDistance == 1) 0.14f else 0.11f)
            drawCircle(
                color = if (moveDistance == 1) Color(0xFF86EFAC) else Color(0xFF93C5FD),
                radius = dotRadius.coerceAtLeast(3f),
                center = center
            )
        }
    }
}

private fun DrawScope.drawSpherePiece3D(
    cam: Camera3D,
    r: Int,
    c: Int,
    baseColor: Color,
    scale: Float,
    isSelected: Boolean
) {
    val cx = c * STEP - HALF_OFFSET
    val cz = r * STEP - HALF_OFFSET

    // Soft contact shadow directly on the tile beneath the sphere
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

    val elevatedY = if (isSelected) PIECE_Y + 0.14f else PIECE_Y
    val center = cam.project(Vec3(cx, elevatedY, cz)) ?: return
    val radius = cam.projectedRadius(Vec3(cx, elevatedY, cz), PIECE_RADIUS * scale).coerceAtLeast(4f)

    // Subtle halo glow behind selected orb
    if (isSelected) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(baseColor.copy(alpha = 0.55f), Color.Transparent),
                center = center,
                radius = radius * 1.6f
            ),
            radius = radius * 1.6f,
            center = center
        )
    }

    // 3D sphere shading matching Three.js MeshStandardMaterial + ambient lighting
    val highlightOffset = Offset(center.x - radius * 0.32f, center.y - radius * 0.36f)
    val brightHighlight = lerp(baseColor, Color.White, 0.72f)
    val deepShadow = lerp(baseColor, Color.Black, 0.62f)

    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(
                brightHighlight,
                baseColor,
                deepShadow
            ),
            center = highlightOffset,
            radius = radius * 1.45f
        ),
        radius = radius,
        center = center
    )

    // Specular pinpoint gleam
    drawCircle(
        color = Color.White.copy(alpha = 0.55f),
        radius = (radius * 0.18f).coerceAtLeast(1.5f),
        center = Offset(center.x - radius * 0.34f, center.y - radius * 0.36f)
    )

    // Subtle rim outline for crisp separation against dark tiles
    drawCircle(
        color = Color.White.copy(alpha = if (isSelected) 0.55f else 0.18f),
        radius = radius,
        center = center,
        style = Stroke(width = if (isSelected) 2f else 1f)
    )
}
