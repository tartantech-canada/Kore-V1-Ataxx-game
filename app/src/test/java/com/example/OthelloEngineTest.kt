package com.example

import com.example.game.CELL_EMPTY
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.GridPos
import com.example.game.OTHELLO_SIZE
import com.example.game.OthelloEngine
import com.example.game.PUZZLE_CHALLENGES
import com.example.game.parsePuzzleBoard
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class OthelloEngineTest {

    @Test
    fun seventhPuzzleIsFullOthelloChallenge() {
        assertEquals(7, PUZZLE_CHALLENGES.size)
        val seventh = PUZZLE_CHALLENGES[6]
        assertEquals("p7_othello", seventh.id)
        assertTrue(seventh.isOthello)

        val board = parsePuzzleBoard(seventh)
        assertEquals(OTHELLO_SIZE, board.size)
        assertTrue(board.all { it.size == OTHELLO_SIZE })
        assertEquals(CELL_KORE, board[3][3])
        assertEquals(CELL_HERO, board[3][4])
        assertEquals(CELL_HERO, board[4][3])
        assertEquals(CELL_KORE, board[4][4])
        assertEquals(60, board.flatten().count { it == CELL_EMPTY })
    }

    @Test
    fun openingValidMovesMatchStandardOthelloRules() {
        val board = OthelloEngine.initialBoard()
        val moves = OthelloEngine.getValidMoves(board, CELL_HERO)
        val expected = setOf(
            GridPos(2, 3),
            GridPos(3, 2),
            GridPos(4, 5),
            GridPos(5, 4)
        )
        assertEquals(expected, moves.keys)
        assertTrue(moves.values.all { it == 1 })
    }

    @Test
    fun fullOthelloGameVsComputerCompletesLegally() {
        var board = OthelloEngine.initialBoard()
        var turn = CELL_HERO
        var consecutivePasses = 0
        var turns = 0

        while (consecutivePasses < 2 && turns < 70) {
            val valid = OthelloEngine.getValidMoves(board, turn)
            if (valid.isEmpty()) {
                consecutivePasses++
                turn = OthelloEngine.opponentOf(turn)
                continue
            }
            consecutivePasses = 0
            val move = if (turn == CELL_HERO) {
                valid.keys.first()
            } else {
                val aiMove = OthelloEngine.chooseBestMove(board, turn, diffLevel = 5, rng = Random(42))
                assertNotNull("Computer must return a legal move when available", aiMove)
                assertTrue("Computer move must be valid", valid.containsKey(aiMove))
                aiMove!!
            }
            val (nextBoard, flipped) = OthelloEngine.applyMove(board, move.r, move.c, turn)
            assertTrue("Move must flip at least one opponent piece", flipped.isNotEmpty())
            assertEquals(turn, nextBoard[move.r][move.c])
            board = nextBoard
            turn = OthelloEngine.opponentOf(turn)
            turns++
        }

        val heroCount = board.flatten().count { it == CELL_HERO }
        val koreCount = board.flatten().count { it == CELL_KORE }
        assertTrue("Game should finish with more than 4 discs on board", heroCount + koreCount > 4)
        assertTrue("Total discs cannot exceed 64", heroCount + koreCount <= 64)
        assertTrue("Neither player should have legal moves left", !OthelloEngine.hasValidMove(board, CELL_HERO) && !OthelloEngine.hasValidMove(board, CELL_KORE))
    }
}
