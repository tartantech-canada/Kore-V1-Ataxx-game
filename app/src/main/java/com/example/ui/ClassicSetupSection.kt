package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ALL_MAPS
import com.example.game.ATAXX_ARCADE_MAPS
import com.example.game.AiPersonality
import com.example.game.BoardTheme
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.DIFF_NAMES
import com.example.game.GAME_PALETTE
import com.example.game.GRID_SIZE
import com.example.game.GameUiState
import com.example.game.GridPos
import com.example.game.MapPack
import com.example.game.PieceStyle
import com.example.game.SECTOR_MAPS
import com.example.game.SPECIAL_MAPS
import com.example.game.SectorMap
import com.example.game.isCornerCell
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HeroBlue
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextGray400
import com.example.ui.theme.TextGray500
import com.example.ui.theme.TextWhite

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ClassicSetupSection(
    state: GameUiState,
    visual: BoardVisualSpec,
    showAiControls: Boolean,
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
    onTrainNeuralSelfPlay: () -> Unit,
    onTrainNeuralVsBots: () -> Unit,
    onResetNeuralModel: () -> Unit
) {
    val visibleMaps: List<IndexedValue<SectorMap>> = when (state.mapPack) {
        MapPack.ALL -> ALL_MAPS.withIndex().toList()
        MapPack.SECTOR -> ALL_MAPS.withIndex().filter { it.value.category == MapPack.SECTOR }
        MapPack.ARCADE_19 -> ALL_MAPS.withIndex().filter { it.value.category == MapPack.ARCADE_19 }
        MapPack.SPECIAL -> ALL_MAPS.withIndex().filter { it.value.category == MapPack.SPECIAL }
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Visual Theme picker
        SectionLabel(stringResource(R.string.label_visual_theme))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            BoardTheme.entries.forEach { theme ->
                CompactChoiceButton(
                    label = theme.label,
                    selected = state.boardTheme == theme,
                    accent = visual.accent,
                    visual = visual,
                    testTag = "theme_${theme.name.lowercase()}",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectBoardTheme(theme) }
                )
            }
        }

        // Piece Style picker
        SectionLabel(stringResource(R.string.label_piece_style))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            PieceStyle.entries.forEach { style ->
                CompactChoiceButton(
                    label = style.label,
                    selected = state.pieceStyle == style,
                    accent = visual.accent,
                    visual = visual,
                    testTag = "piece_${style.name.lowercase()}",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectPieceStyle(style) }
                )
            }
        }

        // P1 & P2 Tint pickers
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(visual.glassPanelFill)
                .border(1.dp, visual.glassBorder, RoundedCornerShape(12.dp))
                .padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.label_hero_tint).uppercase(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    letterSpacing = 1.sp,
                    color = TextGray500
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GAME_PALETTE.forEachIndexed { idx, opt ->
                        ColorDotSwatch(
                            color = opt.color,
                            colorName = opt.name,
                            selected = state.heroColorIndex == idx,
                            testTag = "hero_color_$idx",
                            onClick = { onSelectHeroColor(idx) }
                        )
                    }
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.label_kore_tint).uppercase(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    letterSpacing = 1.sp,
                    color = TextGray500
                )
                Spacer(modifier = Modifier.height(6.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    GAME_PALETTE.forEachIndexed { idx, opt ->
                        ColorDotSwatch(
                            color = opt.color,
                            colorName = opt.name,
                            selected = state.koreColorIndex == idx,
                            testTag = "kore_color_$idx",
                            onClick = { onSelectKoreColor(idx) }
                        )
                    }
                }
            }
        }

        // First Move & Architect Editor toggle
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                SectionLabel(stringResource(R.string.label_first_move))
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(visual.glassPanelFill)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    CompactChoiceButton(
                        label = stringResource(R.string.btn_hero),
                        selected = state.startingTurn == CELL_HERO,
                        accent = visual.accent,
                        visual = visual,
                        testTag = "start_hero_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectStartingTurn(CELL_HERO) }
                    )
                    CompactChoiceButton(
                        label = stringResource(R.string.btn_kore),
                        selected = state.startingTurn == CELL_KORE,
                        accent = visual.accent,
                        visual = visual,
                        testTag = "start_kore_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectStartingTurn(CELL_KORE) }
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(if (state.isEditorVisible) GoldAccent else visual.glassPanelFill)
                    .border(1.dp, GoldAccent, RoundedCornerShape(10.dp))
                    .clickable(onClick = onToggleEditor)
                    .padding(vertical = 12.dp, horizontal = 8.dp)
                    .testTag("toggle_editor_button"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.btn_architect_editor).uppercase(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp,
                    letterSpacing = 1.sp,
                    color = if (state.isEditorVisible) ObsidianVoid else GoldAccent
                )
            }
        }

        // Collapsible 3-state Architect Editor (Empty -> Block -> Hazard)
        AnimatedVisibility(
            visible = state.isEditorVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(visual.glassPanelFill)
                    .border(1.dp, visual.glassBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.editor_hint),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 8.sp,
                    color = TextGray400
                )
                Column(
                    modifier = Modifier.widthIn(max = 260.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    for (r in 0 until GRID_SIZE) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            for (c in 0 until GRID_SIZE) {
                                val pos = GridPos(r, c)
                                val locked = isCornerCell(r, c)
                                val blocked = state.customBlocks.contains(pos)
                                val hazard = state.customHazards.contains(pos)
                                val cellCd = stringResource(R.string.cd_editor_cell, r + 1, c + 1)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            when {
                                                locked -> visual.accent.copy(alpha = 0.28f)
                                                blocked -> DangerRed
                                                hazard -> visual.hazardRim
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = when {
                                                blocked -> DangerRed
                                                hazard -> visual.hazardCore
                                                else -> visual.glassBorder
                                            },
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                        .clickable(enabled = !locked) { onCycleCustomCell(r, c) }
                                        .semantics { contentDescription = cellCd }
                                        .testTag("editor_cell_${r}_$c"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (hazard) {
                                        Text(
                                            text = "!",
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = ObsidianVoid
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CompactChoiceButton(
                        label = stringResource(R.string.btn_clean),
                        selected = false,
                        accent = visual.accent,
                        visual = visual,
                        testTag = "editor_clean_button",
                        onClick = onClearCustomBlocks
                    )
                    CompactChoiceButton(
                        label = stringResource(R.string.btn_noise),
                        selected = false,
                        accent = visual.accent,
                        visual = visual,
                        testTag = "editor_noise_button",
                        onClick = onRandomizeCustomBlocks
                    )
                }
            }
        }

        // Deduplicated Board Catalog
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("${stringResource(R.string.label_sector_maps)} (${ALL_MAPS.size})")
                Text(
                    text = state.selectedMapLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = visual.accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                PackFilterChip("${stringResource(R.string.map_pack_all)} (${ALL_MAPS.size})", state.mapPack == MapPack.ALL, visual.accent, visual, "pack_all_chip", Modifier.weight(1f)) { onSelectMapPack(MapPack.ALL) }
                PackFilterChip("${stringResource(R.string.map_pack_sector)} (${SECTOR_MAPS.size})", state.mapPack == MapPack.SECTOR, HeroBlue, visual, "pack_sector_chip", Modifier.weight(1f)) { onSelectMapPack(MapPack.SECTOR) }
                PackFilterChip("${stringResource(R.string.map_pack_arcade)} (${ATAXX_ARCADE_MAPS.size})", state.mapPack == MapPack.ARCADE_19, GoldAccent, visual, "pack_arcade_chip", Modifier.weight(1f)) { onSelectMapPack(MapPack.ARCADE_19) }
                PackFilterChip("${stringResource(R.string.map_pack_special)} (${SPECIAL_MAPS.size})", state.mapPack == MapPack.SPECIAL, visual.hazardCore, visual, "pack_special_chip", Modifier.weight(1f)) { onSelectMapPack(MapPack.SPECIAL) }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 46.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp),
                contentPadding = PaddingValues(end = 2.dp)
            ) {
                items(visibleMaps, key = { it.index }) { entry ->
                    MapPreviewTile(
                        map = entry.value,
                        selected = state.currentMapIndex == entry.index,
                        visual = visual,
                        testTag = "map_card_${entry.index}",
                        onClick = { onSelectMap(entry.index) }
                    )
                }
            }
        }

        // AI Personalities (5 personalities in balanced 2-row grid) & Numbered Difficulty Levels (1–8)
        if (showAiControls) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(stringResource(R.string.label_ai_personality))
                val personas = AiPersonality.entries
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    personas.take(3).forEach { persona ->
                        AiPersonaChip(
                            persona = persona,
                            selected = state.aiPersonality == persona,
                            visual = visual,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectAiPersonality(persona) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    personas.drop(3).forEach { persona ->
                        AiPersonaChip(
                            persona = persona,
                            selected = state.aiPersonality == persona,
                            visual = visual,
                            modifier = Modifier.weight(1f),
                            onClick = { onSelectAiPersonality(persona) }
                        )
                    }
                }

                AnimatedVisibility(
                    visible = state.aiPersonality == AiPersonality.NEURAL,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut()
                ) {
                    NeuralLabCard(
                        stats = state.neuralStats,
                        isTraining = state.isNeuralTraining,
                        trainingProgress = state.neuralTrainingProgress,
                        trainingLabel = state.neuralTrainingLabel,
                        visual = visual,
                        onTrainSelfPlay = onTrainNeuralSelfPlay,
                        onTrainVsBots = onTrainNeuralVsBots,
                        onResetModel = onResetNeuralModel,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                SectionLabel(stringResource(R.string.label_logic_level))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    DIFF_NAMES.forEachIndexed { idx, num ->
                        val selected = state.currentDiff == idx
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (selected) visual.accent else visual.glassPanelFill)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) visual.accent else visual.glassBorder,
                                    shape = RoundedCornerShape(8.dp)
                                )
                                .clickable { onSelectDifficulty(idx) }
                                .padding(vertical = 10.dp)
                                .testTag("diff_button_$idx"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = num,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (selected) ObsidianVoid else TextWhite
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AiPersonaChip(
    persona: AiPersonality,
    selected: Boolean,
    visual: BoardVisualSpec,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val accent = if (persona == AiPersonality.NEURAL) GoldAccent else visual.accent
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else visual.glassPanelFill)
            .border(
                width = 1.dp,
                color = if (selected) accent else visual.glassBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag("persona_${persona.name.lowercase()}"),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = persona.label.uppercase(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                color = if (selected) TextWhite else TextGray400,
                maxLines = 1
            )
            Text(
                text = persona.tag,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 7.sp,
                color = if (selected) accent else TextGray500,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text.uppercase(),
        fontFamily = SpaceGroteskFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 8.sp,
        letterSpacing = 1.4.sp,
        color = TextGray400
    )
}

@Composable
private fun CompactChoiceButton(
    label: String,
    selected: Boolean,
    accent: Color,
    visual: BoardVisualSpec,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent else visual.glassPanelFill)
            .border(
                width = 1.dp,
                color = if (selected) accent else visual.glassBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 6.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
            color = if (selected) ObsidianVoid else TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun PackFilterChip(
    label: String,
    selected: Boolean,
    accent: Color,
    visual: BoardVisualSpec,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(7.dp))
            .background(if (selected) accent.copy(alpha = 0.24f) else visual.glassPanelFill)
            .border(
                width = 1.dp,
                color = if (selected) accent else visual.glassBorder,
                shape = RoundedCornerShape(7.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 2.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 7.5.sp,
            color = if (selected) TextWhite else TextGray400,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ColorDotSwatch(
    color: Color,
    colorName: String,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val cd = stringResource(R.string.cd_color_swatch, colorName)
    Box(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .size(26.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 24.dp else 20.dp)
                .then(if (selected) Modifier.shadow(6.dp, CircleShape, ambientColor = color, spotColor = color) else Modifier)
                .clip(CircleShape)
                .background(color)
                .border(2.dp, if (selected) TextWhite else Color.Transparent, CircleShape)
        )
    }
}

@Composable
private fun MapPreviewTile(
    map: SectorMap,
    selected: Boolean,
    visual: BoardVisualSpec,
    testTag: String,
    onClick: () -> Unit
) {
    val blockSet = map.blocks.toSet()
    val hazardSet = map.hazards.toSet()
    val accent = when (map.category) {
        MapPack.ARCADE_19 -> GoldAccent
        MapPack.SPECIAL -> visual.hazardCore
        else -> visual.accent
    }
    val cd = stringResource(R.string.cd_map_preview, map.name)
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) accent else accent.copy(alpha = 0.28f),
                shape = RoundedCornerShape(5.dp)
            )
            .clickable(onClick = onClick)
            .padding(3.dp)
            .semantics { contentDescription = cd }
            .testTag(testTag),
        verticalArrangement = Arrangement.spacedBy(1.dp)
    ) {
        for (r in 0 until GRID_SIZE) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                horizontalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                for (c in 0 until GRID_SIZE) {
                    val pos = GridPos(r, c)
                    val color = when {
                        hazardSet.contains(pos) -> visual.hazardRim
                        blockSet.contains(pos) -> accent.copy(alpha = 0.58f)
                        else -> visual.glassPanelFill
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(color)
                    )
                }
            }
        }
    }
}
