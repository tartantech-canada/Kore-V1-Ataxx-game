package com.example.game

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.AudioEngine
import com.example.multiplayer.MqttMultiplayerManager
import com.example.multiplayer.MultiplayerEvent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.random.Random

class GameViewModel : ViewModel() {

    private val audio = AudioEngine()
    private val multiplayer = MqttMultiplayerManager()
    private val neuralEngine = NeuralEngine()
    private var neuralStorageFile: File? = null
    private var neuralStorageLoaded = false
    private val matchSnapshots = mutableListOf<NeuralSnapshot>()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    private var aiJob: Job? = null
    private var oracleJob: Job? = null
    private var neuralTrainingJob: Job? = null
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
            val updatedMode = when (tab) {
                MenuTab.CLASSIC -> GameMode.CLASSIC
                MenuTab.PASS_PLAY -> GameMode.PASS_PLAY
                MenuTab.PUZZLE -> GameMode.PUZZLE
                MenuTab.ARCADE -> GameMode.ARCADE
                MenuTab.ONLINE -> GameMode.ONLINE
                MenuTab.PROTOCOL -> state.gameMode
            }
            state.copy(
                menuTab = tab,
                gameMode = updatedMode,
                armedAbility = null,
                onlineError = null
            )
        }
        if (tab == MenuTab.ONLINE) {
            multiplayer.refreshLobby()
        }
    }

    fun selectBoardTheme(theme: BoardTheme) {
        audio.ui()
        _uiState.update { it.copy(boardTheme = theme) }
    }

    fun selectPieceStyle(style: PieceStyle) {
        audio.ui()
        _uiState.update { it.copy(pieceStyle = style) }
    }

    fun selectAiPersonality(personality: AiPersonality) {
        audio.ui()
        _uiState.update { it.copy(aiPersonality = personality) }
    }

    /**
     * Attaches app-private internal storage so Neural weights, optimizer state, and telemetry
     * persist automatically across sessions without requiring any runtime permissions.
     */
    fun attachNeuralStorage(filesDir: File) {
        if (neuralStorageLoaded) return
        neuralStorageLoaded = true
        val file = File(filesDir, "neural_model.bin")
        neuralStorageFile = file
        viewModelScope.launch(Dispatchers.IO) {
            neuralEngine.loadFrom(file)
            val stats = neuralEngine.stats()
            _uiState.update { it.copy(neuralStats = stats) }
        }
    }

    fun trainNeuralSelfPlay(games: Int = 20) {
        if (_uiState.value.isNeuralTraining) return
        audio.ui()
        neuralTrainingJob?.cancel()
        neuralTrainingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isNeuralTraining = true,
                    neuralTrainingProgress = 0f,
                    neuralTrainingLabel = "SELF-PLAY 0/$games"
                )
            }
            val finalStats = withContext(Dispatchers.Default) {
                val stats = neuralEngine.runSelfPlayTraining(games) { done, total, snap ->
                    _uiState.update {
                        it.copy(
                            neuralStats = snap,
                            neuralTrainingProgress = done.toFloat() / total.toFloat(),
                            neuralTrainingLabel = "SELF-PLAY $done/$total"
                        )
                    }
                }
                neuralStorageFile?.let { neuralEngine.saveTo(it) }
                stats
            }
            audio.capture()
            _uiState.update {
                it.copy(
                    neuralStats = finalStats,
                    isNeuralTraining = false,
                    neuralTrainingProgress = 0f,
                    neuralTrainingLabel = ""
                )
            }
        }
    }

    fun trainNeuralVsBots(games: Int = 20) {
        if (_uiState.value.isNeuralTraining) return
        audio.ui()
        neuralTrainingJob?.cancel()
        neuralTrainingJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isNeuralTraining = true,
                    neuralTrainingProgress = 0f,
                    neuralTrainingLabel = "VS BOTS 0/$games"
                )
            }
            val finalStats = withContext(Dispatchers.Default) {
                val stats = neuralEngine.runBotTraining(games) { done, total, snap ->
                    _uiState.update {
                        it.copy(
                            neuralStats = snap,
                            neuralTrainingProgress = done.toFloat() / total.toFloat(),
                            neuralTrainingLabel = "VS BOTS $done/$total"
                        )
                    }
                }
                neuralStorageFile?.let { neuralEngine.saveTo(it) }
                stats
            }
            audio.capture()
            _uiState.update {
                it.copy(
                    neuralStats = finalStats,
                    isNeuralTraining = false,
                    neuralTrainingProgress = 0f,
                    neuralTrainingLabel = ""
                )
            }
        }
    }

    fun resetNeuralModel() {
        if (_uiState.value.isNeuralTraining) return
        audio.ui()
        viewModelScope.launch(Dispatchers.IO) {
            neuralEngine.reset()
            neuralStorageFile?.let { file ->
                if (file.exists()) file.delete()
            }
            val stats = neuralEngine.stats()
            _uiState.update { it.copy(neuralStats = stats) }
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

    // 3-state cycling in Architect Editor: Empty -> Block -> Hazard -> Empty
    fun cycleCustomCell(r: Int, c: Int) {
        audio.ui()
        if (isCornerCell(r, c)) return
        val pos = GridPos(r, c)
        _uiState.update { state ->
            val blocks = state.customBlocks.toMutableSet()
            val hazards = state.customHazards.toMutableSet()
            when {
                !blocks.contains(pos) && !hazards.contains(pos) -> blocks.add(pos)
                blocks.contains(pos) -> {
                    blocks.remove(pos)
                    hazards.add(pos)
                }
                else -> hazards.remove(pos)
            }
            state.copy(customBlocks = blocks, customHazards = hazards, currentMapIndex = -1)
        }
    }

    fun clearCustomBlocks() {
        audio.ui()
        _uiState.update { it.copy(customBlocks = emptySet(), customHazards = emptySet()) }
    }

    fun randomizeCustomBlocks() {
        audio.ui()
        val blocks = mutableSetOf<GridPos>()
        val hazards = mutableSetOf<GridPos>()
        for (r in 0 until GRID_SIZE) {
            for (c in 0 until GRID_SIZE) {
                if (isCornerCell(r, c)) continue
                val roll = Random.nextDouble()
                if (roll > 0.88) {
                    hazards.add(GridPos(r, c))
                } else if (roll > 0.74) {
                    blocks.add(GridPos(r, c))
                }
            }
        }
        _uiState.update {
            it.copy(customBlocks = blocks, customHazards = hazards, currentMapIndex = -1)
        }
    }

    // Special Piece Abilities (1 charge per player per match)
    fun toggleArmAbility(ability: PieceAbility) {
        val state = _uiState.value
        if (state.screen != GameScreen.PLAYING || !state.abilitiesAllowed || state.isBusy) return
        val hasCharge = when (ability) {
            PieceAbility.PULSE -> state.activePulseReady
            PieceAbility.SHIELD -> state.activeShieldReady
        }
        if (!hasCharge) return
        audio.ui()
        _uiState.update {
            it.copy(
                armedAbility = if (it.armedAbility == ability) null else ability,
                selectedCell = null,
                validMoves = emptyMap()
            )
        }
    }

    // --- Puzzle mode ---
    fun startPuzzle(index: Int) {
        aiJob?.cancel()
        audio.start()
        val safeIdx = index.coerceIn(0, PUZZLE_CHALLENGES.lastIndex)
        val puzzle = PUZZLE_CHALLENGES[safeIdx]
        val board = parsePuzzleBoard(puzzle)
        val initialMoves = if (puzzle.isOthello) {
            OthelloEngine.getValidMoves(board, CELL_HERO)
        } else {
            emptyMap()
        }

        _uiState.update {
            it.copy(
                screen = GameScreen.PLAYING,
                gameMode = GameMode.PUZZLE,
                currentPuzzleIndex = safeIdx,
                puzzleMovesLeft = puzzle.maxMoves,
                board = board,
                shieldedCells = emptySet(),
                armedAbility = null,
                currentTurn = CELL_HERO,
                selectedCell = null,
                validMoves = initialMoves,
                lastOriginCell = null,
                lastMovedCell = null,
                lastConvertedCells = emptySet(),
                lastBlastedCells = emptySet(),
                lastAnimKind = MoveAnimKind.NONE,
                moveVersion = 0,
                isBusy = false,
                heroScore = countCells(board, CELL_HERO),
                koreScore = countCells(board, CELL_KORE)
            )
        }
        if (puzzle.isOthello) {
            sayOracleText("OTHELLO ENGAGED! TAP A GREEN SQUARE TO FLIP.")
        } else {
            sayOracle(OracleCategory.INTRO)
        }
    }

    fun retryPuzzle() = startPuzzle(_uiState.value.currentPuzzleIndex)

    fun nextPuzzle() {
        val next = (_uiState.value.currentPuzzleIndex + 1).coerceAtMost(PUZZLE_CHALLENGES.lastIndex)
        startPuzzle(next)
    }

    // --- Online multiplayer ---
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
                gameMode = GameMode.ONLINE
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
                gameMode = GameMode.ONLINE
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
                        it.copy(onlineStatus = OnlineStatus.OPPONENT_LEFT, isBusy = true)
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
        matchSnapshots.clear()
        audio.start()

        val board = buildBoardForConfig(
            isArcade = false,
            mapIndex = mapIndex,
            customBlocks = customBlocks,
            customHazards = emptySet()
        )
        _uiState.update {
            it.copy(
                screen = GameScreen.PLAYING,
                gameMode = GameMode.ONLINE,
                onlineStatus = OnlineStatus.IN_MATCH,
                localPlayer = localPlayer,
                heroColorIndex = hostColorIndex.coerceIn(0, GAME_PALETTE.lastIndex),
                koreColorIndex = guestColorIndex.coerceIn(0, GAME_PALETTE.lastIndex),
                currentMapIndex = mapIndex,
                customBlocks = customBlocks,
                startingTurn = startingTurn,
                currentTurn = startingTurn,
                board = board,
                shieldedCells = emptySet(),
                armedAbility = null,
                selectedCell = null,
                validMoves = emptyMap(),
                lastOriginCell = null,
                lastMovedCell = null,
                lastConvertedCells = emptySet(),
                lastBlastedCells = emptySet(),
                lastAnimKind = MoveAnimKind.NONE,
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
        val current = _uiState.value
        when (current.menuTab) {
            MenuTab.ONLINE -> {
                hostOnlineRoom()
                return
            }
            MenuTab.PUZZLE -> {
                startPuzzle(current.currentPuzzleIndex)
                return
            }
            else -> Unit
        }

        val mode = when (current.menuTab) {
            MenuTab.PASS_PLAY -> GameMode.PASS_PLAY
            MenuTab.ARCADE -> GameMode.ARCADE
            else -> GameMode.CLASSIC
        }

        matchSnapshots.clear()
        audio.start()
        val board = buildBoardForConfig(
            isArcade = mode == GameMode.ARCADE,
            mapIndex = current.currentMapIndex,
            customBlocks = current.customBlocks,
            customHazards = current.customHazards
        )

        _uiState.update {
            it.copy(
                screen = GameScreen.PLAYING,
                gameMode = mode,
                onlineStatus = OnlineStatus.IDLE,
                localPlayer = CELL_HERO,
                board = board,
                shieldedCells = emptySet(),
                armedAbility = null,
                heroPulseReady = true,
                heroShieldReady = true,
                korePulseReady = true,
                koreShieldReady = true,
                currentTurn = it.startingTurn,
                selectedCell = null,
                validMoves = emptyMap(),
                lastOriginCell = null,
                lastMovedCell = null,
                lastConvertedCells = emptySet(),
                lastBlastedCells = emptySet(),
                lastAnimKind = MoveAnimKind.NONE,
                moveVersion = 0,
                isBusy = false,
                heroScore = countCells(board, CELL_HERO),
                koreScore = countCells(board, CELL_KORE)
            )
        }

        sayOracle(OracleCategory.INTRO)
        if (mode != GameMode.PASS_PLAY && current.startingTurn == CELL_KORE) {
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
                armedAbility = null,
                isBusy = false,
                oracleVisible = false,
                oracleText = "",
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

        // Dedicated 1-tap placement handler for the 8x8 Othello puzzle
        if (state.isOthelloPuzzle) {
            if (state.currentTurn != CELL_HERO) return
            if (r !in 0 until OTHELLO_SIZE || c !in 0 until OTHELLO_SIZE) return
            if (state.validMoves.containsKey(GridPos(r, c))) {
                executeOthelloMove(r, c, CELL_HERO)
            }
            return
        }

        if (r !in 0 until GRID_SIZE || c !in 0 until GRID_SIZE) return

        val controlledPlayer = when {
            state.isPassPlayMode -> state.currentTurn
            state.isOnlineMode -> state.localPlayer
            else -> CELL_HERO
        }
        if (state.currentTurn != controlledPlayer) return

        val tappedCell = state.board[r][c]
        val tappedPos = GridPos(r, c)

        // Handle armed special piece abilities (PULSE / SHIELD)
        val armed = state.armedAbility
        if (armed != null) {
            if (tappedCell == controlledPlayer) {
                executeAbility(armed, tappedPos, controlledPlayer)
            } else {
                _uiState.update { it.copy(armedAbility = null) }
            }
            return
        }

        val selected = state.selectedCell
        val isLandable = tappedCell == CELL_EMPTY || tappedCell == CELL_HAZARD

        if (tappedCell == controlledPlayer) {
            audio.ui()
            val moves = getMoves(state.board, r, c).associate { GridPos(it.r2, it.c2) to it.distance }
            _uiState.update { it.copy(selectedCell = tappedPos, validMoves = moves) }
        } else if (selected != null && isLandable && state.validMoves.containsKey(tappedPos)) {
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

    private fun executeAbility(ability: PieceAbility, pos: GridPos, player: Int) {
        val state = _uiState.value
        val grid = state.board.map { it.toIntArray() }.toTypedArray()
        val shields = state.shieldedCells.toMutableSet()
        val converted = mutableSetOf<GridPos>()
        var heroPulse = state.heroPulseReady
        var heroShield = state.heroShieldReady
        var korePulse = state.korePulseReady
        var koreShield = state.koreShieldReady
        val animKind: MoveAnimKind

        if (ability == PieceAbility.SHIELD) {
            shields.add(pos)
            if (player == CELL_HERO) heroShield = false else koreShield = false
            animKind = MoveAnimKind.SHIELD
            audio.ui()
            sayOracle(OracleCategory.SHIELD)
        } else {
            // PULSE: orthogonal cross wave distance 1 and 2 flips enemy pieces (shatters shields)
            if (player == CELL_HERO) heroPulse = false else korePulse = false
            val opp = if (player == CELL_HERO) CELL_KORE else CELL_HERO
            val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
            for ((dr, dc) in dirs) {
                for (step in 1..2) {
                    val nr = pos.r + dr * step
                    val nc = pos.c + dc * step
                    if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE && grid[nr][nc] == opp) {
                        val target = GridPos(nr, nc)
                        if (shields.contains(target)) {
                            shields.remove(target)
                        } else {
                            grid[nr][nc] = player
                            converted.add(target)
                        }
                    }
                }
            }
            animKind = MoveAnimKind.PULSE
            audio.capture()
            sayOracle(OracleCategory.PULSE)
        }

        val updatedBoard = grid.map { it.toList() }
        val nextTurn = if (player == CELL_HERO) CELL_KORE else CELL_HERO
        val h = countCells(updatedBoard, CELL_HERO)
        val k = countCells(updatedBoard, CELL_KORE)

        _uiState.update {
            it.copy(
                board = updatedBoard,
                shieldedCells = shields,
                armedAbility = null,
                selectedCell = null,
                validMoves = emptyMap(),
                heroPulseReady = heroPulse,
                heroShieldReady = heroShield,
                korePulseReady = korePulse,
                koreShieldReady = koreShield,
                lastOriginCell = pos,
                lastMovedCell = pos,
                lastConvertedCells = converted,
                lastBlastedCells = emptySet(),
                lastAnimKind = animKind,
                moveVersion = it.moveVersion + 1,
                heroScore = h,
                koreScore = k,
                currentTurn = nextTurn,
                isBusy = !it.isPassPlayMode && !it.isOnlineMode && nextTurn == CELL_KORE
            )
        }

        if (h == 0 || k == 0) {
            finishMatch(updatedBoard, h, k)
            return
        }

        if (!state.isPassPlayMode && !state.isOnlineMode && nextTurn == CELL_KORE) {
            scheduleAiTurn()
        }
    }

    private fun buildBoardForConfig(
        isArcade: Boolean,
        mapIndex: Int,
        customBlocks: Set<GridPos>,
        customHazards: Set<GridPos>
    ): List<List<Int>> {
        val grid = Array(GRID_SIZE) { IntArray(GRID_SIZE) { CELL_EMPTY } }
        grid[0][0] = CELL_KORE
        grid[0][GRID_SIZE - 1] = CELL_HERO
        grid[GRID_SIZE - 1][0] = CELL_HERO
        grid[GRID_SIZE - 1][GRID_SIZE - 1] = CELL_KORE

        if (isArcade) {
            val count = 7 + Random.nextInt(9)
            repeat(count) {
                val rr = Random.nextInt(GRID_SIZE)
                val cc = Random.nextInt(GRID_SIZE)
                if (grid[rr][cc] == CELL_EMPTY) {
                    grid[rr][cc] = if (Random.nextDouble() > 0.84) CELL_HAZARD else CELL_BLOCK
                }
            }
        } else if (mapIndex !in ALL_MAPS.indices) {
            for (b in customBlocks) {
                if (b.r in 0 until GRID_SIZE && b.c in 0 until GRID_SIZE && grid[b.r][b.c] == CELL_EMPTY) {
                    grid[b.r][b.c] = CELL_BLOCK
                }
            }
            for (hz in customHazards) {
                if (hz.r in 0 until GRID_SIZE && hz.c in 0 until GRID_SIZE && grid[hz.r][hz.c] == CELL_EMPTY) {
                    grid[hz.r][hz.c] = CELL_HAZARD
                }
            }
        } else {
            val map = ALL_MAPS[mapIndex]
            for (b in map.blocks) {
                if (b.r in 0 until GRID_SIZE && b.c in 0 until GRID_SIZE && grid[b.r][b.c] == CELL_EMPTY) {
                    grid[b.r][b.c] = CELL_BLOCK
                }
            }
            for (hz in map.hazards) {
                if (hz.r in 0 until GRID_SIZE && hz.c in 0 until GRID_SIZE && grid[hz.r][hz.c] == CELL_EMPTY) {
                    grid[hz.r][hz.c] = CELL_HAZARD
                }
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
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE) {
                    val v = board[nr][nc]
                    if (v == CELL_EMPTY || v == CELL_HAZARD) {
                        result.add(GameMove(r, c, nr, nc, max(abs(dr), abs(dc))))
                    }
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

    private fun countLandableEmpty(board: List<List<Int>>): Int {
        var total = 0
        for (row in board) {
            for (cell in row) {
                if (cell == CELL_EMPTY || cell == CELL_HAZARD) total++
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
        val destBefore = grid[r2][c2]
        if (grid[r1][c1] != player || (destBefore != CELL_EMPTY && destBefore != CELL_HAZARD)) return
        val dist = max(abs(r1 - r2), abs(c1 - c2))
        if (dist !in 1..2) return

        val shields = state.shieldedCells.toMutableSet()
        val hitHazard = destBefore == CELL_HAZARD

        if (dist == 2) {
            grid[r1][c1] = CELL_EMPTY
            shields.remove(GridPos(r1, c1))
        }
        grid[r2][c2] = player

        val converted = mutableSetOf<GridPos>()
        val blasted = mutableSetOf<GridPos>()
        var shieldBlocked = false

        if (hitHazard) {
            // Plasma Mine detonation: clear 4 orthogonal neighbors (friend or foe unless shielded)
            val dirs = listOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
            for ((dr, dc) in dirs) {
                val nr = r2 + dr
                val nc = c2 + dc
                if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE) {
                    val v = grid[nr][nc]
                    if (v == CELL_HERO || v == CELL_KORE) {
                        val pos = GridPos(nr, nc)
                        if (shields.contains(pos)) {
                            shields.remove(pos)
                            shieldBlocked = true
                        } else {
                            grid[nr][nc] = CELL_EMPTY
                            blasted.add(pos)
                        }
                    }
                }
            }
            audio.capture()
            sayOracle(OracleCategory.HAZARD)
        } else {
            val opponent = if (player == CELL_HERO) CELL_KORE else CELL_HERO
            for (dr in -1..1) {
                for (dc in -1..1) {
                    val nr = r2 + dr
                    val nc = c2 + dc
                    if (nr in 0 until GRID_SIZE && nc in 0 until GRID_SIZE && grid[nr][nc] == opponent) {
                        val pos = GridPos(nr, nc)
                        if (shields.contains(pos)) {
                            shields.remove(pos)
                            shieldBlocked = true
                        } else {
                            grid[nr][nc] = player
                            converted.add(pos)
                        }
                    }
                }
            }
            when {
                converted.isNotEmpty() -> {
                    audio.capture()
                    val isOpp = if (state.isOnlineMode) fromRemote else player == CELL_KORE
                    sayOracle(if (isOpp) OracleCategory.CAPTURE else OracleCategory.LOSE_NODES)
                }
                shieldBlocked -> {
                    audio.ui()
                    sayOracle(OracleCategory.SHIELD)
                }
                else -> audio.move()
            }
        }

        val animKind = when {
            hitHazard -> MoveAnimKind.HAZARD_BLAST
            dist == 2 -> MoveAnimKind.JUMP
            else -> MoveAnimKind.CLONE
        }

        val updatedBoard = grid.map { it.toList() }
        val h = countCells(updatedBoard, CELL_HERO)
        val k = countCells(updatedBoard, CELL_KORE)
        val e = countLandableEmpty(updatedBoard)

        // Capture training snapshot from live human / bot / online / P&P games (excluding fixed Puzzles)
        if (!state.isPuzzleMode) {
            val flatAfter = NeuralSim.boardToFlat(updatedBoard)
            val shieldFlat = NeuralSim.shieldsToFlat(shields)
            val feat = NeuralSim.extractFeatures(flatAfter, player, shieldFlat)
            val matDiff = if (player == CELL_HERO) (h - k) / 49f else (k - h) / 49f
            matchSnapshots.add(NeuralSnapshot(feat, player, matDiff))
        }

        val heroCanMove = hasMoves(updatedBoard, CELL_HERO)
        val koreCanMove = hasMoves(updatedBoard, CELL_KORE)

        // Update state first with animation payload
        val nextMovesLeft = if (state.isPuzzleMode && player == CELL_HERO) {
            (state.puzzleMovesLeft - 1).coerceAtLeast(0)
        } else {
            state.puzzleMovesLeft
        }

        _uiState.update {
            it.copy(
                board = updatedBoard,
                shieldedCells = shields,
                armedAbility = null,
                selectedCell = null,
                validMoves = emptyMap(),
                lastOriginCell = GridPos(r1, c1),
                lastMovedCell = GridPos(r2, c2),
                lastConvertedCells = converted,
                lastBlastedCells = blasted,
                lastAnimKind = animKind,
                moveVersion = it.moveVersion + 1,
                puzzleMovesLeft = nextMovesLeft,
                heroScore = h,
                koreScore = k
            )
        }

        val puzzleDone = state.isPuzzleMode && (k == 0 || h == 0 || e == 0 || nextMovesLeft == 0)
        val gameOver = puzzleDone || h == 0 || k == 0 || e == 0 || (!heroCanMove && !koreCanMove)

        if (gameOver) {
            finishMatch(updatedBoard, h, k)
            return
        }

        val nextTurn = if (player == CELL_HERO) CELL_KORE else CELL_HERO
        val resolvedTurn = when {
            nextTurn == CELL_HERO && !heroCanMove && koreCanMove -> CELL_KORE
            nextTurn == CELL_KORE && !koreCanMove && heroCanMove -> CELL_HERO
            else -> nextTurn
        }

        val shouldRunAi = !state.isPassPlayMode && !state.isOnlineMode && resolvedTurn == CELL_KORE
        _uiState.update {
            it.copy(currentTurn = resolvedTurn, isBusy = shouldRunAi)
        }

        if (shouldRunAi) {
            scheduleAiTurn()
        } else if (state.isOnlineMode && resolvedTurn == state.localPlayer) {
            sayOracle(OracleCategory.PLAYER_TURN)
        } else if (!state.isOnlineMode && resolvedTurn == CELL_HERO) {
            sayOracle(OracleCategory.PLAYER_TURN)
        }
    }

    private fun finishMatch(board: List<List<Int>>, h: Int, k: Int) {
        val state = _uiState.value
        val solved = if (state.isPuzzleMode && h > k) {
            state.solvedPuzzleIds + PUZZLE_CHALLENGES[state.currentPuzzleIndex].id
        } else {
            state.solvedPuzzleIds
        }

        _uiState.update {
            it.copy(
                board = board,
                heroScore = h,
                koreScore = k,
                isBusy = false,
                solvedPuzzleIds = solved,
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

        // Real online deep RL update from completed human matches (Classic, Arcade, P&P, Online)
        if (!state.isPuzzleMode && matchSnapshots.isNotEmpty()) {
            val historyCopy = matchSnapshots.toList()
            matchSnapshots.clear()
            val winner = when {
                h > k -> CELL_HERO
                k > h -> CELL_KORE
                else -> 0
            }
            val trackedSeat = if (state.isOnlineMode) state.localPlayer else CELL_KORE
            viewModelScope.launch(Dispatchers.Default) {
                neuralEngine.learnFromMatch(
                    snapshots = historyCopy,
                    winner = winner,
                    source = NeuralMatchSource.HUMAN,
                    trackedPlayer = trackedSeat,
                    epochs = 3
                )
                neuralStorageFile?.let { neuralEngine.saveTo(it) }
                val updatedStats = neuralEngine.stats()
                _uiState.update { it.copy(neuralStats = updatedStats) }
            }
        }
    }

    private fun executeOthelloMove(r: Int, c: Int, player: Int) {
        val state = _uiState.value
        val (updatedBoard, flipped) = OthelloEngine.applyMove(state.board, r, c, player)
        if (flipped.isEmpty()) return

        val h = countCells(updatedBoard, CELL_HERO)
        val k = countCells(updatedBoard, CELL_KORE)
        audio.capture()

        val placedPos = GridPos(r, c)
        val opp = OthelloEngine.opponentOf(player)
        val oppHasMove = OthelloEngine.hasValidMove(updatedBoard, opp)
        val selfHasMove = OthelloEngine.hasValidMove(updatedBoard, player)

        _uiState.update {
            it.copy(
                board = updatedBoard,
                selectedCell = null,
                validMoves = emptyMap(),
                lastOriginCell = placedPos,
                lastMovedCell = placedPos,
                lastConvertedCells = flipped,
                lastBlastedCells = emptySet(),
                lastAnimKind = MoveAnimKind.CLONE,
                moveVersion = it.moveVersion + 1,
                heroScore = h,
                koreScore = k
            )
        }

        if (!oppHasMove && !selfHasMove) {
            finishMatch(updatedBoard, h, k)
            return
        }

        val nextTurn = if (oppHasMove) opp else player
        if (!oppHasMove && selfHasMove) {
            if (player == CELL_HERO) {
                sayOracleText("COMPUTER HAS NO MOVES — YOUR TURN AGAIN!")
            } else {
                sayOracleText("NO LEGAL MOVES — COMPUTER PLAYS AGAIN!")
            }
        } else if (player == CELL_HERO) {
            sayOracle(OracleCategory.LOSE_NODES)
        } else {
            sayOracle(OracleCategory.CAPTURE)
        }

        if (nextTurn == CELL_KORE) {
            _uiState.update { it.copy(currentTurn = CELL_KORE, validMoves = emptyMap(), isBusy = true) }
            scheduleAiTurn()
        } else {
            val nextPlayerMoves = OthelloEngine.getValidMoves(updatedBoard, CELL_HERO)
            _uiState.update {
                it.copy(
                    currentTurn = CELL_HERO,
                    validMoves = nextPlayerMoves,
                    isBusy = false
                )
            }
        }
    }

    private fun performOthelloAiTurn() {
        val state = _uiState.value
        val choice = OthelloEngine.chooseBestMove(
            board = state.board,
            player = CELL_KORE,
            diffLevel = state.currentDiff
        )
        if (choice == null) {
            val heroMoves = OthelloEngine.getValidMoves(state.board, CELL_HERO)
            if (heroMoves.isEmpty()) {
                finishMatch(state.board, countCells(state.board, CELL_HERO), countCells(state.board, CELL_KORE))
            } else {
                _uiState.update { it.copy(currentTurn = CELL_HERO, validMoves = heroMoves, isBusy = false) }
            }
            return
        }
        executeOthelloMove(choice.r, choice.c, CELL_KORE)
    }

    private fun scheduleAiTurn() {
        aiJob?.cancel()
        _uiState.update { it.copy(isBusy = true) }
        aiJob = viewModelScope.launch {
            delay(if (_uiState.value.isOthelloPuzzle) 520L else 750L)
            performAiTurn()
        }
    }

    private fun performAiTurn() {
        val state = _uiState.value
        if (state.isOthelloPuzzle) {
            performOthelloAiTurn()
            return
        }
        sayOracle(OracleCategory.AI_THINKING)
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

        val choice = if (state.aiPersonality == AiPersonality.NEURAL) {
            neuralEngine.chooseMove(
                board = board,
                moves = moves,
                player = CELL_KORE,
                shields = state.shieldedCells,
                diffLevel = state.currentDiff
            )
        } else {
            // Difficulty 1..8 controls how frequently the AI applies its personality strategy
            val smartChance = (state.currentDiff + 1.5) / 9.5
            if (Random.nextDouble() < smartChance) {
                moves.maxByOrNull { scoreMoveForPersonality(board, it, state.aiPersonality, state.shieldedCells) }
                    ?: moves.random()
            } else {
                moves.random()
            }
        }

        executeMove(choice.r1, choice.c1, choice.r2, choice.c2, CELL_KORE, fromRemote = false)
    }

    private fun scoreMoveForPersonality(
        board: List<List<Int>>,
        move: GameMove,
        personality: AiPersonality,
        shields: Set<GridPos>
    ): Double {
        val landingHazard = board[move.r2][move.c2] == CELL_HAZARD
        var captures = 0
        var friendlyNeighbors = 0
        var emptyNeighbors = 0
        var hazardEnemyHits = 0
        var hazardFriendHits = 0

        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val nr = move.r2 + dr
                val nc = move.c2 + dc
                if (nr !in 0 until GRID_SIZE || nc !in 0 until GRID_SIZE) continue
                val cell = board[nr][nc]
                val isOrtho = dr == 0 || dc == 0
                if (cell == CELL_HERO) {
                    if (!shields.contains(GridPos(nr, nc))) {
                        captures++
                        if (isOrtho) hazardEnemyHits++
                    }
                } else if (cell == CELL_KORE) {
                    friendlyNeighbors++
                    if (isOrtho && !shields.contains(GridPos(nr, nc))) hazardFriendHits++
                } else if (cell == CELL_EMPTY) {
                    emptyNeighbors++
                }
            }
        }

        val edgeBonus = if (move.r2 == 0 || move.r2 == GRID_SIZE - 1 || move.c2 == 0 || move.c2 == GRID_SIZE - 1) 1.0 else 0.0
        val cornerBonus = if (isCornerCell(move.r2, move.c2)) 2.0 else 0.0
        val netHazard = (hazardEnemyHits - hazardFriendHits).toDouble()

        val score = when (personality) {
            AiPersonality.MIMIC -> {
                (if (move.distance == 1) 4.5 else -1.0) + captures * 1.8 + friendlyNeighbors * 1.2 + netHazard
            }
            AiPersonality.HUNTER -> {
                captures * 4.0 + (if (move.distance == 2 && captures >= 2) 2.5 else if (move.distance == 1) 1.0 else 0.0) +
                    if (landingHazard) netHazard * 2.5 else 0.0
            }
            AiPersonality.WARDEN -> {
                captures * 1.8 + (if (move.distance == 1) 2.0 else 0.0) + friendlyNeighbors * 1.5 +
                    edgeBonus + cornerBonus - emptyNeighbors * 0.4 - (if (landingHazard) 3.0 else 0.0)
            }
            AiPersonality.TRICKSTER -> {
                (if (landingHazard) 4.5 + netHazard * 3.0 else 0.0) +
                    captures * 2.2 + (if (move.distance == 2) 1.8 else 0.5) + Random.nextDouble(0.0, 2.5)
            }
            AiPersonality.NEURAL -> {
                captures * 2.0 + (if (move.distance == 1) 1.5 else 0.0) + netHazard
            }
        }
        return score
    }

    private fun sayOracle(category: OracleCategory) {
        val pool = when (category) {
            OracleCategory.INTRO -> KoreOraclePhrases.intro
            OracleCategory.CAPTURE -> KoreOraclePhrases.capture
            OracleCategory.LOSE_NODES -> KoreOraclePhrases.loseNodes
            OracleCategory.HAZARD -> KoreOraclePhrases.hazard
            OracleCategory.SHIELD -> KoreOraclePhrases.shield
            OracleCategory.PULSE -> KoreOraclePhrases.pulse
            OracleCategory.PLAYER_TURN -> KoreOraclePhrases.playerTurn
            OracleCategory.AI_THINKING -> KoreOraclePhrases.aiThinking
            OracleCategory.END_WIN -> KoreOraclePhrases.endWin
            OracleCategory.END_LOSE -> KoreOraclePhrases.endLose
        }
        val phrase = pool[Random.nextInt(pool.size)]
        sayOracleText(phrase)
    }

    private fun sayOracleText(phrase: String) {
        oracleJob?.cancel()
        oracleJob = viewModelScope.launch {
            _uiState.update { it.copy(oracleVisible = true, oracleText = "") }
            val builder = StringBuilder()
            for (ch in phrase) {
                builder.append(ch)
                _uiState.update { it.copy(oracleText = builder.toString()) }
                delay(28L)
            }
            delay(3200L)
            _uiState.update { it.copy(oracleVisible = false) }
        }
    }

    override fun onCleared() {
        super.onCleared()
        aiJob?.cancel()
        oracleJob?.cancel()
        neuralTrainingJob?.cancel()
        multiplayer.release()
        audio.release()
    }
}
