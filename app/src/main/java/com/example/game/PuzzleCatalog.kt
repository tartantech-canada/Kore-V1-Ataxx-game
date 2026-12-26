package com.example.game

data class PuzzleChallenge(
    val id: String,
    val title: String,
    val subtitle: String,
    val maxMoves: Int,
    val layout: List<String>, // 7 rows x 7 chars: '.' empty, 'H' hero, 'K' kore, '#' block, '!' hazard
    val isOthello: Boolean = false
)

/**
 * Handcrafted tactical puzzle challenges — every single puzzle is solvable within maxMoves
 * and verified by PuzzleAndBoardsTest.
 */
val PUZZLE_CHALLENGES: List<PuzzleChallenge> = listOf(
    PuzzleChallenge(
        id = "p1_strike",
        title = "01 · First Strike",
        subtitle = "Eliminate all Kore in 1 move",
        maxMoves = 1,
        layout = listOf(
            "#######",
            "#######",
            "###K###",
            "#H.K###",
            "###K###",
            "#######",
            "#######"
        )
    ),
    PuzzleChallenge(
        id = "p2_leap",
        title = "02 · Leap Frog",
        subtitle = "Jump the gap to wipe out Kore in 1 move",
        maxMoves = 1,
        layout = listOf(
            "#######",
            "#######",
            "###K###",
            "H#.K###",
            "###K###",
            "#######",
            "#######"
        )
    ),
    PuzzleChallenge(
        id = "p3_detonator",
        title = "03 · Detonator",
        subtitle = "Trigger the Hazard mine in 1 move",
        maxMoves = 1,
        layout = listOf(
            "#######",
            "#######",
            "#H#K###",
            "##K!K##",
            "###K###",
            "#######",
            "#######"
        )
    ),
    PuzzleChallenge(
        id = "p4_pincer",
        title = "04 · Corner Pincer",
        subtitle = "Outnumber Kore in 2 moves",
        maxMoves = 2,
        layout = listOf(
            "#######",
            "#H...K#",
            "#..#..#",
            "#.....#",
            "#..#..#",
            "#H..KK#",
            "#######"
        )
    ),
    PuzzleChallenge(
        id = "p5_crossfire",
        title = "05 · Crossfire",
        subtitle = "Crack the hazard gate in 2 moves",
        maxMoves = 2,
        layout = listOf(
            "#######",
            "##H..##",
            "##.#K##",
            "#..!.K#",
            "##K#.##",
            "##..H##",
            "#######"
        )
    ),
    PuzzleChallenge(
        id = "p6_siege",
        title = "06 · Sovereign Siege",
        subtitle = "Outnumber Kore in 3 moves",
        maxMoves = 3,
        layout = listOf(
            "H..#..K",
            "...!... ",
            ".#...#.",
            "..KKK..",
            ".#...#.",
            "...!...",
            "K..#..H"
        ).map { it.trimEnd() }
    ),
    PuzzleChallenge(
        id = "p7_othello",
        title = "07 · Othello",
        subtitle = "Full 8×8 Othello match vs computer",
        maxMoves = 0,
        layout = emptyList(),
        isOthello = true
    )
)

fun parsePuzzleBoard(puzzle: PuzzleChallenge): List<List<Int>> {
    if (puzzle.isOthello) return OthelloEngine.initialBoard()
    return List(GRID_SIZE) { r ->
        val row = puzzle.layout[r]
        List(GRID_SIZE) { c ->
            when (row.getOrNull(c) ?: '#') {
                'H' -> CELL_HERO
                'K' -> CELL_KORE
                '#' -> CELL_BLOCK
                '!' -> CELL_HAZARD
                else -> CELL_EMPTY
            }
        }
    }
}
