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
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.game.GameUiState
import com.example.game.OnlineStatus
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CloneGreen
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GladeCenter
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassFill
import com.example.ui.theme.GlassPanelFill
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
    onLeaveOnline: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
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
                label = if (state.isOnlineMode) {
                    if (state.localPlayer == CELL_HERO) stringResource(R.string.online_you_label)
                    else stringResource(R.string.online_opp_label)
                } else null,
                contentDesc = stringResource(R.string.cd_hero_score, state.heroScore),
                testTag = "hero_score_card"
            )

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.isOnlineMode) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.onlineStatus == OnlineStatus.OPPONENT_LEFT) DangerRed else CloneGreen
                                )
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
                            state.onlineStatus == OnlineStatus.OPPONENT_LEFT ->
                                stringResource(R.string.online_opponent_left)
                            state.isLocalTurn ->
                                stringResource(R.string.online_your_turn)
                            else ->
                                stringResource(R.string.online_opponent_turn)
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        letterSpacing = 1.2.sp,
                        color = when {
                            state.onlineStatus == OnlineStatus.OPPONENT_LEFT -> DangerRed
                            state.isLocalTurn -> GoldAccent
                            else -> TextGray400
                        }
                    )
                } else {
                    if (state.isArcadeMode) {
                        Text(
                            text = "CYC: ${state.arcadeLevel}",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TextWhite
                        )
                    }
                    Text(
                        text = state.diffLabel,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 8.sp,
                        letterSpacing = 2.sp,
                        color = TextGray500
                    )
                }
            }

            ScoreCard(
                score = state.koreScore,
                color = state.koreColor,
                label = if (state.isOnlineMode) {
                    if (state.localPlayer == CELL_KORE) stringResource(R.string.online_you_label)
                    else stringResource(R.string.online_opp_label)
                } else null,
                contentDesc = stringResource(R.string.cd_kore_score, state.koreScore),
                testTag = "kore_score_card"
            )
        }

        // If online opponent disconnects mid-match, offer clean return to Mainframe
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
                            .background(GlassPanelFill)
                            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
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
private fun ScoreCard(
    score: Int,
    color: Color,
    label: String?,
    contentDesc: String,
    testTag: String
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(ScoreCardFill)
            .border(1.dp, GlassBorder, RoundedCornerShape(16.dp))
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
                color = TextGray400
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
            .padding(bottom = 36.dp, start = 20.dp, end = 20.dp),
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
                    drawRect(
                        color = accentColor,
                        topLeft = Offset.Zero,
                        size = Size(3.dp.toPx(), size.height)
                    )
                }
                .padding(start = 15.dp, end = 12.dp, top = 12.dp, bottom = 12.dp)
                .testTag("kore_oracle_terminal")
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = KorePinkBright, fontWeight = FontWeight.Bold)) {
                        append(stringResource(R.string.oracle_prefix))
                    }
                    withStyle(SpanStyle(color = TextWhite)) {
                        append(text.ifEmpty { "" })
                    }
                },
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                lineHeight = 15.sp,
                letterSpacing = (-0.2).sp
            )
        }
    }
}

@Composable
fun ResultsOverlay(
    state: GameUiState,
    onNextCycle: () -> Unit,
    onRematch: () -> Unit,
    onMainframe: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(GladeCenter, ObsidianVoid),
                    radius = 1200f
                )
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
                .background(GlassFill)
                .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(28.dp)
        ) {
            Text(
                text = if (state.isHeroWinner) {
                    stringResource(R.string.result_success)
                } else {
                    stringResource(R.string.result_failure)
                },
                fontFamily = CinzelFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 38.sp,
                color = TextWhite,
                textAlign = TextAlign.Center,
                modifier = Modifier.testTag("results_status_text")
            )

            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                ResultScoreBox(
                    score = state.heroScore,
                    borderColor = state.heroColor,
                    testTag = "results_hero_score"
                )
                ResultScoreBox(
                    score = state.koreScore,
                    borderColor = state.koreColor,
                    testTag = "results_kore_score"
                )
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (state.isOnlineMode) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GlassPanelFill)
                            .border(1.dp, GoldAccent, RoundedCornerShape(10.dp))
                            .clickable(onClick = onRematch)
                            .padding(vertical = 16.dp)
                            .testTag("rematch_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.online_rematch),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            color = GoldAccent
                        )
                    }
                } else if (state.showContinueButton) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GlassPanelFill)
                            .border(1.dp, GoldAccent, RoundedCornerShape(10.dp))
                            .clickable(onClick = onNextCycle)
                            .padding(vertical = 16.dp)
                            .testTag("next_cycle_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.btn_next_cycle).uppercase(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            color = GoldAccent
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassPanelFill)
                        .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                        .clickable(onClick = onMainframe)
                        .padding(vertical = 16.dp)
                        .testTag("mainframe_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.btn_mainframe).uppercase(),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        letterSpacing = 1.5.sp,
                        color = TextWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun ResultScoreBox(
    score: Int,
    borderColor: Color,
    testTag: String
) {
    Box(
        modifier = Modifier
            .width(96.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(GlassPanelFill)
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
