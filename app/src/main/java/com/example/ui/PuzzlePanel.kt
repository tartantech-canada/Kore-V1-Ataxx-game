package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.PUZZLE_CHALLENGES
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CloneGreen
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextGray400
import com.example.ui.theme.TextWhite

@Composable
fun PuzzlePanel(
    visual: BoardVisualSpec,
    solvedIds: Set<String>,
    selectedIndex: Int,
    onSelectAndStartPuzzle: (Int) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "TACTICAL CHALLENGES (${solvedIds.size}/${PUZZLE_CHALLENGES.size})",
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp,
            color = TextWhite
        )

        PUZZLE_CHALLENGES.forEachIndexed { idx, puzzle ->
            val solved = solvedIds.contains(puzzle.id)
            val selected = selectedIndex == idx
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (selected) visual.accent.copy(alpha = 0.16f) else visual.glassPanelFill)
                    .border(
                        width = 1.dp,
                        color = when {
                            solved -> CloneGreen.copy(alpha = 0.7f)
                            selected -> visual.accent
                            else -> visual.glassBorder
                        },
                        shape = RoundedCornerShape(12.dp)
                    )
                    .clickable { onSelectAndStartPuzzle(idx) }
                    .padding(horizontal = 14.dp, vertical = 12.dp)
                    .testTag("puzzle_card_$idx"),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = puzzle.title,
                        fontFamily = CinzelFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = TextWhite
                    )
                    Text(
                        text = puzzle.subtitle,
                        fontFamily = SpaceGroteskFontFamily,
                        fontSize = 10.sp,
                        color = TextGray400
                    )
                }

                if (solved) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = stringResource(R.string.puzzle_solved),
                            tint = CloneGreen,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.puzzle_solved),
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 8.sp,
                            color = CloneGreen
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (puzzle.isOthello) "8×8" else "${puzzle.maxMoves}M",
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = GoldAccent
                        )
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = puzzle.title,
                            tint = visual.accent,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
