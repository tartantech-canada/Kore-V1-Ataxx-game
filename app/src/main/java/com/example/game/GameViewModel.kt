package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngine
import com.example.multiplayer.MqttMultiplayerManager
import com.example.multiplayer.MultiplayerEvent
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class GameViewModel : ViewModel() {

    private val audio = AudioEngine()
    private val multiplayer = MqttMultiplayerManager()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var aiJob: Job? = null
    private var oracleJob: Job? = null
    private var moveSeq: Int = 0
    private var lastAppliedSeq: Int = -1

    init {
        viewModelScope.launch {
            multiplayer.connectedBrokerLabel.collect { label ->
                _uiState.update { it.copy(connectedRelayLabel = label) }
            }
        }
        viewModelScope.launch {
            multiplayer.isRelayReady.collect { ready ->
                _uiState.update { it.copy(isRelayReady = ready) }
            }
        }
        viewModelScope.launch {
            multiplayer.openRooms.collect { rooms ->
                _uiState.update { it.copy(openRooms = rooms) }
            }
        }
        viewModelScope.launch {
            multiplayer.events.collect { event ->
                handleMultiplayerEvent(event)
            }
        }
    }

    fun selectMenuTab(tab: MenuTab) {
        audio.ui()
        _uiState.update { state ->
            state.copy(
                menuTab = tab,
                isArcadeMode = when (tab) {
                    MenuTab.CLASSIC -> false
                    MenuTab.ARCADE -> true
                    MenuTab.ONLINE, MenuTab.PROTOCOL -> state.isArcadeMode
                },
                onlineError = null
            )
        }
        if (tab == MenuTab.ONLINE) {
            multiplayer.refreshLobby()
        }
    }

    fun selectMapPack(pack: MapPack) {
        audio.ui()
        _uiState.update { it.copy(mapPack = pack) }
    }

    fun selectHeroColor(index: Int) {
        audio.ui()
        _uiState.update { it.copy(heroColorIndex = index.coerceIn(0, GAME_PALETTE.lastIndex)) }
    }

    fun selectKoreColor(index: Int) {
        audio.ui()
        _uiState.update { it.copy(koreColorIndex = index.coerceIn(0, GAME_PALETTE.lastIndex)) }
    }

    fun selectStartingTurn(turn: Int) {
        audio.ui()
        _uiState.update { it.copy(startingTurn = turn) }
    }

    fun selectDifficulty(level: Int) {
        audio.ui()
        _uiState.update { it.copy(currentDiff = level.coerceIn(0, DIFF_NAMES.lastIndex)) }
    }

    fun selectMap(index: Int) {
        audio.ui()
        _uiState.update { it.copy(currentMapIndex = index.coerceIn(0, ALL_MAPS.lastIndex)) }
    }

    fun toggleEditor() {
        audio.ui()
        _uiState.update { it.copy(isEditorVisible = !it.isEditorVisible) }
    }

    fun toggleCustomBlock(r: Int, c: Int) {
        audio.ui()
        if (isCornerCell(r, c)) return
        val pos = GridPos(r, c)
        _uiState.update { state ->
            val updated = state.customBlocks.toMutableSet()
            if (!updated.add(pos)) {
                updated.remove(pos)
            }
            state.copy(customBlocks = updated, currentMapIndex = -1)
        }
    }

    fun clearCustomBlocks() {
        audio.ui()
        _uiState.update { it.copy(customBlocks = emptySet()) }
    }

    fun randomizeCustomBlocks() {
        audio.ui()
        val generated = mutableSetOf<GridPos>()
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (!isCornerCell(r, c) && Random.nextDouble() > 0.8) {
                    generated.add(GridPos(r, c))
                }
            }
        }
        _uiState.update { it.copy(customBlocks = generated, currentMapIndex = -1) }
    }

    fun updateJoinCode(input: String) {
        val clean = input.uppercase().filter { it in 'A'..'Z' || it in '0'..'9' }.take(6)
        _uiState.update { it.copy(joinCodeInput = clean, onlineError = null) }
    }

    fun refreshOnlineLobby() {
        audio.ui()
        _uiState.update { it.copy(onlineError = null) }
        multiplayer.refreshLobby()
    }

    fun hostOnlineRoom() {
        audio.ui()
        val code = MqttMultiplayerManager.generateRoomCode()
        val state = _uiState.value
        _uiState.update {
            it.copy(
                onlineRoomCode = code,
                onlineStatus = OnlineStatus.HOSTING_WAIT,
                onlineError = null,
                localPlayer = CELL_HERO,
                isOnlineMode = true,
                isArcadeMode = false
            )
        }
        multiplayer.hostRoom(
            code = code,
            mapIndex = state.currentMapIndex,
            hostColorIndex = state.heroColorIndex
        )
    }

    fun joinOnlineRoom(explicitCode: String? = null) {
        val code = (explicitCode ?: _uiState.value.joinCodeInput).uppercase().trim()
        if (code.length != 6) {
            _uiState.update { it.copy(onlineError = "Enter a valid 6-character room code") }
            return
        }
        audio.ui()
        _uiState.update {
            it.copy(
                onlineRoomCode = code,
                joinCodeInput = code,
                onlineStatus = OnlineStatus.JOINING,
                onlineError = null,
                localPlayer = CELL_KORE,
                isOnlineMode = true,
                isArcadeMode = false
            )
        }
        multiplayer.joinRoom(code = code, guestColorIndex = _uiState.value.koreColorIndex)
    }

    fun cancelOnlineLobby() {
        audio.ui()
        multiplayer.leaveRoom()
        _uiState.update {
            it.copy(
                onlineStatus = OnlineStatus.IDLE,
                onlineRoomCode = "",
                isOnlineMode = false,
                onlineError = null
            )
        }
    }

    fun requestOnlineRematch() {
        val state = _uiState.value
        if (!state.isOnlineMode || state.onlineRoomCode.isBlank()) return
        audio.ui()
        multiplayer.sendRematch(
            code = state.onlineRoomCode,
            mapIndex = state.currentMapIndex,
            customBlocks = state.customBlocks,
            startingTurn = CELL_HERO
        )
        startOnlineMatch(
            mapIndex = state.currentMapIndex,
            customBlocks = state.customBlocks,
            hostColorIndex = state.heroColorIndex,
            guestColorIndex = state.koreColorIndex,
            startingTurn = CELL_HERO,
            localPlayer = state.localPlayer
        )
    }

    private fun handleMultiplayerEvent(event: MultiplayerEvent) {
        val state = _uiState.value
        when (event) {
            is MultiplayerEvent.JoinRequested -> {
                if (state.onlineStatus == OnlineStatus.HOSTING_WAIT && state.localPlayer == CELL_HERO) {
                    val guestColor = if (event.guestColorIndex == state.heroColorIndex) {
                        (event.guestColorIndex + 1) % GAME_PALETTE.size
                    } else {
                        event.guestColorIndex
                    }
                    multiplayer.sendStart(
                        code = state.onlineRoomCode,
                        hostColorIndex = state.heroColorIndex,
                        guestColorIndex = guestColor,
                        mapIndex = state.currentMapIndex,
                        customBlocks = state.customBlocks,
                        startingTurn = state.startingTurn
                    )
                    startOnlineMatch(
                        mapIndex = state.currentMapIndex,
                        customBlocks = state.customBlocks,
                        hostColorIndex = state.heroColorIndex,
                        guestColorIndex = guestColor,
                        startingTurn = state.startingTurn,
                        localPlayer = CELL_HERO
                    )
                }
            }

            is MultiplayerEvent.MatchStarted -> {
                if (state.onlineStatus == OnlineStatus.JOINING && state.localPlayer == CELL_KORE) {
                    startOnlineMatch(
                        mapIndex = event.mapIndex,
                        customBlocks = event.customBlocks,
                        hostColorIndex = event.hostColorIndex,
                        guestColorIndex = event.guestColorIndex,
                        startingTurn = event.startingTurn,
                        localPlayer = CELL_KORE
                    )
                }
            }

            is MultiplayerEvent.MoveReceived -> {
                if (state.isOnlineMode && state.screen == GameScreen.PLAYING) {
                    if (event.seq > lastAppliedSeq && event.player != state.localPlayer) {
                        lastAppliedSeq = event.seq
                        moveSeq = max(moveSeq, event.seq + 1)
                        executeMove(event.r1, event.c1, event.r2, event.c2, event.player, fromRemote = true)
                    }
                }
            }

            is MultiplayerEvent.RematchRequested -> {
                if (state.isOnlineMode) {
                    startOnlineMatch(
                        mapIndex = event.mapIndex,
                        customBlocks = event.customBlocks,
                        hostColorIndex = state.heroColorIndex,
                        guestColorIndex = state.koreColorIndex,
                        startingTurn = event.startingTurn,
                        localPlayer = state.localPlayer
                    )
                }
            }

            is MultiplayerEvent.PeerLeft -> {
                if (state.isOnlineMode) {
                    _uiState.update {
                        it.copy(
                            onlineStatus = OnlineStatus.OPPONENT_LEFT,
                            isBusy = true
                        )
                    }
                }
            }

            is MultiplayerEvent.Error -> {
                _uiState.update {
                    it.copy(
                        onlineStatus = if (it.screen == GameScreen.MENU) OnlineStatus.ERROR else it.onlineStatus,
                        onlineError = event.message
                    )
                }
            }
        }
    }

    private fun startOnlineMatch(
        mapIndex: Int,
        customBlocks: Set<GridPos>,
        hostColorIndex: Int,
        guestColorIndex: Int,
        startingTurn: Int,
        localPlayer: Int
    ) {
        aiJob?.cancel()
        moveSeq = 0
        lastAppliedSeq = -1
        audio.start()

        val board = buildBoardForConfig(isArcade = false, mapIndex = mapIndex, customBlocks = customBlocks)
        _uiState.update {
            it.copy(
                screen = GameScreen.PLAYING,
                isOnlineMode = true,
                isArcadeMode = false,
                onlineStatus = OnlineStatus.IN_MATCH,
                localPlayer = localPlayer,
                heroColorIndex = hostColorIndex.coerceIn(0, GAME_PALETTE.lastIndex),
                koreColorIndex = guestColorIndex.coerceIn(0, GAME_PALETTE.lastIndex),
                currentMapIndex = mapIndex,
                customBlocks = customBlocks,
                startingTurn = startingTurn,
                currentTurn = startingTurn,
                board = board,
                selectedCell = null,
                validMoves = emptyMap(),
                lastMovedCell = null,
                lastConvertedCells = emptySet(),
                moveVersion = 0,
                isBusy = false,
                heroScore = countCells(board, CELL_HERO),
                koreScore = countCells(board, CELL_KORE),
                onlineError = null
            )
        }
        sayOracle(OracleCategory.INTRO)
    }

    fun startGame() {
        aiJob?.cancel()
        if (_uiState.value.menuTab == MenuTab.ONLINE) {
            hostOnlineRoom()
            return
        }

        audio.start()
        val current = _uiState.value
        val board = buildBoardForConfig(
            isArcade = current.isArcadeMode,
            mapIndex = current.currentMapIndex,
            customBlocks = current.customBlocks
        )

        _uiState.update {
            it.copy(
                screen = GameScreen.PLAYING,
                isOnlineMode = false,
                onlineStatus = OnlineStatus.IDLE,
                localPlayer = CELL_HERO,
                board = board,
                currentTurn = it.startingTurn,
                selectedCell = null,
                validMoves = emptyMap(),
                lastMovedCell = null,
                lastConvertedCells = emptySet(),
                moveVersion = 0,
                isBusy = false,
                heroScore = countCells(board, CELL_HERO),
                koreScore = countCells(board, CELL_KORE)
            )
        }

        sayOracle(OracleCategory.INTRO)
        if (current.startingTurn == CELL_KORE) {
            scheduleAiTurn()
        }
    }

    fun nextCycle() {
        audio.ui()
        _uiState.update { state ->
            val nextLevel = state.arcadeLevel + 1
            val nextDiff = min(DIFF_NAMES.lastIndex, floor(nextLevel / 1.5).toInt())
            state.copy(arcadeLevel = nextLevel, currentDiff = nextDiff)
        }
        startGame()
    }

    fun returnToMainframe() {
        aiJob?.cancel()
        oracleJob?.cancel()
        if (_uiState.value.isOnlineMode || _uiState.value.onlineRoomCode.isNotBlank()) {
            multiplayer.leaveRoom()
        }
        audio.ui()
        _uiState.update { state ->
            state.copy(
                screen = GameScreen.MENU,
                selectedCell = null,
                validMoves = emptyMap(),
                isBusy = false,
                oracleVisible = false,
                oracleText = "",
                isOnlineMode = false,
                onlineStatus = OnlineStatus.IDLE,
                onlineRoomCode = "",
                localPlayer = CELL_HERO,
                onlineError = null,
                arcadeLevel = if (state.isArcadeMode) 1 else state.arcadeLevel
            )
        }
    }

    fun onTileTapped(r: Int, c: Int) {
        val state = _uiState.value
        if (state.screen != GameScreen.PLAYING || state.isBusy) return
        if (state.isOnlineMode && state.onlineStatus != OnlineStatus.IN_MATCH) return

        val controlledPlayer = if (state.isOnlineMode) state.localPlayer else CELL_HERO
        if (state.currentTurn != controlledPlayer) return
        if (r !in 0 until GRID_SIZE || c !in 0 until GRID_SIZE) return

        val tappedCell = state.board[r][c]
        val tappedPos = GridPos(r, c)
        val selected = state.selectedCell

        if (tappedCell == controlledPlayer) {
            audio.ui()
            val moves = getMoves(state.board, r, c).associate { GridPos(it.r2, it.c2) to it.distance }
            _uiState.update { it.copy(selectedCell = tappedPos, validMoves = moves) }
        } else if (selected != null && tappedCell == CELL_EMPTY && state.validMoves.containsKey(tappedPos)) {
            if (state.isOnlineMode) {
                val seq = moveSeq++
                lastAppliedSeq = seq
                multiplayer.sendMove(
                    code = state.onlineRoomCode,
                    r1 = selected.r,
                    c1 = selected.c,
                    r2 = r,
                    c2 = c,
                    player = controlledPlayer,
                    seq = seq
                )
            }
            executeMove(selected.r, selected.c, r, c, controlledPlayer, fromRemote = false)
        }
    }

    private fun buildBoardForConfig(
        isArcade: Boolean,
        mapIndex: Int,
        customBlocks: Set<GridPos>
    ): List<List<Int>> {
        val grid = Array(GRID_SIZE) { IntArray(GRID_SIZE) { CELL_EMPTY } }
        grid[0][0] = CELL_KORE
        grid[0][GRID_SIZE - 1] = CELL_HERO
        grid[GRID_SIZE - 1][0] = CELL_HERO
        grid[GRID_SIZE - 1][GRID_SIZE - 1] = CELL_KORE

        val blocks: List<GridPos> = if (isArcade) {
            val count = 8 + Random.nextInt(10)
            buildList {
                repeat(count) {
                    val rr = Random.nextInt(GRID_SIZE)
                    val cc = Random.nextInt(GRID_SIZE)
                    if (grid[rr][cc] == CELL_EMPTY) add(GridPos(rr, cc))
                }
            }
        } else if (mapIndex !in ALL_MAPS.indices) {
            customBlocks.toList()
        } else {
            ALL_MAPS[mapIndex].blocks
        }

        for (b in blocks) {
            if (b.r in 0 until GRID_SIZE && b.c in 0 until GRID_SIZE && grid[b.r][b.c] == CELL_EMPTY) {
                grid[b.r][b.c] = CELL_BLOCK
            }
        }
        return grid.map { it.toList() }
    }

    private fun getMoves(board: List<List<Int>>, r: Int, c: Int): List<GameMove> {
        val result = mutableListOf<GameMove>()
        for (dr in -2..2) {
            for (dc in -2..2) {
                val nr = r + dr
                val nc = c + dc
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE && board[nr][nc] == CELL_EMPTY) {
                    result.add(GameMove(r, c, nr, nc, max(abs(dr), abs(dc))))
                }
            }
        }
        return result
    }

    private fun hasMoves(board: List<List<Int>>, player: Int): Boolean {
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (board[r][c] == player && getMoves(board, r, c).isNotEmpty()) return true
            }
        }
        return false
    }

    private fun countCells(board: List<List<Int>>, cellType: Int): Int {
        var total = 0
        for (row in board) {
            for (cell in row) {
                if (cell == cellType) total++
            }
        }
        return total
    }

    private fun executeMove(r1: Int, c1: Int, r2: Int, c2: Int, player: Int, fromRemote: Boolean) {
        val state = _uiState.value
        val grid = state.board.map { it.toIntArray() }.toTypedArray()

        if (r1 !in 0 until GRID_SIZE || c1 !in 0 until GRID_SIZE ||
            r2 !in 0 until GRID_SIZE || c2 !in 0 until GRID_SIZE
        ) return
        if (grid[r1][c1] != player || grid[r2][c2] != CELL_EMPTY) return
        val dist = max(abs(r1 - r2), abs(c1 - c2))
        if (dist !in 1..2) return

        if (dist == 2) grid[r1][c1] = CELL_EMPTY
        grid[r2][c2] = player

        val converted = mutableSetOf<GridPos>()
        val opponent = if (player == CELL_HERO) CELL_KORE else CELL_HERO
        for (dr in -1..1) {
            for (dc in -1..1) {
                val nr = r2 + dr
                val nc = c2 + dc
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE && grid[nr][nc] == opponent) {
                    grid[nr][nc] = player
                    converted.add(GridPos(nr, nc))
                }
            }
        }

        if (converted.isNotEmpty()) {
            audio.capture()
            val isOpponentMove = if (state.isOnlineMode) fromRemote else player == CELL_KORE
            sayOracle(if (isOpponentMove) OracleCategory.CAPTURE else OracleCategory.LOSE_NODES)
        } else {
            audio.move()
        }

        val updatedBoard = grid.map { it.toList() }
        val nextTurn = if (player == CELL_HERO) CELL_KORE else CELL_HERO
        val h = countCells(updatedBoard, CELL_HERO)
        val k = countCells(updatedBoard, CELL_KORE)
        val e = countCells(updatedBoard, CELL_EMPTY)

        val heroCanMove = hasMoves(updatedBoard, CELL_HERO)
        val koreCanMove = hasMoves(updatedBoard, CELL_KORE)
        val gameOver = h == 0 || k == 0 || e == 0 || (!heroCanMove && !koreCanMove)

        if (gameOver) {
            _uiState.update {
                it.copy(
                    board = updatedBoard,
                    selectedCell = null,
                    validMoves = emptyMap(),
                    lastMovedCell = GridPos(r2, c2),
                    lastConvertedCells = converted,
                    moveVersion = it.moveVersion + 1,
                    heroScore = h,
                    koreScore = k,
                    isBusy = false,
                    screen = GameScreen.RESULTS
                )
            }
            val won = if (state.isOnlineMode) {
                val my = if (state.localPlayer == CELL_HERO) h else k
                val opp = if (state.localPlayer == CELL_HERO) k else h
                my > opp
            } else {
                h > k
            }
            if (won) {
                audio.win()
                sayOracle(OracleCategory.END_LOSE)
            } else {
                audio.lose()
                sayOracle(OracleCategory.END_WIN)
            }
            return
        }

        val resolvedTurn = when {
            nextTurn == CELL_HERO && !heroCanMove && koreCanMove -> CELL_KORE
            nextTurn == CELL_KORE && !koreCanMove && heroCanMove -> CELL_HERO
            else -> nextTurn
        }

        _uiState.update {
            it.copy(
                board = updatedBoard,
                selectedCell = null,
                validMoves = emptyMap(),
                lastMovedCell = GridPos(r2, c2),
                lastConvertedCells = converted,
                moveVersion = it.moveVersion + 1,
                currentTurn = resolvedTurn,
                heroScore = h,
                koreScore = k,
                isBusy = !it.isOnlineMode && resolvedTurn == CELL_KORE
            )
        }

        if (!state.isOnlineMode) {
            if (resolvedTurn == CELL_KORE) {
                scheduleAiTurn()
            } else {
                sayOracle(OracleCategory.PLAYER_TURN)
            }
        } else if (resolvedTurn == state.localPlayer) {
            sayOracle(OracleCategory.PLAYER_TURN)
        }
    }

    private fun scheduleAiTurn() {
        aiJob?.cancel()
        _uiState.update { it.copy(isBusy = true) }
        aiJob = viewModelScope.launch {
            delay(800L)
            performAiTurn()
        }
    }

    private fun performAiTurn() {
        sayOracle(OracleCategory.AI_THINKING)
        val state = _uiState.value
        val board = state.board

        val moves = mutableListOf<GameMove>()
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (board[r][c] == CELL_KORE) {
                    moves.addAll(getMoves(board, r, c))
                }
            }
        }

        if (moves.isEmpty()) {
            _uiState.update { it.copy(currentTurn = CELL_HERO, isBusy = false) }
            return
        }

        var choice = moves[Random.nextInt(moves.size)]
        val smartThreshold = (state.currentDiff + 1.5) / 9.0
        if (Random.nextDouble() < smartThreshold) {
            var bestScore = -100
            for (move in moves) {
                var score = if (move.distance == 1) 1 else 0
                for (dr in -1..1) {
                    for (dc in -1..1) {
                        val nr = move.r2 + dr
                        val nc = move.c2 + dc
                        if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE && board[nr][nc] == CELL_HERO) {
                            score += 2
                        }
                    }
                }
                if (score > bestScore) {
                    bestScore = score
                    choice = move
                }
            }
        }

        executeMove(choice.r1, choice.c1, choice.r2, choice.c2, CELL_KORE, fromRemote = false)
    }

    private fun sayOracle(category: OracleCategory) {
        val pool = when (category) {
            OracleCategory.INTRO -> KoreOraclePhrases.intro
            OracleCategory.CAPTURE -> KoreOraclePhrases.capture
            OracleCategory.LOSE_NODES -> KoreOraclePhrases.loseNodes
            OracleCategory.PLAYER_TURN -> KoreOraclePhrases.playerTurn
            OracleCategory.AI_THINKING -> KoreOraclePhrases.aiThinking
            OracleCategory.END_WIN -> KoreOraclePhrases.endWin
            OracleCategory.END_LOSE -> KoreOraclePhrases.endLose
        }
        val phrase = pool[Random.nextInt(pool.size)]

        oracleJob?.cancel()
        oracleJob = viewModelScope.launch {
            _uiState.update { it.copy(oracleVisible = true, oracleText = "") }
            val builder = StringBuilder()
            for (ch in phrase) {
                builder.append(ch)
                _uiState.update { it.copy(oracleText = builder.toString()) }
                delay(30L)
            }
            delay(3500L)
            _uiState.update { it.copy(oracleVisible = false) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiJob?.cancel()
        oracleJob?.cancel()
        multiplayer.release()
        audio.release()
    }
}
