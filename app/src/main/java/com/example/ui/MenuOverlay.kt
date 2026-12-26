package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.AiPersonality
import com.example.game.BoardTheme
import com.example.game.GameUiState
import com.example.game.MapPack
import com.example.game.MenuTab
import com.example.game.PieceStyle
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HeroBlueBright
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KorePinkBright
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextGray400
import com.example.ui.theme.TextGray500
import com.example.ui.theme.TextWhite

@Composable
fun MenuOverlay(
    state: GameUiState,
    onSelectTab: (MenuTab) -> Unit,
    onSelectBoardTheme: (BoardTheme) -> Unit,
    onSelectPieceStyle: (PieceStyle) -> Unit,
    onSelectAiPersonality: (AiPersonality) -> Unit,
    onSelectMapPack: (MapPack) -> Unit,
    onSelectHeroColor: (Int) -> Unit,
    onSelectKoreColor: (Int) -> Unit,
    onSelectStartingTurn: (Int) -> Unit,
    onToggleEditor: () -> Unit,
    onCycleCustomCell: (Int, Int) -> Unit,
    onClearCustomBlocks: () -> Unit,
    onRandomizeCustomBlocks: () -> Unit,
    onSelectMap: (Int) -> Unit,
    onSelectDifficulty: (Int) -> Unit,
    onStartPuzzle: (Int) -> Unit,
    onStartGame: () -> Unit,
    onHostRoom: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinRoom: (String?) -> Unit,
    onCancelLobby: () -> Unit,
    onRefreshLobby: () -> Unit,
    onTrainNeuralSelfPlay: () -> Unit,
    onTrainNeuralVsBots: () -> Unit,
    onResetNeuralModel: () -> Unit
) {
    val visual = remember(state.boardTheme) { visualSpecFor(state.boardTheme) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(visual.bgTop, visual.bgBottom),
                    radius = 1350f
                )
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Header styled by active Visual Theme
            Text(
                text = stringResource(R.string.title_kore),
                fontFamily = if (state.boardTheme == BoardTheme.PIXEL) JetBrainsMonoFontFamily else CinzelFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = if (state.boardTheme == BoardTheme.PIXEL) 24.sp else 28.sp,
                lineHeight = if (state.boardTheme == BoardTheme.PIXEL) 30.sp else 34.sp,
                letterSpacing = if (state.boardTheme == BoardTheme.PIXEL) 1.5.sp else (-0.5).sp,
                color = visual.accent,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = "${stringResource(R.string.subtitle_glob_capture).uppercase()} · ${state.boardTheme.label.uppercase()}",
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.5.sp,
                letterSpacing = 3.sp,
                color = TextGray400,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Main themed card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp)
                    .clip(RoundedCornerShape(if (state.boardTheme == BoardTheme.PIXEL) 6.dp else 22.dp))
                    .background(visual.glassFill)
                    .border(
                        width = if (state.boardTheme == BoardTheme.PIXEL) 2.dp else 1.dp,
                        color = visual.glassBorder,
                        shape = RoundedCornerShape(if (state.boardTheme == BoardTheme.PIXEL) 6.dp else 22.dp)
                    )
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 2-row 6-tab mode selector so every mode stays spacious & 48dp accessible
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(visual.glassPanelFill)
                        .padding(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModeTabButton(stringResource(R.string.mode_classic), state.menuTab == MenuTab.CLASSIC, visual.accent, "mode_classic_button", Modifier.weight(1f)) { onSelectTab(MenuTab.CLASSIC) }
                        ModeTabButton(stringResource(R.string.mode_pass_play), state.menuTab == MenuTab.PASS_PLAY, visual.accent, "mode_pnp_button", Modifier.weight(1f)) { onSelectTab(MenuTab.PASS_PLAY) }
                        ModeTabButton(stringResource(R.string.mode_puzzle), state.menuTab == MenuTab.PUZZLE, visual.accent, "mode_puzzle_button", Modifier.weight(1f)) { onSelectTab(MenuTab.PUZZLE) }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ModeTabButton(stringResource(R.string.mode_arcade), state.menuTab == MenuTab.ARCADE, visual.accent, "mode_arcade_button", Modifier.weight(1f)) { onSelectTab(MenuTab.ARCADE) }
                        ModeTabButton(stringResource(R.string.mode_online), state.menuTab == MenuTab.ONLINE, visual.accent, "mode_online_button", Modifier.weight(1f)) { onSelectTab(MenuTab.ONLINE) }
                        ModeTabButton(stringResource(R.string.mode_protocol), state.menuTab == MenuTab.PROTOCOL, visual.accent, "mode_protocol_button", Modifier.weight(1f)) { onSelectTab(MenuTab.PROTOCOL) }
                    }
                }

                when (state.menuTab) {
                    MenuTab.PROTOCOL -> ProtocolSection(visual = visual) { onSelectTab(MenuTab.CLASSIC) }

                    MenuTab.ARCADE -> ArcadeSection(arcadeLevel = state.arcadeLevel, diffLabel = state.diffLabel, accent = visual.accent)

                    MenuTab.PUZZLE -> PuzzlePanel(
                        visual = visual,
                        solvedIds = state.solvedPuzzleIds,
                        selectedIndex = state.currentPuzzleIndex,
                        onSelectAndStartPuzzle = onStartPuzzle
                    )

                    MenuTab.ONLINE -> OnlinePanel(
                        state = state,
                        onHostRoom = onHostRoom,
                        onJoinCodeChange = onJoinCodeChange,
                        onJoinRoom = onJoinRoom,
                        onCancelLobby = onCancelLobby,
                        onRefreshLobby = onRefreshLobby
                    )

                    MenuTab.CLASSIC, MenuTab.PASS_PLAY -> ClassicSetupSection(
                        state = state,
                        visual = visual,
                        showAiControls = state.menuTab == MenuTab.CLASSIC,
                        onSelectBoardTheme = onSelectBoardTheme,
                        onSelectPieceStyle = onSelectPieceStyle,
                        onSelectAiPersonality = onSelectAiPersonality,
                        onSelectMapPack = onSelectMapPack,
                        onSelectHeroColor = onSelectHeroColor,
                        onSelectKoreColor = onSelectKoreColor,
                        onSelectStartingTurn = onSelectStartingTurn,
                        onToggleEditor = onToggleEditor,
                        onCycleCustomCell = onCycleCustomCell,
                        onClearCustomBlocks = onClearCustomBlocks,
                        onRandomizeCustomBlocks = onRandomizeCustomBlocks,
                        onSelectMap = onSelectMap,
                        onSelectDifficulty = onSelectDifficulty,
                        onTrainNeuralSelfPlay = onTrainNeuralSelfPlay,
                        onTrainNeuralVsBots = onTrainNeuralVsBots,
                        onResetNeuralModel = onResetNeuralModel
                    )
                }

                if (state.menuTab != MenuTab.ONLINE && state.menuTab != MenuTab.PUZZLE) {
                    Button(
                        onClick = onStartGame,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = visual.accent, spotColor = visual.accent)
                            .testTag("start_game_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = visual.accent,
                            contentColor = ObsidianVoid
                        )
                    ) {
                        Text(
                            text = stringResource(R.string.btn_initialize),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            letterSpacing = 3.5.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTabButton(
    label: String,
    selected: Boolean,
    accent: Color,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(9.dp))
            .background(if (selected) accent else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.5.sp,
            letterSpacing = 0.8.sp,
            color = if (selected) ObsidianVoid else TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProtocolSection(visual: BoardVisualSpec, onAcknowledge: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.protocol_heading),
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = TextWhite
        )
        ProtocolBullet(stringResource(R.string.protocol_clone_label), HeroBlueBright, stringResource(R.string.protocol_clone_desc))
        ProtocolBullet(stringResource(R.string.protocol_jump_label), KorePinkBright, stringResource(R.string.protocol_jump_desc))
        ProtocolBullet(stringResource(R.string.protocol_convert_label), TextWhite, stringResource(R.string.protocol_convert_desc))
        ProtocolBullet(stringResource(R.string.protocol_hazard_label), visual.hazardRim, stringResource(R.string.protocol_hazard_desc))
        ProtocolBullet(stringResource(R.string.protocol_pulse_label), visual.accent, stringResource(R.string.protocol_pulse_desc))
        ProtocolBullet(stringResource(R.string.protocol_shield_label), GoldAccent, stringResource(R.string.protocol_shield_desc))
        ProtocolBullet(stringResource(R.string.protocol_neural_label), GoldAccent, stringResource(R.string.protocol_neural_desc))
        ProtocolBullet(stringResource(R.string.protocol_goal_label), TextGray500, stringResource(R.string.protocol_goal_desc))

        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .background(visual.glassPanelFill)
                .border(1.dp, visual.glassBorder, RoundedCornerShape(10.dp))
                .clickable(onClick = onAcknowledge)
                .padding(vertical = 12.dp)
                .testTag("protocol_acknowledge_button"),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = stringResource(R.string.btn_acknowledge).uppercase(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                letterSpacing = 1.sp,
                color = TextWhite
            )
        }
    }
}

@Composable
private fun ProtocolBullet(label: String, labelColor: Color, desc: String) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(text = "•", color = TextGray400, fontSize = 12.sp)
        Text(
            text = buildAnnotatedString {
                withStyle(SpanStyle(color = labelColor, fontWeight = FontWeight.Bold)) {
                    append(label)
                    append(" ")
                }
                withStyle(SpanStyle(color = TextGray400)) {
                    append(desc)
                }
            },
            fontFamily = SpaceGroteskFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 16.sp
        )
    }
}

@Composable
private fun ArcadeSection(arcadeLevel: Int, diffLabel: String, accent: Color) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "CYCLE ${arcadeLevel.toString().padStart(2, '0')}",
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 28.sp,
            letterSpacing = 2.sp,
            color = TextWhite
        )
        Text(
            text = "$diffLabel · HAZARDS ACTIVE",
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 10.sp,
            letterSpacing = 1.5.sp,
            color = accent
        )
    }
}
