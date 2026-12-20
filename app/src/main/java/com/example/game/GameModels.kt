package com.example.game

import androidx.compose.ui.graphics.Color
import com.example.multiplayer.PublicRoomListing

const val GRID_SIZE = 7
const val CELL_EMPTY = 0
const val CELL_HERO = 1
const val CELL_KORE = 2
const val CELL_BLOCK = 3

val DIFF_NAMES = listOf("INIT", "SQRE", "KNGT", "CMDR", "LORD", "OVER", "GRND", "ORCL")

data class PaletteOption(
    val color: Color,
    val name: String
)

val GAME_PALETTE = listOf(
    PaletteOption(Color(0xFF3B82F6), "Blue"),
    PaletteOption(Color(0xFFEF4444), "Red"),
    PaletteOption(Color(0xFF22C55E), "Green"),
    PaletteOption(Color(0xFFEAB308), "Yellow"),
    PaletteOption(Color(0xFFA855F7), "Purple"),
    PaletteOption(Color(0xFFDB2777), "Pink"),
    PaletteOption(Color(0xFFFFFFFF), "White")
)

data class GridPos(val r: Int, val c: Int)

data class GameMove(val r1: Int, val c1: Int, val r2: Int, val c2: Int, val distance: Int)

enum class MapPack {
    ALL,
    SECTOR,
    ARCADE_19
}

data class SectorMap(
    val name: String,
    val blocks: List<GridPos>,
    val isArcadePack: Boolean = false
)

// Original 20 Sector Maps preserved verbatim from the initial app
val SECTOR_MAPS: List<SectorMap> = listOf(
    SectorMap("Standard (Classic)", emptyList()),
    SectorMap("Center Spot (Core)", listOf(GridPos(3, 3))),
    SectorMap(
        "The Cross",
        listOf(
            GridPos(1, 3), GridPos(2, 3), GridPos(3, 3), GridPos(4, 3), GridPos(5, 3),
            GridPos(3, 1), GridPos(3, 2), GridPos(3, 4), GridPos(3, 5)
        )
    ),
    SectorMap(
        "Vertical Line",
        listOf(
            GridPos(3, 0), GridPos(3, 1), GridPos(3, 2), GridPos(3, 3),
            GridPos(3, 4), GridPos(3, 5), GridPos(3, 6)
        )
    ),
    SectorMap(
        "Horizontal Line",
        listOf(
            GridPos(0, 3), GridPos(1, 3), GridPos(2, 3), GridPos(3, 3),
            GridPos(4, 3), GridPos(5, 3), GridPos(6, 3)
        )
    ),
    SectorMap(
        "Four Corners",
        listOf(GridPos(1, 1), GridPos(1, 5), GridPos(5, 1), GridPos(5, 5))
    ),
    SectorMap(
        "Diamond Wall",
        listOf(
            GridPos(0, 3), GridPos(3, 0), GridPos(3, 6), GridPos(6, 3),
            GridPos(1, 2), GridPos(1, 4), GridPos(5, 2), GridPos(5, 4),
            GridPos(2, 1), GridPos(4, 1), GridPos(2, 5), GridPos(4, 5)
        )
    ),
    SectorMap(
        "The Gate",
        listOf(GridPos(0, 3), GridPos(1, 3), GridPos(5, 3), GridPos(6, 3))
    ),
    SectorMap(
        "Twin Towers",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(2, 1), GridPos(2, 2),
            GridPos(4, 4), GridPos(4, 5), GridPos(5, 4), GridPos(5, 5)
        )
    ),
    SectorMap(
        "Hourglass",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 4), GridPos(1, 5),
            GridPos(5, 1), GridPos(5, 2), GridPos(5, 4), GridPos(5, 5)
        )
    ),
    SectorMap(
        "Solid Square",
        listOf(
            GridPos(2, 2), GridPos(2, 3), GridPos(2, 4),
            GridPos(3, 2), GridPos(3, 3), GridPos(3, 4),
            GridPos(4, 2), GridPos(4, 3), GridPos(4, 4)
        )
    ),
    SectorMap(
        "Clover",
        listOf(GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4), GridPos(3, 3))
    ),
    SectorMap(
        "Outer Barrier",
        listOf(
            GridPos(0, 1), GridPos(0, 5), GridPos(1, 0), GridPos(1, 6),
            GridPos(5, 0), GridPos(5, 6), GridPos(6, 1), GridPos(6, 5)
        )
    ),
    SectorMap(
        "Floating Islands",
        listOf(
            GridPos(0, 2), GridPos(0, 4), GridPos(2, 0), GridPos(2, 6),
            GridPos(4, 0), GridPos(4, 6), GridPos(6, 2), GridPos(6, 4)
        )
    ),
    SectorMap(
        "Square Ring",
        listOf(
            GridPos(2, 2), GridPos(2, 3), GridPos(2, 4),
            GridPos(3, 2), GridPos(3, 4),
            GridPos(4, 2), GridPos(4, 3), GridPos(4, 4)
        )
    ),
    SectorMap(
        "Chessboard Grid",
        listOf(
            GridPos(1, 1), GridPos(1, 3), GridPos(1, 5),
            GridPos(3, 1), GridPos(3, 3), GridPos(3, 5),
            GridPos(5, 1), GridPos(5, 3), GridPos(5, 5)
        )
    ),
    SectorMap(
        "Orbital Space",
        listOf(
            GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4),
            GridPos(0, 3), GridPos(6, 3), GridPos(3, 0), GridPos(3, 6)
        )
    ),
    SectorMap(
        "Spiral Path",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 3), GridPos(1, 4), GridPos(1, 5),
            GridPos(2, 5), GridPos(3, 5), GridPos(4, 5), GridPos(5, 5),
            GridPos(5, 4), GridPos(5, 3), GridPos(5, 2), GridPos(5, 1),
            GridPos(4, 1), GridPos(3, 1), GridPos(3, 2), GridPos(3, 3)
        )
    ),
    SectorMap(
        "H-Sector",
        listOf(
            GridPos(1, 1), GridPos(2, 1), GridPos(3, 1), GridPos(4, 1), GridPos(5, 1),
            GridPos(1, 5), GridPos(2, 5), GridPos(3, 5), GridPos(4, 5), GridPos(5, 5),
            GridPos(3, 2), GridPos(3, 3), GridPos(3, 4)
        )
    ),
    SectorMap(
        "Walled Maze",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 3), GridPos(1, 5),
            GridPos(2, 1), GridPos(3, 1), GridPos(3, 3), GridPos(3, 4),
            GridPos(3, 5), GridPos(4, 5), GridPos(5, 1), GridPos(5, 3),
            GridPos(5, 4), GridPos(5, 5)
        )
    )
)

// All 19 progressive 7x7 Ataxx Arcade boards (Colony -> Droolman -> Mushman -> Gorgon -> Cephalo)
val ATAXX_ARCADE_MAPS: List<SectorMap> = listOf(
    SectorMap("Ataxx 01 · Open Grid", emptyList(), true),
    SectorMap("Ataxx 02 · Center Dot", listOf(GridPos(3, 3)), true),
    SectorMap(
        "Ataxx 03 · Four Posts",
        listOf(GridPos(2, 2), GridPos(2, 4), GridPos(4, 2), GridPos(4, 4)),
        true
    ),
    SectorMap(
        "Ataxx 04 · Crossbar",
        listOf(GridPos(1, 3), GridPos(3, 1), GridPos(3, 3), GridPos(3, 5), GridPos(5, 3)),
        true
    ),
    SectorMap(
        "Ataxx 05 · Twin Gates",
        listOf(GridPos(0, 3), GridPos(1, 3), GridPos(5, 3), GridPos(6, 3)),
        true
    ),
    SectorMap(
        "Ataxx 06 · Side Pillars",
        listOf(
            GridPos(2, 1), GridPos(3, 1), GridPos(4, 1),
            GridPos(2, 5), GridPos(3, 5), GridPos(4, 5)
        ),
        true
    ),
    SectorMap(
        "Ataxx 07 · Diagonal Lock",
        listOf(GridPos(1, 1), GridPos(2, 2), GridPos(4, 4), GridPos(5, 5)),
        true
    ),
    SectorMap(
        "Ataxx 08 · Center Bar",
        listOf(GridPos(3, 1), GridPos(3, 2), GridPos(3, 3), GridPos(3, 4), GridPos(3, 5)),
        true
    ),
    SectorMap(
        "Ataxx 09 · Diamond Core",
        listOf(GridPos(2, 3), GridPos(3, 2), GridPos(3, 4), GridPos(4, 3)),
        true
    ),
    SectorMap(
        "Ataxx 10 · Corner Guards",
        listOf(
            GridPos(1, 1), GridPos(1, 5), GridPos(5, 1), GridPos(5, 5),
            GridPos(3, 3)
        ),
        true
    ),
    SectorMap(
        "Ataxx 11 · Outer Pins",
        listOf(
            GridPos(0, 2), GridPos(0, 4), GridPos(2, 0), GridPos(2, 6),
            GridPos(4, 0), GridPos(4, 6), GridPos(6, 2), GridPos(6, 4)
        ),
        true
    ),
    SectorMap(
        "Ataxx 12 · Split Chambers",
        listOf(
            GridPos(2, 0), GridPos(2, 1), GridPos(2, 5), GridPos(2, 6),
            GridPos(4, 0), GridPos(4, 1), GridPos(4, 5), GridPos(4, 6)
        ),
        true
    ),
    SectorMap(
        "Ataxx 13 · Inner Ring",
        listOf(
            GridPos(2, 2), GridPos(2, 3), GridPos(2, 4),
            GridPos(3, 2), GridPos(3, 4),
            GridPos(4, 2), GridPos(4, 3), GridPos(4, 4)
        ),
        true
    ),
    SectorMap(
        "Ataxx 14 · X-Barrier",
        listOf(
            GridPos(1, 1), GridPos(1, 5), GridPos(2, 2), GridPos(2, 4),
            GridPos(3, 3),
            GridPos(4, 2), GridPos(4, 4), GridPos(5, 1), GridPos(5, 5)
        ),
        true
    ),
    SectorMap(
        "Ataxx 15 · Double Cross",
        listOf(
            GridPos(1, 2), GridPos(1, 4), GridPos(2, 1), GridPos(2, 5),
            GridPos(4, 1), GridPos(4, 5), GridPos(5, 2), GridPos(5, 4)
        ),
        true
    ),
    SectorMap(
        "Ataxx 16 · Fortress",
        listOf(
            GridPos(1, 2), GridPos(1, 3), GridPos(1, 4),
            GridPos(2, 1), GridPos(3, 1), GridPos(4, 1),
            GridPos(2, 5), GridPos(3, 5), GridPos(4, 5),
            GridPos(5, 2), GridPos(5, 3), GridPos(5, 4)
        ),
        true
    ),
    SectorMap(
        "Ataxx 17 · Pinwheel",
        listOf(
            GridPos(0, 3), GridPos(1, 3), GridPos(2, 1), GridPos(2, 2),
            GridPos(4, 4), GridPos(4, 5), GridPos(5, 3), GridPos(6, 3)
        ),
        true
    ),
    SectorMap(
        "Ataxx 18 · Checkers",
        listOf(
            GridPos(1, 2), GridPos(1, 4), GridPos(2, 3),
            GridPos(3, 1), GridPos(3, 3), GridPos(3, 5),
            GridPos(4, 3), GridPos(5, 2), GridPos(5, 4)
        ),
        true
    ),
    SectorMap(
        "Ataxx 19 · Grand Vault",
        listOf(
            GridPos(1, 1), GridPos(1, 2), GridPos(1, 4), GridPos(1, 5),
            GridPos(3, 0), GridPos(3, 2), GridPos(3, 4), GridPos(3, 6),
            GridPos(5, 1), GridPos(5, 2), GridPos(5, 4), GridPos(5, 5)
        ),
        true
    )
)

val ALL_MAPS: List<SectorMap> = SECTOR_MAPS + ATAXX_ARCADE_MAPS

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
    val playerTurn = listOf(
        "WHERE WILL THE FOREST PATH LEAD YOU?",
        "DO YOU HEAR THE STARDUST SINGING?",
        "THE TAROT TURNS... YOUR DESTINY AWAITS.",
        "A SINGLE STEP CAN CHANGE THE MOON.",
        "GIVE IN TO THE FOREST'S LULLABY."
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
    ARCADE,
    ONLINE,
    PROTOCOL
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
    val mapPack: MapPack = MapPack.ALL,
    val heroColorIndex: Int = 0, // #3b82f6
    val koreColorIndex: Int = 5, // #db2777
    val startingTurn: Int = CELL_HERO,
    val currentTurn: Int = CELL_HERO,
    val currentDiff: Int = 2, // KNGT
    val currentMapIndex: Int = 0, // -1 means custom Architect Editor map; indexes ALL_MAPS
    val isEditorVisible: Boolean = false,
    val customBlocks: Set<GridPos> = emptySet(),
    val isArcadeMode: Boolean = false,
    val arcadeLevel: Int = 1,
    val board: List<List<Int>> = emptyBoard(),
    val selectedCell: GridPos? = null,
    val validMoves: Map<GridPos, Int> = emptyMap(),
    val lastMovedCell: GridPos? = null,
    val lastConvertedCells: Set<GridPos> = emptySet(),
    val moveVersion: Int = 0,
    val isBusy: Boolean = false,
    val heroScore: Int = 2,
    val koreScore: Int = 2,
    val oracleVisible: Boolean = false,
    val oracleText: String = "",
    // Serverless open-source MQTT multiplayer state
    val isOnlineMode: Boolean = false,
    val localPlayer: Int = CELL_HERO, // Host = CELL_HERO, Guest = CELL_KORE
    val onlineStatus: OnlineStatus = OnlineStatus.IDLE,
    val onlineRoomCode: String = "",
    val joinCodeInput: String = "",
    val connectedRelayLabel: String? = null,
    val isRelayReady: Boolean = false,
    val openRooms: List<PublicRoomListing> = emptyList(),
    val onlineError: String? = null
) {
    val heroColor: Color get() = GAME_PALETTE[heroColorIndex].color
    val koreColor: Color get() = GAME_PALETTE[koreColorIndex].color
    val diffLabel: String get() = DIFF_NAMES[currentDiff.coerceIn(0, DIFF_NAMES.lastIndex)]
    val selectedMapLabel: String
        get() = if (currentMapIndex in ALL_MAPS.indices) ALL_MAPS[currentMapIndex].name else "Custom Architect"
    val isLocalTurn: Boolean get() = !isOnlineMode || currentTurn == localPlayer
    val localScore: Int get() = if (isOnlineMode && localPlayer == CELL_KORE) koreScore else heroScore
    val opponentScore: Int get() = if (isOnlineMode && localPlayer == CELL_KORE) heroScore else koreScore
    val isHeroWinner: Boolean
        get() = if (isOnlineMode) localScore > opponentScore else heroScore > koreScore
    val showContinueButton: Boolean get() = !isOnlineMode && isArcadeMode && (heroScore > koreScore)
}
