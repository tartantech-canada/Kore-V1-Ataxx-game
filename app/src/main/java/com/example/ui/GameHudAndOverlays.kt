package com.example.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.GameMode
import com.example.game.GameUiState
import com.example.game.OnlineStatus
import com.example.game.PUZZLE_CHALLENGES
import com.example.game.PieceAbility
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CloneGreen
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.KorePinkBright
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.OracleBg
import com.example.ui.theme.ScoreCardFill
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextGray400
import com.example.ui.theme.TextGray500
import com.example.ui.theme.TextWhite

@Composable
fun GameHudOverlay(
    state: GameUiState,
    onArmAbility: (PieceAbility) -> Unit,
    onRetryPuzzle: () -> Unit,
    onLeaveOnline: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visual = remember(state.boardTheme) { visualSpecFor(state.boardTheme) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        // Top Scoreboard
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            ScoreCard(
                score = state.heroScore,
                color = state.heroColor,
                label = when {
                    state.isOnlineMode -> if (state.localPlayer == CELL_HERO) stringResource(R.string.online_you_label) else stringResource(R.string.online_opp_label)
                    state.isPassPlayMode -> "P1"
                    else -> null
                },
                active = state.currentTurn == CELL_HERO,
                borderColor = visual.glassBorder,
                contentDesc = stringResource(R.string.cd_hero_score, state.heroScore),
                testTag = "hero_score_card"
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                when (state.gameMode) {
                    GameMode.ONLINE -> {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (state.onlineStatus == OnlineStatus.OPPONENT_LEFT) DangerRed else CloneGreen)
                            )
                            Text(
                                text = state.onlineRoomCode,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                letterSpacing = 1.5.sp,
                                color = TextWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = when {
                                state.onlineStatus == OnlineStatus.OPPONENT_LEFT -> stringResource(R.string.online_opponent_left)
                                state.isLocalTurn -> stringResource(R.string.online_your_turn)
                                else -> stringResource(R.string.online_opponent_turn)
                            },
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            letterSpacing = 1.2.sp,
                            color = if (state.onlineStatus == OnlineStatus.OPPONENT_LEFT) DangerRed else if (state.isLocalTurn) GoldAccent else TextGray400
                        )
                    }

                    GameMode.PUZZLE -> {
                        val title = PUZZLE_CHALLENGES.getOrNull(state.currentPuzzleIndex)?.title ?: "PUZZLE"
                        Text(
                            text = title.uppercase(),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            color = TextWhite
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        val statusText = if (state.isOthelloPuzzle) {
                            if (state.currentTurn == CELL_HERO) {
                                stringResource(R.string.othello_your_turn)
                            } else {
                                stringResource(R.string.othello_ai_turn)
                            }
                        } else {
                            stringResource(R.string.puzzle_moves_left, state.puzzleMovesLeft)
                        }
                        val statusColor = when {
                            state.isOthelloPuzzle -> if (state.currentTurn == CELL_HERO) visual.accent else GoldAccent
                            state.puzzleMovesLeft <= 1 -> visual.hazardRim
                            else -> visual.accent
                        }
                        Text(
                            text = statusText,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.2.sp,
                            color = statusColor
                        )
                    }

                    GameMode.PASS_PLAY -> {
                        Text(
                            text = if (state.currentTurn == CELL_HERO) stringResource(R.string.pnp_p1_turn) else stringResource(R.string.pnp_p2_turn),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.5.sp,
                            color = if (state.currentTurn == CELL_HERO) state.heroColor else state.koreColor
                        )
                        Text(
                            text = "PASS & PLAY",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 7.5.sp,
                            letterSpacing = 1.5.sp,
                            color = TextGray500
                        )
                    }

                    GameMode.ARCADE -> {
                        val personaBadge = if (state.aiPersonality == com.example.game.AiPersonality.NEURAL) {
                            "NEURAL · G${state.neuralStats.generation}"
                        } else {
                            state.aiPersonality.label.uppercase()
                        }
                        Text(
                            text = "CYC: ${state.arcadeLevel}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TextWhite
                        )
                        Text(
                            text = "${state.diffLabel} · $personaBadge",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp,
                            letterSpacing = 1.5.sp,
                            color = visual.accent
                        )
                    }

                    GameMode.CLASSIC -> {
                        val personaBadge = if (state.aiPersonality == com.example.game.AiPersonality.NEURAL) {
                            "NEURAL · GEN ${state.neuralStats.generation}"
                        } else {
                            state.aiPersonality.label.uppercase()
                        }
                        Text(
                            text = state.diffLabel,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 2.sp,
                            color = TextWhite
                        )
                        Text(
                            text = personaBadge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 7.5.sp,
                            letterSpacing = 1.5.sp,
                            color = if (state.aiPersonality == com.example.game.AiPersonality.NEURAL) GoldAccent else visual.accent
                        )
                    }
                }
            }

            ScoreCard(
                score = state.koreScore,
                color = state.koreColor,
                label = when {
                    state.isOnlineMode -> if (state.localPlayer == CELL_KORE) stringResource(R.string.online_you_label) else stringResource(R.string.online_opp_label)
                    state.isPassPlayMode -> "P2"
                    else -> null
                },
                active = state.currentTurn == CELL_KORE,
                borderColor = visual.glassBorder,
                contentDesc = stringResource(R.string.cd_kore_score, state.koreScore),
                testTag = "kore_score_card"
            )
        }

        // Ability Dock (Classic / Arcade / Pass & Play) OR Retry Chip (Puzzle)
        if (state.abilitiesAllowed || state.isPuzzleMode) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (state.armedAbility != null) {
                    Text(
                        text = stringResource(R.string.ability_armed_hint).uppercase(),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp,
                        letterSpacing = 1.2.sp,
                        color = GoldAccent
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (state.abilitiesAllowed) {
                        AbilityPill(
                            label = stringResource(R.string.ability_pulse),
                            icon = Icons.Filled.Bolt,
                            ready = state.activePulseReady && !state.isBusy,
                            armed = state.armedAbility == PieceAbility.PULSE,
                            accent = visual.accent,
                            testTag = "ability_pulse_button",
                            onClick = { onArmAbility(PieceAbility.PULSE) }
                        )
                        AbilityPill(
                            label = stringResource(R.string.ability_shield),
                            icon = Icons.Filled.Shield,
                            ready = state.activeShieldReady && !state.isBusy,
                            armed = state.armedAbility == PieceAbility.SHIELD,
                            accent = GoldAccent,
                            testTag = "ability_shield_button",
                            onClick = { onArmAbility(PieceAbility.SHIELD) }
                        )
                    } else if (state.isPuzzleMode) {
                        AbilityPill(
                            label = stringResource(R.string.btn_retry_puzzle).uppercase(),
                            icon = Icons.Filled.Refresh,
                            ready = true,
                            armed = false,
                            accent = GoldAccent,
                            testTag = "puzzle_retry_hud_button",
                            onClick = onRetryPuzzle
                        )
                    }
                }
            }
        }

        // Online Disconnect Dialog
        if (state.isOnlineMode && state.onlineStatus == OnlineStatus.OPPONENT_LEFT) {
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .clip(RoundedCornerShape(16.dp))
                    .background(OracleBg)
                    .border(1.dp, DangerRed.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.online_opponent_left),
                        fontFamily = CinzelFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = DangerRed
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(visual.glassPanelFill)
                            .border(1.dp, visual.glassBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onLeaveOnline)
                            .padding(horizontal = 24.dp, vertical = 12.dp)
                            .testTag("disconnect_mainframe_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.btn_mainframe).uppercase(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = TextWhite
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AbilityPill(
    label: String,
    icon: ImageVector,
    ready: Boolean,
    armed: Boolean,
    accent: Color,
    testTag: String,
    onClick: () -> Unit
) {
    val bg = when {
        armed -> accent
        ready -> ScoreCardFill
        else -> ScoreCardFill.copy(alpha = 0.35f)
    }
    val fg = when {
        armed -> ObsidianVoid
        ready -> accent
        else -> TextGray500
    }
    val border = if (armed) Color.White else if (ready) accent.copy(alpha = 0.7f) else TextGray500.copy(alpha = 0.25f)

    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(24.dp))
            .background(bg)
            .border(1.2.dp, border, RoundedCornerShape(24.dp))
            .clickable(enabled = ready || armed, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(imageVector = icon, contentDescription = label, tint = fg, modifier = Modifier.size(16.dp))
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                letterSpacing = 1.sp,
                color = fg
            )
        }
    }
}

@Composable
private fun ScoreCard(
    score: Int,
    color: Color,
    label: String?,
    active: Boolean,
    borderColor: Color,
    contentDesc: String,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ScoreCardFill)
            .border(
                width = if (active) 1.5.dp else 1.dp,
                color = if (active) color else borderColor,
                shape = RoundedCornerShape(16.dp)
            )
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .semantics { contentDescription = contentDesc }
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (label != null) {
            Text(
                text = label,
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 7.sp,
                letterSpacing = 1.sp,
                color = if (active) color else TextGray400
            )
        }
        Text(
            text = score.toString(),
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 26.sp,
            color = color
        )
    }
}

@Composable
fun KoreOracleTerminal(
    visible: Boolean,
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 300),
        label = "oracle_alpha"
    )

    if (alpha <= 0.01f) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(bottom = 78.dp, start = 20.dp, end = 20.dp),
        contentAlignment = Alignment.BottomCenter
    ) {
        val shape = RoundedCornerShape(topStart = 4.dp, topEnd = 12.dp, bottomEnd = 12.dp, bottomStart = 4.dp)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .alpha(alpha)
                .shadow(16.dp, shape, ambientColor = accentColor, spotColor = accentColor)
                .clip(shape)
                .background(OracleBg)
                .drawBehind {
                    drawRect(color = accentColor, topLeft = Offset.Zero, size = Size(3.dp.toPx(), size.height))
                }
                .padding(start = 15.dp, end = 12.dp, top = 11.dp, bottom = 11.dp)
                .testTag("kore_oracle_terminal")
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = KorePinkBright, fontWeight = FontWeight.Bold)) {
                        append(stringResource(R.string.oracle_prefix))
                    }
                    withStyle(SpanStyle(color = TextWhite)) {
                        append(text)
                    }
                },
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.5.sp,
                lineHeight = 14.sp,
                letterSpacing = (-0.2).sp
            )
        }
    }
}

@Composable
fun ResultsOverlay(
    state: GameUiState,
    onNextCycle: () -> Unit,
    onNextPuzzle: () -> Unit,
    onRetryPuzzle: () -> Unit,
    onRematch: () -> Unit,
    onMainframe: () -> Unit
) {
    val visual = remember(state.boardTheme) { visualSpecFor(state.boardTheme) }
    val statusText = when {
        state.isDraw -> stringResource(R.string.result_draw)
        state.isPassPlayMode -> if (state.heroScore > state.koreScore) stringResource(R.string.result_p1_wins) else stringResource(R.string.result_p2_wins)
        state.isHeroWinner -> stringResource(R.string.result_success)
        else -> stringResource(R.string.result_failure)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(colors = listOf(visual.bgTop, visual.bgBottom), radius = 1200f)
            )
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(visual.glassFill)
                .border(1.dp, visual.glassBorder, RoundedCornerShape(24.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(26.dp)
        ) {
            Text(
                text = statusText,
                fontFamily = CinzelFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 36.sp,
                color = if (state.isHeroWinner && !state.isDraw) visual.accent else TextWhite,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("results_status_text")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ResultScoreBox(score = state.heroScore, borderColor = state.heroColor, visual = visual, testTag = "results_hero_score")
                ResultScoreBox(score = state.koreScore, borderColor = state.koreColor, visual = visual, testTag = "results_kore_score")
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when {
                    state.isPuzzleMode -> {
                        if (state.showNextPuzzleButton) {
                            ResultActionButton(stringResource(R.string.btn_next_puzzle), GoldAccent, visual, "next_puzzle_button", onNextPuzzle)
                        }
                        ResultActionButton(stringResource(R.string.btn_retry_puzzle), visual.accent, visual, "retry_puzzle_button", onRetryPuzzle)
                    }
                    state.isOnlineMode -> {
                        ResultActionButton(stringResource(R.string.online_rematch), GoldAccent, visual, "rematch_button", onRematch)
                    }
                    state.showContinueButton -> {
                        ResultActionButton(stringResource(R.string.btn_next_cycle), GoldAccent, visual, "next_cycle_button", onNextCycle)
                    }
                }
                ResultActionButton(stringResource(R.string.btn_mainframe), TextWhite, visual, "mainframe_button", onMainframe)
            }
        }
    }
}

@Composable
private fun ResultActionButton(
    label: String,
    accent: Color,
    visual: BoardVisualSpec,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(visual.glassPanelFill)
            .border(1.dp, accent.copy(alpha = 0.7f), RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 15.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            letterSpacing = 1.5.sp,
            color = accent
        )
    }
}

@Composable
private fun ResultScoreBox(
    score: Int,
    borderColor: Color,
    visual: BoardVisualSpec,
    testTag: String
) {
    Box(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(visual.glassPanelFill)
            .drawBehind {
                drawRect(
                    color = borderColor,
                    topLeft = Offset(0f, size.height - 4.dp.toPx()),
                    size = Size(size.width, 4.dp.toPx())
                )
            }
            .padding(vertical = 18.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = score.toString(),
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Black,
            fontSize = 32.sp,
            color = TextWhite
        )
    }
}
