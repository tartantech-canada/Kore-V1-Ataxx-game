package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.NeuralStats
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextGray400
import com.example.ui.theme.TextGray500
import com.example.ui.theme.TextWhite
import java.util.Locale

@Composable
fun NeuralLabCard(
    stats: NeuralStats,
    isTraining: Boolean,
    trainingProgress: Float,
    trainingLabel: String,
    visual: BoardVisualSpec,
    onTrainSelfPlay: () -> Unit,
    onTrainVsBots: () -> Unit,
    onResetModel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(visual.glassPanelFill)
            .border(1.dp, visual.accent.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
            .padding(11.dp)
            .testTag("neural_lab_card"),
        verticalArrangement = Arrangement.spacedBy(9.dp)
    ) {
        // Header row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Psychology,
                    contentDescription = stringResource(R.string.neural_lab_title),
                    tint = visual.accent,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.neural_lab_title),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp,
                    letterSpacing = 1.2.sp,
                    color = TextWhite
                )
            }
            Text(
                text = "108→64→32→1 · ${stats.weightsCount}W",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 7.5.sp,
                color = visual.accent
            )
        }

        // Live telemetry strip
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeuralMetricTile(
                label = stringResource(R.string.neural_stat_gen),
                value = stats.generation.toString(),
                accent = visual.accent,
                modifier = Modifier.weight(1f)
            )
            NeuralMetricTile(
                label = stringResource(R.string.neural_stat_games),
                value = stats.gamesTrained.toString(),
                accent = TextWhite,
                modifier = Modifier.weight(1f)
            )
            NeuralMetricTile(
                label = stringResource(R.string.neural_stat_loss),
                value = if (stats.totalUpdates > 0) String.format(Locale.US, "%.3f", stats.lastLoss) else "—",
                accent = GoldAccent,
                modifier = Modifier.weight(1f)
            )
            NeuralMetricTile(
                label = stringResource(R.string.neural_stat_winrate),
                value = if (stats.humanGames + stats.botGames > 0) {
                    "${(stats.recentWinRate * 100f).toInt()}%"
                } else {
                    "—"
                },
                accent = visual.accent,
                modifier = Modifier.weight(1f)
            )
        }

        // Breakdown by training source
        Text(
            text = stringResource(
                R.string.neural_source_breakdown,
                stats.humanGames,
                stats.botGames,
                stats.selfPlayGames,
                stats.replaySize
            ),
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 7.5.sp,
            color = TextGray400,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        // Training progress bar
        if (isTraining) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = trainingLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    color = GoldAccent
                )
                LinearProgressIndicator(
                    progress = { trainingProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp)),
                    color = visual.accent,
                    trackColor = ObsidianVoid
                )
            }
        } else {
            Spacer(modifier = Modifier.height(1.dp))
        }

        // Actions: Self-Play, vs Bots, Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            NeuralActionButton(
                label = stringResource(R.string.neural_btn_self_play),
                icon = Icons.Filled.AutoAwesome,
                accent = visual.accent,
                enabled = !isTraining,
                testTag = "neural_self_play_button",
                modifier = Modifier.weight(1.2f),
                onClick = onTrainSelfPlay
            )
            NeuralActionButton(
                label = stringResource(R.string.neural_btn_vs_bots),
                icon = Icons.Filled.SmartToy,
                accent = GoldAccent,
                enabled = !isTraining,
                testTag = "neural_vs_bots_button",
                modifier = Modifier.weight(1.1f),
                onClick = onTrainVsBots
            )
            NeuralActionButton(
                label = stringResource(R.string.neural_btn_reset),
                icon = Icons.Filled.RestartAlt,
                accent = DangerRed,
                enabled = !isTraining && stats.gamesTrained > 0,
                testTag = "neural_reset_button",
                modifier = Modifier.weight(0.8f),
                onClick = onResetModel
            )
        }
    }
}

@Composable
private fun NeuralMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ObsidianVoid.copy(alpha = 0.55f))
            .border(1.dp, accent.copy(alpha = 0.22f), RoundedCornerShape(8.dp))
            .padding(vertical = 6.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            fontFamily = JetBrainsMonoFontFamily,
            fontSize = 6.5.sp,
            letterSpacing = 0.8.sp,
            color = TextGray500,
            maxLines = 1
        )
        Text(
            text = value,
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 11.sp,
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun NeuralActionButton(
    label: String,
    icon: ImageVector,
    accent: Color,
    enabled: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .alpha(if (enabled) 1f else 0.42f)
            .clip(RoundedCornerShape(8.dp))
            .background(accent.copy(alpha = 0.14f))
            .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(vertical = 9.dp, horizontal = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 8.sp,
                color = TextWhite,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
