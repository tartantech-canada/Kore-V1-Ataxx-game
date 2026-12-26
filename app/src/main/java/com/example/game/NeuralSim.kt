package com.example.game

import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/**
 * Fast, GC-light 7x7 board simulator and feature extractor used by [NeuralEngine]
 * for on-device deep reinforcement learning, self-play, and bot-vs-bot training.
 */
object NeuralSim {
    const val BOARD_CELLS = GRID_SIZE * GRID_SIZE // 49
    const val STRATEGIC_FEATURES = 10
    const val INPUT_SIZE = BOARD_CELLS * 2 + STRATEGIC_FEATURES // 108

    private val ORTHO_DIRS = arrayOf(
        intArrayOf(-1, 0),
        intArrayOf(1, 0),
        intArrayOf(0, -1),
        intArrayOf(0, 1)
    )

    fun boardToFlat(board: List<List<Int>>): IntArray {
        val flat = IntArray(BOARD_CELLS)
        for (r in 0 until GRID_SIZE) {
            val row = board[r]
            val base = r * GRID_SIZE
            for (c in 0 until GRID_SIZE) {
                flat[base + c] = row[c]
            }
        }
        return flat
    }

    fun shieldsToFlat(shields: Set<GridPos>): BooleanArray? {
        if (shields.isEmpty()) return null
        val arr = BooleanArray(BOARD_CELLS)
        for (p in shields) {
            if (p.r in 0 until GRID_SIZE && p.c in 0 until GRID_SIZE) {
                arr[p.r * GRID_SIZE + p.c] = true
            }
        }
        return arr
    }

    fun buildFlatBoard(map: SectorMap): IntArray {
        val flat = IntArray(BOARD_CELLS)
        flat[0] = CELL_KORE
        flat[GRID_SIZE - 1] = CELL_HERO
        flat[(GRID_SIZE - 1) * GRID_SIZE] = CELL_HERO
        flat[BOARD_CELLS - 1] = CELL_KORE
        for (b in map.blocks) {
            val idx = b.r * GRID_SIZE + b.c
            if (idx in 0 until BOARD_CELLS && flat[idx] == CELL_EMPTY) {
                flat[idx] = CELL_BLOCK
            }
        }
        for (h in map.hazards) {
            val idx = h.r * GRID_SIZE + h.c
            if (idx in 0 until BOARD_CELLS && flat[idx] == CELL_EMPTY) {
                flat[idx] = CELL_HAZARD
            }
        }
        return flat
    }

    fun getAllMoves(flat: IntArray, player: Int): List<GameMove> {
        val moves = ArrayList<GameMove>(32)
        for (r in 0 until GRID_SIZE) {
            val base = r * GRID_SIZE
            for (c in 0 until GRID_SIZE) {
                if (flat[base + c] != player) continue
                val rMin = max(0, r - 2)
                val rMax = minOf(GRID_SIZE - 1, r + 2)
                val cMin = max(0, c - 2)
                val cMax = minOf(GRID_SIZE - 1, c + 2)
                for (nr in rMin..rMax) {
                    val nBase = nr * GRID_SIZE
                    val dr = abs(nr - r)
                    for (nc in cMin..cMax) {
                        val v = flat[nBase + nc]
                        if (v == CELL_EMPTY || v == CELL_HAZARD) {
                            val dist = max(dr, abs(nc - c))
                            if (dist in 1..2) {
                                moves.add(GameMove(r, c, nr, nc, dist))
                            }
                        }
                    }
                }
            }
        }
        return moves
    }

    fun hasAnyMove(flat: IntArray, player: Int): Boolean {
        for (r in 0 until GRID_SIZE) {
            val base = r * GRID_SIZE
            for (c in 0 until GRID_SIZE) {
                if (flat[base + c] != player) continue
                val rMin = max(0, r - 2)
                val rMax = minOf(GRID_SIZE - 1, r + 2)
                val cMin = max(0, c - 2)
                val cMax = minOf(GRID_SIZE - 1, c + 2)
                for (nr in rMin..rMax) {
                    val nBase = nr * GRID_SIZE
                    for (nc in cMin..cMax) {
                        val v = flat[nBase + nc]
                        if (v == CELL_EMPTY || v == CELL_HAZARD) return true
                    }
                }
            }
        }
        return false
    }

    /**
     * Applies [move] onto a copy of [flat], honoring clone/jump, conversions, hazards, and shields.
     */
    fun applyMoveCopy(
        flat: IntArray,
        move: GameMove,
        player: Int,
        shields: BooleanArray? = null
    ): IntArray {
        val next = flat.copyOf()
        applyMoveInPlace(next, move, player, shields?.copyOf())
        return next
    }

    fun applyMoveInPlace(
        flat: IntArray,
        move: GameMove,
        player: Int,
        shields: BooleanArray? = null
    ) {
        val srcIdx = move.r1 * GRID_SIZE + move.c1
        val dstIdx = move.r2 * GRID_SIZE + move.c2
        val hitHazard = flat[dstIdx] == CELL_HAZARD
        if (move.distance == 2) {
            flat[srcIdx] = CELL_EMPTY
            if (shields != null) shields[srcIdx] = false
        }
        flat[dstIdx] = player

        if (hitHazard) {
            for (dir in ORTHO_DIRS) {
                val nr = move.r2 + dir[0]
                val nc = move.c2 + dir[1]
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE) {
                    val nIdx = nr * GRID_SIZE + nc
                    val v = flat[nIdx]
                    if (v == CELL_HERO || v == CELL_KORE) {
                        if (shields != null && shields[nIdx]) {
                            shields[nIdx] = false
                        } else {
                            flat[nIdx] = CELL_EMPTY
                        }
                    }
                }
            }
        } else {
            val opp = if (player == CELL_HERO) CELL_KORE else CELL_HERO
            val rMin = max(0, move.r2 - 1)
            val rMax = minOf(GRID_SIZE - 1, move.r2 + 1)
            val cMin = max(0, move.c2 - 1)
            val cMax = minOf(GRID_SIZE - 1, move.c2 + 1)
            for (nr in rMin..rMax) {
                val nBase = nr * GRID_SIZE
                for (nc in cMin..cMax) {
                    val nIdx = nBase + nc
                    if (flat[nIdx] == opp) {
                        if (shields != null && shields[nIdx]) {
                            shields[nIdx] = false
                        } else {
                            flat[nIdx] = player
                        }
                    }
                }
            }
        }
    }

    fun countPiece(flat: IntArray, target: Int): Int {
        var total = 0
        for (i in 0 until BOARD_CELLS) {
            if (flat[i] == target) total++
        }
        return total
    }

    fun countLandable(flat: IntArray): Int {
        var total = 0
        for (i in 0 until BOARD_CELLS) {
            val v = flat[i]
            if (v == CELL_EMPTY || v == CELL_HAZARD) total++
        }
        return total
    }

    /**
     * Normalized 108-element input tensor from [perspective]'s point of view.
     */
    fun extractFeatures(
        flat: IntArray,
        perspective: Int,
        shields: BooleanArray? = null
    ): FloatArray {
        val opp = if (perspective == CELL_HERO) CELL_KORE else CELL_HERO
        val out = FloatArray(INPUT_SIZE)

        var myCount = 0
        var oppCount = 0
        var myEdge = 0
        var oppEdge = 0
        var myCorner = 0
        var oppCorner = 0
        var myShield = 0
        var oppShield = 0
        var hazardAdvantage = 0
        var landableCount = 0
        var myMoves = 0
        var oppMoves = 0
        var myClones = 0
        var oppClones = 0

        for (r in 0 until GRID_SIZE) {
            val base = r * GRID_SIZE
            val onEdgeR = r == 0 || r == GRID_SIZE - 1
            for (c in 0 until GRID_SIZE) {
                val idx = base + c
                val v = flat[idx]
                val onEdge = onEdgeR || c == 0 || c == GRID_SIZE - 1
                val onCorner = onEdgeR && (c == 0 || c == GRID_SIZE - 1)

                when (v) {
                    perspective -> {
                        out[idx] = 1f
                        myCount++
                        if (onEdge) myEdge++
                        if (onCorner) myCorner++
                        if (shields != null && shields[idx]) myShield++
                        val (m, cl) = countLocalMobility(flat, r, c)
                        myMoves += m
                        myClones += cl
                    }
                    opp -> {
                        out[idx] = -1f
                        oppCount++
                        if (onEdge) oppEdge++
                        if (onCorner) oppCorner++
                        if (shields != null && shields[idx]) oppShield++
                        val (m, cl) = countLocalMobility(flat, r, c)
                        oppMoves += m
                        oppClones += cl
                    }
                    CELL_BLOCK -> out[BOARD_CELLS + idx] = -1f
                    CELL_HAZARD -> {
                        out[BOARD_CELLS + idx] = 1f
                        landableCount++
                        for (dir in ORTHO_DIRS) {
                            val nr = r + dir[0]
                            val nc = c + dir[1]
                            if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE) {
                                val nv = flat[nr * GRID_SIZE + nc]
                                if (nv == opp) hazardAdvantage++
                                else if (nv == perspective) hazardAdvantage--
                            }
                        }
                    }
                    CELL_EMPTY -> landableCount++
                }
            }
        }

        val off = BOARD_CELLS * 2
        val totalPlayable = (myCount + oppCount + landableCount).coerceAtLeast(1)
        out[off + 0] = (myCount - oppCount) / 49f
        out[off + 1] = (myMoves.coerceAtMost(120)) / 120f
        out[off + 2] = (oppMoves.coerceAtMost(120)) / 120f
        out[off + 3] = (myClones.coerceAtMost(49)) / 49f
        out[off + 4] = (oppClones.coerceAtMost(49)) / 49f
        out[off + 5] = (myEdge - oppEdge) / 24f
        out[off + 6] = (myCorner - oppCorner) / 4f
        out[off + 7] = hazardAdvantage.coerceIn(-12, 12) / 12f
        out[off + 8] = (myShield - oppShield) / 4f
        out[off + 9] = (myCount + oppCount).toFloat() / totalPlayable.toFloat()
        return out
    }

    private fun countLocalMobility(flat: IntArray, r: Int, c: Int): Pair<Int, Int> {
        var total = 0
        var clones = 0
        val rMin = max(0, r - 2)
        val rMax = minOf(GRID_SIZE - 1, r + 2)
        val cMin = max(0, c - 2)
        val cMax = minOf(GRID_SIZE - 1, c + 2)
        for (nr in rMin..rMax) {
            val nBase = nr * GRID_SIZE
            val dr = abs(nr - r)
            for (nc in cMin..cMax) {
                val v = flat[nBase + nc]
                if (v == CELL_EMPTY || v == CELL_HAZARD) {
                    val dist = max(dr, abs(nc - c))
                    if (dist in 1..2) {
                        total++
                        if (dist == 1) clones++
                    }
                }
            }
        }
        return total to clones
    }

    fun choosePersonalityBotMove(
        flat: IntArray,
        moves: List<GameMove>,
        player: Int,
        personality: AiPersonality,
        rng: Random = Random
    ): GameMove {
        if (moves.size == 1) return moves[0]
        val opp = if (player == CELL_HERO) CELL_KORE else CELL_HERO
        var best = moves[0]
        var bestScore = Double.NEGATIVE_INFINITY

        for (move in moves) {
            val landingHazard = flat[move.r2 * GRID_SIZE + move.c2] == CELL_HAZARD
            var captures = 0
            var friendlyNeighbors = 0
            var emptyNeighbors = 0
            var hazardEnemyHits = 0
            var hazardFriendHits = 0

            val rMin = max(0, move.r2 - 1)
            val rMax = minOf(GRID_SIZE - 1, move.r2 + 1)
            val cMin = max(0, move.c2 - 1)
            val cMax = minOf(GRID_SIZE - 1, move.c2 + 1)
            for (nr in rMin..rMax) {
                val nBase = nr * GRID_SIZE
                for (nc in cMin..cMax) {
                    if (nr == move.r2 && nc == move.c2) continue
                    val cell = flat[nBase + nc]
                    val isOrtho = nr == move.r2 || nc == move.c2
                    if (cell == opp) {
                        captures++
                        if (isOrtho) hazardEnemyHits++
                    } else if (cell == player) {
                        friendlyNeighbors++
                        if (isOrtho) hazardFriendHits++
                    } else if (cell == CELL_EMPTY) {
                        emptyNeighbors++
                    }
                }
            }

            val edgeBonus = if (move.r2 == 0 || move.r2 == GRID_SIZE - 1 || move.c2 == 0 || move.c2 == GRID_SIZE - 1) 1.0 else 0.0
            val cornerBonus = if (isCornerCell(move.r2, move.c2)) 2.0 else 0.0
            val netHazard = (hazardEnemyHits - hazardFriendHits).toDouble()

            val score = when (personality) {
                AiPersonality.MIMIC -> (if (move.distance == 1) 4.5 else -1.0) + captures * 1.8 + friendlyNeighbors * 1.2 + netHazard
                AiPersonality.HUNTER -> captures * 4.0 + (if (move.distance == 2 && captures >= 2) 2.5 else if (move.distance == 1) 1.0 else 0.0) +
                    if (landingHazard) netHazard * 2.5 else 0.0
                AiPersonality.WARDEN -> captures * 1.8 + (if (move.distance == 1) 2.0 else 0.0) + friendlyNeighbors * 1.5 +
                    edgeBonus + cornerBonus - emptyNeighbors * 0.4 - (if (landingHazard) 3.0 else 0.0)
                AiPersonality.TRICKSTER -> (if (landingHazard) 4.5 + netHazard * 3.0 else 0.0) +
                    captures * 2.2 + (if (move.distance == 2) 1.8 else 0.5) + rng.nextDouble(0.0, 2.5)
                AiPersonality.NEURAL -> captures * 2.0 + (if (move.distance == 1) 1.5 else 0.0)
            } + rng.nextDouble(0.0, 0.05)

            if (score > bestScore) {
                bestScore = score
                best = move
            }
        }
        return best
    }
}
