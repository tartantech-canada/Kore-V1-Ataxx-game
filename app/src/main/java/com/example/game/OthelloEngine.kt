package com.example.game

import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

const val OTHELLO_SIZE = 8

/**
 * Pure-Kotlin 8x8 Othello (Reversi) rules engine and alpha-beta computer opponent
 * powering the 7th challenge in Puzzle mode.
 */
object OthelloEngine {

    private val DIRS = arrayOf(
        intArrayOf(-1, -1), intArrayOf(-1, 0), intArrayOf(-1, 1),
        intArrayOf(0, -1),                     intArrayOf(0, 1),
        intArrayOf(1, -1),  intArrayOf(1, 0),  intArrayOf(1, 1)
    )

    // Classic positional evaluation table for 8x8 Othello
    private val POS_WEIGHTS = arrayOf(
        intArrayOf(120, -20,  20,   5,   5,  20, -20, 120),
        intArrayOf(-20, -40,  -5,  -5,  -5,  -5, -40, -20),
        intArrayOf( 20,  -5,  15,   3,   3,  15,  -5,  20),
        intArrayOf(  5,  -5,   3,   3,   3,   3,  -5,   5),
        intArrayOf(  5,  -5,   3,   3,   3,   3,  -5,   5),
        intArrayOf( 20,  -5,  15,   3,   3,  15,  -5,  20),
        intArrayOf(-20, -40,  -5,  -5,  -5,  -5, -40, -20),
        intArrayOf(120, -20,  20,   5,   5,  20, -20, 120)
    )

    fun initialBoard(): List<List<Int>> {
        val grid = MutableList(OTHELLO_SIZE) { MutableList(OTHELLO_SIZE) { CELL_EMPTY } }
        grid[3][3] = CELL_KORE
        grid[3][4] = CELL_HERO
        grid[4][3] = CELL_HERO
        grid[4][4] = CELL_KORE
        return grid
    }

    fun opponentOf(player: Int): Int = if (player == CELL_HERO) CELL_KORE else CELL_HERO

    fun getFlippedCells(
        board: List<List<Int>>,
        r: Int,
        c: Int,
        player: Int
    ): List<GridPos> {
        if (r !in 0 until OTHELLO_SIZE || c !in 0 until OTHELLO_SIZE) return emptyList()
        if (board[r][c] != CELL_EMPTY) return emptyList()
        val opp = opponentOf(player)
        val flipped = mutableListOf<GridPos>()

        for (dir in DIRS) {
            var nr = r + dir[0]
            var nc = c + dir[1]
            val line = mutableListOf<GridPos>()
            while (nr in 0 until OTHELLO_SIZE && nc in 0 until OTHELLO_SIZE && board[nr][nc] == opp) {
                line.add(GridPos(nr, nc))
                nr += dir[0]
                nc += dir[1]
            }
            if (line.isNotEmpty() &&
                nr in 0 until OTHELLO_SIZE &&
                nc in 0 until OTHELLO_SIZE &&
                board[nr][nc] == player
            ) {
                flipped.addAll(line)
            }
        }
        return flipped
    }

    /**
     * Returns every legal placement mapped to the number of opponent discs it would flip.
     */
    fun getValidMoves(board: List<List<Int>>, player: Int): Map<GridPos, Int> {
        val moves = mutableMapOf<GridPos, Int>()
        for (r in 0 until OTHELLO_SIZE) {
            for (c in 0 until OTHELLO_SIZE) {
                if (board[r][c] != CELL_EMPTY) continue
                val flips = getFlippedCells(board, r, c, player)
                if (flips.isNotEmpty()) {
                    moves[GridPos(r, c)] = flips.size
                }
            }
        }
        return moves
    }

    fun hasValidMove(board: List<List<Int>>, player: Int): Boolean {
        for (r in 0 until OTHELLO_SIZE) {
            for (c in 0 until OTHELLO_SIZE) {
                if (board[r][c] == CELL_EMPTY && getFlippedCells(board, r, c, player).isNotEmpty()) {
                    return true
                }
            }
        }
        return false
    }

    fun applyMove(
        board: List<List<Int>>,
        r: Int,
        c: Int,
        player: Int
    ): Pair<List<List<Int>>, Set<GridPos>> {
        val flips = getFlippedCells(board, r, c, player)
        if (flips.isEmpty()) return board to emptySet()
        val grid = board.map { it.toMutableList() }.toMutableList()
        grid[r][c] = player
        for (p in flips) {
            grid[p.r][p.c] = player
        }
        return grid to flips.toSet()
    }

    fun chooseBestMove(
        board: List<List<Int>>,
        player: Int,
        diffLevel: Int = 4,
        rng: Random = Random.Default
    ): GridPos? {
        val valid = getValidMoves(board, player)
        if (valid.isEmpty()) return null
        if (valid.size == 1) return valid.keys.first()

        val level = diffLevel.coerceIn(0, DIFF_NAMES.lastIndex)
        // Lower levels mix in more casual moves; higher levels run deeper alpha-beta search
        val randomChance = when {
            level <= 0 -> 0.45
            level <= 2 -> 0.20
            level <= 4 -> 0.08
            else -> 0.0
        }
        if (randomChance > 0.0 && rng.nextDouble() < randomChance) {
            return valid.keys.elementAt(rng.nextInt(valid.size))
        }

        val depth = when {
            level <= 1 -> 1
            level <= 4 -> 2
            else -> 3
        }

        var bestMove: GridPos? = null
        var bestScore = Int.MIN_VALUE
        var alpha = Int.MIN_VALUE / 2
        val beta = Int.MAX_VALUE / 2

        val orderedMoves = valid.keys.sortedByDescending { POS_WEIGHTS[it.r][it.c] }
        for (move in orderedMoves) {
            val (nextBoard, _) = applyMove(board, move.r, move.c, player)
            val score = alphabeta(
                board = nextBoard,
                currentPlayer = opponentOf(player),
                maximizingPlayer = player,
                depth = depth - 1,
                alphaInit = alpha,
                betaInit = beta,
                passedLast = false
            )
            val jitter = if (level < 6) rng.nextInt(0, 6) else 0
            if (score + jitter > bestScore) {
                bestScore = score + jitter
                bestMove = move
            }
            alpha = max(alpha, score)
        }
        return bestMove ?: valid.keys.first()
    }

    private fun alphabeta(
        board: List<List<Int>>,
        currentPlayer: Int,
        maximizingPlayer: Int,
        depth: Int,
        alphaInit: Int,
        betaInit: Int,
        passedLast: Boolean
    ): Int {
        if (depth <= 0) return evaluate(board, maximizingPlayer)

        val moves = getValidMoves(board, currentPlayer)
        if (moves.isEmpty()) {
            if (passedLast) {
                // Terminal: score strongly by final piece differential
                val myCount = countPieces(board, maximizingPlayer)
                val oppCount = countPieces(board, opponentOf(maximizingPlayer))
                val diff = myCount - oppCount
                return when {
                    diff > 0 -> 10_000 + diff * 10
                    diff < 0 -> -10_000 + diff * 10
                    else -> 0
                }
            }
            return alphabeta(
                board = board,
                currentPlayer = opponentOf(currentPlayer),
                maximizingPlayer = maximizingPlayer,
                depth = depth - 1,
                alphaInit = alphaInit,
                betaInit = betaInit,
                passedLast = true
            )
        }

        var alpha = alphaInit
        var beta = betaInit
        val isMax = currentPlayer == maximizingPlayer

        if (isMax) {
            var value = Int.MIN_VALUE / 2
            for (move in moves.keys) {
                val (nextBoard, _) = applyMove(board, move.r, move.c, currentPlayer)
                val score = alphabeta(nextBoard, opponentOf(currentPlayer), maximizingPlayer, depth - 1, alpha, beta, false)
                value = max(value, score)
                alpha = max(alpha, value)
                if (alpha >= beta) break
            }
            return value
        } else {
            var value = Int.MAX_VALUE / 2
            for (move in moves.keys) {
                val (nextBoard, _) = applyMove(board, move.r, move.c, currentPlayer)
                val score = alphabeta(nextBoard, opponentOf(currentPlayer), maximizingPlayer, depth - 1, alpha, beta, false)
                value = min(value, score)
                beta = min(beta, value)
                if (alpha >= beta) break
            }
            return value
        }
    }

    private fun evaluate(board: List<List<Int>>, player: Int): Int {
        val opp = opponentOf(player)
        var positional = 0
        var myCount = 0
        var oppCount = 0

        for (r in 0 until OTHELLO_SIZE) {
            for (c in 0 until OTHELLO_SIZE) {
                val cell = board[r][c]
                if (cell == player) {
                    myCount++
                    positional += POS_WEIGHTS[r][c]
                } else if (cell == opp) {
                    oppCount++
                    positional -= POS_WEIGHTS[r][c]
                }
            }
        }

        val total = myCount + oppCount
        val mobility = (getValidMoves(board, player).size - getValidMoves(board, opp).size) * 6
        val parity = if (total >= 50) (myCount - oppCount) * 8 else (myCount - oppCount)
        return positional + mobility + parity
    }

    private fun countPieces(board: List<List<Int>>, target: Int): Int {
        var total = 0
        for (row in board) {
            for (cell in row) {
                if (cell == target) total++
            }
        }
        return total
    }
}
