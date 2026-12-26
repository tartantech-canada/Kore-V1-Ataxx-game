package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.multiplayer.PublicRoomListing

const val GRID_SIZE = 7
const val CELL_EMPTY = 0
const val CELL_HERO = 1
const val CELL_KORE = 2
const val CELL_BLOCK = 3
const val CELL_HAZARD = 4 // Volatile Plasma Mine: clears 4 orthogonal neighbors on landing

// Numbered difficulty levels (1–8)
val DIFF_NAMES = listOf("1", "2", "3", "4", "5", "6", "7", "8")

enum class BoardTheme(val label: String) {
    TERMINAL("Terminal"),
    OBSIDIAN("Obsidian"),
    PIXEL("Pixel"),
    TIMBER("Timber")
}

enum class PieceStyle(val label: String) {
    ORB("Orb"),
    CORE("Core"),
    PRISM("Prism"),
    PIXEL("8-Bit")
}

enum class AiPersonality(val label: String, val tag: String) {
    MIMIC("Mimic", "Cloner"),
    HUNTER("Hunter", "Leaper"),
    WARDEN("Warden", "Guard"),
    TRICKSTER("Trickster", "Chaos"),
    NEURAL("Neural", "Deep RL")
}

enum class PieceAbility {
    PULSE,
    SHIELD
}

data class PaletteOption(
    val color: Color,
    val name: String
)

val GAME_PALETTE = listOf(
    PaletteOption(Color(0xFF00E5FF), "Cyan"),
    PaletteOption(Color(0xFF3B82F6), "Blue"),
    PaletteOption(Color(0xFFEF4444), "Red"),
    PaletteOption(Color(0xFF22C55E), "Green"),
    PaletteOption(Color(0xFFF59E0B), "Amber"),
    PaletteOption(Color(0xFFDB2777), "Pink"),
    PaletteOption(Color(0xFFE5E7EB), "Silver")
)

data class GridPos(val r: Int, val c: Int)

data class GameMove(val r1: Int, val c1: Int, val r2: Int, val c2: Int, val distance: Int)

enum class MapPack {
    ALL,
    SECTOR,
    ARCADE_19,
    SPECIAL
}

enum class MoveAnimKind {
    NONE,
    CLONE,
    JUMP,
    HAZARD_BLAST,
    PULSE,
    SHIELD
}

data class SectorMap(
    val name: String,
    val blocks: List<GridPos>,
    val hazards: List<GridPos> = emptyList(),
    val category: MapPack = MapPack.SECTOR
)

/**
 * Deduplicated board catalog — every single board has a unique (blocks, hazards) signature.
 * Original duplicates (Open Grid, Center Dot, Twin Gates, Inner Ring) have been consolidated cleanly.
 */
private val RAW_SECTOR_MAPS: List<SectorMap> = listOf(
    SectorMap("Standard (Classic)", emptyList(), category = MapPack.SECTOR),
    SectorMap("Center Spot", listOf(GridPos(3, 3)), category = MapPack.SECTOR),
    SectorMap(
        "The Cross",
        listOf(
            GridPos(1, 3), GridPos(2, 3), GridPos(3, 3), GridPos(4, 3), GridPos(5, 3),
            GridPos(3, 1), GridPos(3, 2), GridPos(3, 4), GridPos(3, 5)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Vertical Line",
        listOf(
            GridPos(3, 0), GridPos(3, 1), GridPos(3, 2), GridPos(3, 3),
            GridPos(3, 4), GridPos(3, 5), GridPos(3, 6)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Horizontal Line",
        listOf(
            GridPos(0, 3), GridPos(1, 3), GridPos(2, 3), GridPos(3, 3),
            GridPos(4, 3), GridPos(5, 3), GridPos(6, 3)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Four Corners",
        listOf(GridPos(1, 1), GridPos(1, 5), GridPos(5, 1), GridPos(5, 5)),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Diamond Wall",
        listOf(
            GridPos(0, 3), GridPos(3, 0), GridPos(3, 6), GridPos(6, 3),
            GridPos(1, 2), GridPos(1, 4), GridPos(5, 2), GridPos(5, 4),
            GridPos(2, 1), GridPos(4, 1), GridPos(2, 5), GridPos(4, 5)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "The Gate",
        listOf(GridPos(0, 3), GridPos(1, 3), GridPos(5, 3), GridPos(6, 3)),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Twin Towers",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(2, 1), GridPos(2, 2),
            GridPos(4, 4), GridPos(4, 5), GridPos(5, 4), GridPos(5, 5)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Hourglass",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 4), GridPos(1, 5),
            GridPos(5, 1), GridPos(5, 2), GridPos(5, 4), GridPos(5, 5)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Solid Square",
        listOf(
            GridPos(2, 2), GridPos(2, 3), GridPos(2, 4),
            GridPos(3, 2), GridPos(3, 3), GridPos(3, 4),
            GridPos(4, 2), GridPos(4, 3), GridPos(4, 4)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Clover",
        listOf(GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4), GridPos(3, 3)),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Outer Barrier",
        listOf(
            GridPos(0, 1), GridPos(0, 5), GridPos(1, 0), GridPos(1, 6),
            GridPos(5, 0), GridPos(5, 6), GridPos(6, 1), GridPos(6, 5)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Floating Islands",
        listOf(
            GridPos(0, 2), GridPos(0, 4), GridPos(2, 0), GridPos(2, 6),
            GridPos(4, 0), GridPos(4, 6), GridPos(6, 2), GridPos(6, 4)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Square Ring",
        listOf(
            GridPos(2, 2), GridPos(2, 3), GridPos(2, 4),
            GridPos(3, 2), GridPos(3, 4),
            GridPos(4, 2), GridPos(4, 3), GridPos(4, 4)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Chessboard Grid",
        listOf(
            GridPos(1, 1), GridPos(1, 3), GridPos(1, 5),
            GridPos(3, 1), GridPos(3, 3), GridPos(3, 5),
            GridPos(5, 1), GridPos(5, 3), GridPos(5, 5)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Orbital Space",
        listOf(
            GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4),
            GridPos(0, 3), GridPos(6, 3), GridPos(3, 0), GridPos(3, 6)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Spiral Path",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 3), GridPos(1, 4), GridPos(1, 5),
            GridPos(2, 5), GridPos(3, 5), GridPos(4, 5), GridPos(5, 5),
            GridPos(5, 4), GridPos(5, 3), GridPos(5, 2), GridPos(5, 1),
            GridPos(4, 1), GridPos(3, 1), GridPos(3, 2), GridPos(3, 3)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "H-Sector",
        listOf(
            GridPos(1, 1), GridPos(2, 1), GridPos(3, 1), GridPos(4, 1), GridPos(5, 1),
            GridPos(1, 5), GridPos(2, 5), GridPos(3, 5), GridPos(4, 5), GridPos(5, 5),
            GridPos(3, 2), GridPos(3, 3), GridPos(3, 4)
        ),
        category = MapPack.SECTOR
    ),
    SectorMap(
        "Walled Maze",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 3), GridPos(1, 5),
            GridPos(2, 1), GridPos(3, 1), GridPos(3, 3), GridPos(3, 4),
            GridPos(3, 5), GridPos(4, 5), GridPos(5, 1), GridPos(5, 3),
            GridPos(5, 4), GridPos(5, 5)
        ),
        category = MapPack.SECTOR
    )
)

// Unique Ataxx Arcade layouts (4 exact duplicates of Sector Maps removed)
private val RAW_ATAXX_MAPS: List<SectorMap> = listOf(
    SectorMap(
        "Ataxx · Four Posts",
        listOf(GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4)),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Crossbar",
        listOf(GridPos(1, 3), GridPos(3, 1), GridPos(3, 3), GridPos(3, 5), GridPos(5, 3)),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Side Pillars",
        listOf(
            GridPos(2, 1), GridPos(3, 1), GridPos(4, 1),
            GridPos(2, 5), GridPos(3, 5), GridPos(4, 5)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Diagonal Lock",
        listOf(GridPos(1, 1), GridPos(2, 2), GridPos(4, 4), GridPos(5, 5)),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Center Bar",
        listOf(GridPos(3, 1), GridPos(3, 2), GridPos(3, 3), GridPos(3, 4), GridPos(3, 5)),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Diamond Core",
        listOf(GridPos(2, 3), GridPos(3, 2), GridPos(3, 4), GridPos(4, 3)),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Corner Guards",
        listOf(
            GridPos(1, 1), GridPos(1, 5), GridPos(5, 1), GridPos(5, 5),
            GridPos(3, 3)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Split Chambers",
        listOf(
            GridPos(2, 0), GridPos(2, 1), GridPos(2, 5), GridPos(2, 6),
            GridPos(4, 0), GridPos(4, 1), GridPos(4, 5), GridPos(4, 6)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · X-Barrier",
        listOf(
            GridPos(1, 1), GridPos(1, 5), GridPos(2, 2), GridPos(2, 4),
            GridPos(3, 3),
            GridPos(4, 2), GridPos(4, 4), GridPos(5, 1), GridPos(5, 5)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Double Cross",
        listOf(
            GridPos(1, 2), GridPos(1, 4), GridPos(2, 1), GridPos(2, 5),
            GridPos(4, 1), GridPos(4, 5), GridPos(5, 2), GridPos(5, 4)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Fortress",
        listOf(
            GridPos(1, 2), GridPos(1, 3), GridPos(1, 4),
            GridPos(2, 1), GridPos(3, 1), GridPos(4, 1),
            GridPos(2, 5), GridPos(3, 5), GridPos(4, 5),
            GridPos(5, 2), GridPos(5, 3), GridPos(5, 4)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Pinwheel",
        listOf(
            GridPos(0, 3), GridPos(1, 3), GridPos(2, 1), GridPos(2, 2),
            GridPos(4, 4), GridPos(4, 5), GridPos(5, 3), GridPos(6, 3)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Checkers",
        listOf(
            GridPos(1, 2), GridPos(1, 4), GridPos(2, 3),
            GridPos(3, 1), GridPos(3, 3), GridPos(3, 5),
            GridPos(4, 3), GridPos(5, 2), GridPos(5, 4)
        ),
        category = MapPack.ARCADE_19
    ),
    SectorMap(
        "Ataxx · Grand Vault",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 4), GridPos(1, 5),
            GridPos(3, 0), GridPos(3, 2), GridPos(3, 4), GridPos(3, 6),
            GridPos(5, 1), GridPos(5, 2), GridPos(5, 4), GridPos(5, 5)
        ),
        category = MapPack.ARCADE_19
    )
)

// New custom board shapes, asymmetric arenas & volatile Hazard maps
private val RAW_SPECIAL_MAPS: List<SectorMap> = listOf(
    SectorMap(
        "Hazard Core",
        blocks = listOf(GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4)),
        hazards = listOf(GridPos(3, 3)),
        category = MapPack.SPECIAL
    ),
    SectorMap(
        "Minefield Cross",
        blocks = emptyList(),
        hazards = listOf(GridPos(1, 3), GridPos(3, 1), GridPos(3, 3), GridPos(3, 5), GridPos(5, 3)),
        category = MapPack.SPECIAL
    ),
    SectorMap(
        "Octagon Reactor",
        blocks = listOf(
            GridPos(0, 1), GridPos(1, 0), GridPos(0, 5), GridPos(1, 6),
            GridPos(5, 0), GridPos(6, 1), GridPos(5, 6), GridPos(6, 5)
        ),
        hazards = listOf(GridPos(2, 3), GridPos(4, 3)),
        category = MapPack.SPECIAL
    ),
    SectorMap(
        "Canyon Rift",
        blocks = listOf(
            GridPos(2, 0), GridPos(2, 1), GridPos(2, 2),
            GridPos(4, 4), GridPos(4, 5), GridPos(4, 6)
        ),
        hazards = listOf(GridPos(3, 2), GridPos(3, 4)),
        category = MapPack.SPECIAL
    ),
    SectorMap(
        "Asym Citadel",
        blocks = listOf(
            GridPos(1, 2), GridPos(1, 3), GridPos(2, 2),
            GridPos(4, 3), GridPos(4, 4), GridPos(5, 4),
            GridPos(3, 0), GridPos(3, 5)
        ),
        hazards = listOf(GridPos(2, 4), GridPos(4, 2)),
        category = MapPack.SPECIAL
    ),
    SectorMap(
        "Twin Detonators",
        blocks = listOf(GridPos(0, 3), GridPos(3, 3), GridPos(6, 3)),
        hazards = listOf(GridPos(2, 1), GridPos(2, 5), GridPos(4, 1), GridPos(4, 5)),
        category = MapPack.SPECIAL
    ),
    SectorMap(
        "Asym Canyon",
        blocks = listOf(
            GridPos(0, 2), GridPos(1, 2), GridPos(2, 3),
            GridPos(3, 4), GridPos(5, 1), GridPos(5, 2), GridPos(6, 2)
        ),
        hazards = listOf(GridPos(1, 4), GridPos(4, 3)),
        category = MapPack.SPECIAL
    )
)

fun SectorMap.layoutSignature(): String {
    val b = blocks.map { it.r * GRID_SIZE + it.c }.toSortedSet().joinToString(",")
    val h = hazards.map { it.r * GRID_SIZE + it.c }.toSortedSet().joinToString(",")
    return "$b|$h"
}

val ALL_MAPS: List<SectorMap> = (RAW_SECTOR_MAPS + RAW_ATAXX_MAPS + RAW_SPECIAL_MAPS)
    .distinctBy { it.layoutSignature() }

val SECTOR_MAPS: List<SectorMap> = ALL_MAPS.filter { it.category == MapPack.SECTOR }
val ATAXX_ARCADE_MAPS: List<SectorMap> = ALL_MAPS.filter { it.category == MapPack.ARCADE_19 }
val SPECIAL_MAPS: List<SectorMap> = ALL_MAPS.filter { it.category == MapPack.SPECIAL }

object KoreOraclePhrases {
    val intro = listOf(
        "FATE SPINS ITS SILVER THREAD... LET US PLAY!",
        "I HAVE SEEN THIS GRID IN A STARLIT POOL.",
        "SHALL I DUST THE VOID WITH PIXIE FIRE?",
        "WELCOME TO MY SACRED GLADE. WATCH THE ROOTS.",
        "THE STARDUST REVEALS A CURIOUS PATHWAY..."
    )
    val capture = listOf(
        "POOF! METAMORPHOSIS COMPLETE!",
        "A LITTLE GLIMMER FOR MY JAR.",
        "YOU DRIFTED TOO CLOSE TO THE FAIRY RING.",
        "THE SPIRITS WHISPER... THIS BELONGS TO KORE.",
        "WILD GLOW-WORMS CONVERGING!"
    )
    val loseNodes = listOf(
        "OH! MY SPARKLES ARE DRIFTING AWAY!",
        "A DEFT LEAP, MORTAL TRAVELLER.",
        "A RIPPLE IN THE DIVINE DESIGN...",
        "THE WINDS TURN. YOU PLAY WITTY TRICKS.",
        "MY FLOWER PETALS SCATTER UNDERFOOT!"
    )
    val hazard = listOf(
        "BOOM! THE CORE DETONATED!",
        "SHOCKWAVE ACROSS THE GRID!",
        "VOLATILE ENERGY CLEARED THE FIELD!"
    )
    val shield = listOf(
        "AEGIS LOCKED! CONVERSION DEFLECTED!",
        "A GOLDEN BARRIER HOLDS FIRM."
    )
    val pulse = listOf(
        "NOVA PULSE! CROSSWAVE DEPLOYED!",
        "RESONANCE FLIPPED THEIR LINE!"
    )
    val playerTurn = listOf(
        "WHERE WILL THE FOREST PATH LEAD YOU?",
        "DO YOU HEAR THE STARDUST SINGING?",
        "THE TAROT TURNS... YOUR DESTINY AWAITS.",
        "A SINGLE STEP CAN CHANGE THE MOON."
    )
    val aiThinking = listOf(
        "PEERING INTO THE REFLECTING POOL...",
        "SOWING SEEDS OF FEY MAGIC...",
        "CHARMING THE NEIGHBORING SPARKS...",
        "LET THE CRYSTAL BALL DEFINE..."
    )
    val endWin = listOf(
        "THE WOODS RECLAIM ALL IN TIME.",
        "A BEAUTIFUL DREAM. GOODNIGHT, MORTAL.",
        "YOU PLUCKED MY FLOWERS, SO I TOOK THE LIGHT."
    )
    val endLose = listOf(
        "A SHINING MIRACLE TRICKED MY EYE!",
        "THE FATES ESCAPED MY GRASP... UNTIL TOMORROW.",
        "GO WITH MY FAIRY BLESSING, NOBLE VISITOR."
    )
}

enum class MenuTab {
    CLASSIC,
    PASS_PLAY,
    PUZZLE,
    ARCADE,
    ONLINE,
    PROTOCOL
}

enum class GameMode {
    CLASSIC,
    PASS_PLAY,
    PUZZLE,
    ARCADE,
    ONLINE
}

enum class GameScreen {
    MENU,
    PLAYING,
    RESULTS
}

enum class OnlineStatus {
    IDLE,
    CONNECTING,
    HOSTING_WAIT,
    JOINING,
    IN_MATCH,
    OPPONENT_LEFT,
    ERROR
}

enum class OracleCategory {
    INTRO,
    CAPTURE,
    LOSE_NODES,
    HAZARD,
    SHIELD,
    PULSE,
    PLAYER_TURN,
    AI_THINKING,
    END_WIN,
    END_LOSE
}

fun isCornerCell(r: Int, c: Int): Boolean {
    return (r == 0 && c == 0) ||
        (r == 0 && c == GRID_SIZE - 1) ||
        (r == GRID_SIZE - 1 && c == 0) ||
        (r == GRID_SIZE - 1 && c == GRID_SIZE - 1)
}

fun emptyBoard(): List<List<Int>> = List(GRID_SIZE) { List(GRID_SIZE) { CELL_EMPTY } }

data class GameUiState(
    val screen: GameScreen = GameScreen.MENU,
    val menuTab: MenuTab = MenuTab.CLASSIC,
    val gameMode: GameMode = GameMode.CLASSIC,
    val boardTheme: BoardTheme = BoardTheme.TERMINAL,
    val pieceStyle: PieceStyle = PieceStyle.CORE,
    val aiPersonality: AiPersonality = AiPersonality.HUNTER,
    val mapPack: MapPack = MapPack.ALL,
    val heroColorIndex: Int = 0, // Electric Cyan
    val koreColorIndex: Int = 5, // Luminous Magenta
    val startingTurn: Int = CELL_HERO,
    val currentTurn: Int = CELL_HERO,
    val currentDiff: Int = 2, // Level 3 (0-indexed)
    val currentMapIndex: Int = 0, // -1 means custom Architect map
    val isEditorVisible: Boolean = false,
    val customBlocks: Set<GridPos> = emptySet(),
    val customHazards: Set<GridPos> = emptySet(),
    val arcadeLevel: Int = 1,
    // Puzzle state
    val currentPuzzleIndex: Int = 0,
    val puzzleMovesLeft: Int = 0,
    val solvedPuzzleIds: Set<String> = emptySet(),
    // Live board state
    val board: List<List<Int>> = emptyBoard(),
    val shieldedCells: Set<GridPos> = emptySet(),
    val selectedCell: GridPos? = null,
    val validMoves: Map<GridPos, Int> = emptyMap(),
    // Abilities (1 charge per player per match)
    val armedAbility: PieceAbility? = null,
    val heroPulseReady: Boolean = true,
    val heroShieldReady: Boolean = true,
    val korePulseReady: Boolean = true,
    val koreShieldReady: Boolean = true,
    // Animation state
    val lastOriginCell: GridPos? = null,
    val lastMovedCell: GridPos? = null,
    val lastConvertedCells: Set<GridPos> = emptySet(),
    val lastBlastedCells: Set<GridPos> = emptySet(),
    val lastAnimKind: MoveAnimKind = MoveAnimKind.NONE,
    val moveVersion: Int = 0,
    val isBusy: Boolean = false,
    val heroScore: Int = 2,
    val koreScore: Int = 2,
    val oracleVisible: Boolean = false,
    val oracleText: String = "",
    // Serverless open-source MQTT multiplayer state
    val localPlayer: Int = CELL_HERO,
    val onlineStatus: OnlineStatus = OnlineStatus.IDLE,
    val onlineRoomCode: String = "",
    val joinCodeInput: String = "",
    val connectedRelayLabel: String? = null,
    val isRelayReady: Boolean = false,
    val openRooms: List<PublicRoomListing> = emptyList(),
    val onlineError: String? = null,
    // Neural deep RL telemetry & training state
    val neuralStats: NeuralStats = NeuralStats(),
    val isNeuralTraining: Boolean = false,
    val neuralTrainingProgress: Float = 0f,
    val neuralTrainingLabel: String = ""
) {
    val isOnlineMode: Boolean get() = gameMode == GameMode.ONLINE
    val isPassPlayMode: Boolean get() = gameMode == GameMode.PASS_PLAY
    val isPuzzleMode: Boolean get() = gameMode == GameMode.PUZZLE
    val isOthelloPuzzle: Boolean
        get() = isPuzzleMode && PUZZLE_CHALLENGES.getOrNull(currentPuzzleIndex)?.isOthello == true
    val isArcadeMode: Boolean get() = gameMode == GameMode.ARCADE

    val heroColor: Color get() = GAME_PALETTE[heroColorIndex].color
    val koreColor: Color get() = GAME_PALETTE[koreColorIndex].color
    val diffLabel: String get() = "LVL ${DIFF_NAMES[currentDiff.coerceIn(0, DIFF_NAMES.lastIndex)]}"
    val selectedMapLabel: String
        get() = if (currentMapIndex in ALL_MAPS.indices) ALL_MAPS[currentMapIndex].name else "Custom Architect"
    val isLocalTurn: Boolean get() = !isOnlineMode || currentTurn == localPlayer
    val activePulseReady: Boolean
        get() = if (currentTurn == CELL_KORE) korePulseReady else heroPulseReady
    val activeShieldReady: Boolean
        get() = if (currentTurn == CELL_KORE) koreShieldReady else heroShieldReady
    val localScore: Int get() = if (isOnlineMode && localPlayer == CELL_KORE) koreScore else heroScore
    val opponentScore: Int get() = if (isOnlineMode && localPlayer == CELL_KORE) heroScore else koreScore
    val isHeroWinner: Boolean
        get() = if (isOnlineMode) localScore > opponentScore else heroScore > koreScore
    val isDraw: Boolean get() = heroScore == koreScore
    val showContinueButton: Boolean get() = isArcadeMode && (heroScore > koreScore)
    val showNextPuzzleButton: Boolean
        get() = isPuzzleMode && isHeroWinner && currentPuzzleIndex < PUZZLE_CHALLENGES.lastIndex
    val abilitiesAllowed: Boolean
        get() = gameMode == GameMode.CLASSIC || gameMode == GameMode.PASS_PLAY || gameMode == GameMode.ARCADE
}
