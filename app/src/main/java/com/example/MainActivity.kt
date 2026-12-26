package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.GameScreen
import com.example.game.GameViewModel
import com.example.ui.Board3DCanvas
import com.example.ui.GameHudOverlay
import com.example.ui.KoreOracleTerminal
import com.example.ui.MenuOverlay
import com.example.ui.ResultsOverlay
import com.example.ui.theme.KoreV1Theme
import com.example.ui.theme.ObsidianVoid

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        setContent {
            KoreV1Theme {
                KoreV1App()
            }
        }
    }
}

@Composable
fun KoreV1App(viewModel: GameViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.attachNeuralStorage(context.applicationContext.filesDir)
    }

    BackHandler(enabled = state.screen != GameScreen.MENU) {
        viewModel.returnToMainframe()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianVoid)
    ) {
        when (state.screen) {
            GameScreen.MENU -> {
                MenuOverlay(
                    state = state,
                    onSelectTab = viewModel::selectMenuTab,
                    onSelectBoardTheme = viewModel::selectBoardTheme,
                    onSelectPieceStyle = viewModel::selectPieceStyle,
                    onSelectAiPersonality = viewModel::selectAiPersonality,
                    onSelectMapPack = viewModel::selectMapPack,
                    onSelectHeroColor = viewModel::selectHeroColor,
                    onSelectKoreColor = viewModel::selectKoreColor,
                    onSelectStartingTurn = viewModel::selectStartingTurn,
                    onToggleEditor = viewModel::toggleEditor,
                    onCycleCustomCell = viewModel::cycleCustomCell,
                    onClearCustomBlocks = viewModel::clearCustomBlocks,
                    onRandomizeCustomBlocks = viewModel::randomizeCustomBlocks,
                    onSelectMap = viewModel::selectMap,
                    onSelectDifficulty = viewModel::selectDifficulty,
                    onStartPuzzle = viewModel::startPuzzle,
                    onStartGame = viewModel::startGame,
                    onHostRoom = viewModel::hostOnlineRoom,
                    onJoinCodeChange = viewModel::updateJoinCode,
                    onJoinRoom = viewModel::joinOnlineRoom,
                    onCancelLobby = viewModel::cancelOnlineLobby,
                    onRefreshLobby = viewModel::refreshOnlineLobby,
                    onTrainNeuralSelfPlay = { viewModel.trainNeuralSelfPlay(20) },
                    onTrainNeuralVsBots = { viewModel.trainNeuralVsBots(20) },
                    onResetNeuralModel = viewModel::resetNeuralModel
                )
            }

            GameScreen.PLAYING -> {
                Board3DCanvas(
                    state = state,
                    onTileTapped = viewModel::onTileTapped
                )
                GameHudOverlay(
                    state = state,
                    onArmAbility = viewModel::toggleArmAbility,
                    onRetryPuzzle = viewModel::retryPuzzle,
                    onLeaveOnline = viewModel::returnToMainframe
                )
            }

            GameScreen.RESULTS -> {
                Board3DCanvas(
                    state = state,
                    onTileTapped = { _, _ -> }
                )
                ResultsOverlay(
                    state = state,
                    onNextCycle = viewModel::nextCycle,
                    onNextPuzzle = viewModel::nextPuzzle,
                    onRetryPuzzle = viewModel::retryPuzzle,
                    onRematch = viewModel::requestOnlineRematch,
                    onMainframe = viewModel::returnToMainframe
                )
            }
        }

        if (state.screen != GameScreen.MENU) {
            KoreOracleTerminal(
                visible = state.oracleVisible,
                text = state.oracleText,
                accentColor = state.koreColor,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}
