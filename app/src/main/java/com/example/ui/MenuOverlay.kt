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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ALL_MAPS
import com.example.game.ATAXX_ARCADE_MAPS
import com.example.game.CELL_HERO
import com.example.game.CELL_KORE
import com.example.game.DIFF_NAMES
import com.example.game.GAME_PALETTE
import com.example.game.GRID_SIZE
import com.example.game.GameUiState
import com.example.game.GridPos
import com.example.game.MapPack
import com.example.game.MenuTab
import com.example.game.SECTOR_MAPS
import com.example.game.SectorMap
import com.example.game.isCornerCell
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GladeCenter
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassBorderSubtle
import com.example.ui.theme.GlassFill
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HeroBlue
import com.example.ui.theme.HeroBlueBright
import com.example.ui.theme.HeroBlueCta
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
    onSelectMapPack: (MapPack) -> Unit,
    onSelectHeroColor: (Int) -> Unit,
    onSelectKoreColor: (Int) -> Unit,
    onSelectStartingTurn: (Int) -> Unit,
    onToggleEditor: () -> Unit,
    onToggleCustomBlock: (Int, Int) -> Unit,
    onClearCustomBlocks: () -> Unit,
    onRandomizeCustomBlocks: () -> Unit,
    onSelectMap: (Int) -> Unit,
    onSelectDifficulty: (Int) -> Unit,
    onStartGame: () -> Unit,
    onHostRoom: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinRoom: (String?) -> Unit,
    onCancelLobby: () -> Unit,
    onRefreshLobby: () -> Unit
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
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 22.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // Header
            Text(
                text = stringResource(R.string.title_kore),
                fontFamily = CinzelFontFamily,
                fontWeight = FontWeight.Black,
                fontSize = 52.sp,
                letterSpacing = (-2).sp,
                color = HeroBlue,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = stringResource(R.string.subtitle_glob_capture).uppercase(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 5.sp,
                color = TextGray500,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(18.dp))

            // Glass Container
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 500.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(GlassFill)
                    .border(1.dp, GlassBorder, RoundedCornerShape(24.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Mode Selector (Classic / Arcade / Online / Protocol)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(GlassPanelFill)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeTabButton(
                        label = stringResource(R.string.mode_classic),
                        selected = state.menuTab == MenuTab.CLASSIC,
                        testTag = "mode_classic_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(MenuTab.CLASSIC) }
                    )
                    ModeTabButton(
                        label = stringResource(R.string.mode_arcade),
                        selected = state.menuTab == MenuTab.ARCADE,
                        testTag = "mode_arcade_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(MenuTab.ARCADE) }
                    )
                    ModeTabButton(
                        label = stringResource(R.string.mode_online),
                        selected = state.menuTab == MenuTab.ONLINE,
                        testTag = "mode_online_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(MenuTab.ONLINE) }
                    )
                    ModeTabButton(
                        label = stringResource(R.string.mode_protocol),
                        selected = state.menuTab == MenuTab.PROTOCOL,
                        testTag = "mode_protocol_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectTab(MenuTab.PROTOCOL) }
                    )
                }

                when (state.menuTab) {
                    MenuTab.PROTOCOL -> ProtocolSection(
                        onAcknowledge = { onSelectTab(MenuTab.CLASSIC) }
                    )

                    MenuTab.ARCADE -> ArcadeSection(arcadeLevel = state.arcadeLevel)

                    MenuTab.ONLINE -> OnlinePanel(
                        state = state,
                        onHostRoom = onHostRoom,
                        onJoinCodeChange = onJoinCodeChange,
                        onJoinRoom = onJoinRoom,
                        onCancelLobby = onCancelLobby,
                        onRefreshLobby = onRefreshLobby
                    )

                    MenuTab.CLASSIC -> ClassicSection(
                        state = state,
                        onSelectMapPack = onSelectMapPack,
                        onSelectHeroColor = onSelectHeroColor,
                        onSelectKoreColor = onSelectKoreColor,
                        onSelectStartingTurn = onSelectStartingTurn,
                        onToggleEditor = onToggleEditor,
                        onToggleCustomBlock = onToggleCustomBlock,
                        onClearCustomBlocks = onClearCustomBlocks,
                        onRandomizeCustomBlocks = onRandomizeCustomBlocks,
                        onSelectMap = onSelectMap,
                        onSelectDifficulty = onSelectDifficulty
                    )
                }

                // Trigger Button (INITIALIZE) — hidden on Online tab since Host/Join buttons control flow
                if (state.menuTab != MenuTab.ONLINE) {
                    Button(
                        onClick = onStartGame,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .shadow(12.dp, RoundedCornerShape(12.dp), ambientColor = HeroBlue, spotColor = HeroBlue)
                            .testTag("start_game_button"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = HeroBlueCta,
                            contentColor = TextWhite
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
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) HeroBlue else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 2.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            letterSpacing = 0.6.sp,
            color = TextWhite,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ProtocolSection(onAcknowledge: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 6.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.protocol_heading),
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            color = TextWhite
        )

        ProtocolBullet(
            label = stringResource(R.string.protocol_clone_label),
            labelColor = HeroBlueBright,
            desc = stringResource(R.string.protocol_clone_desc)
        )
        ProtocolBullet(
            label = stringResource(R.string.protocol_jump_label),
            labelColor = KorePinkBright,
            desc = stringResource(R.string.protocol_jump_desc)
        )
        ProtocolBullet(
            label = stringResource(R.string.protocol_convert_label),
            labelColor = TextWhite,
            desc = stringResource(R.string.protocol_convert_desc)
        )
        ProtocolBullet(
            label = stringResource(R.string.protocol_goal_label),
            labelColor = TextGray500,
            desc = stringResource(R.string.protocol_goal_desc)
        )

        Spacer(modifier = Modifier.height(4.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .clip(RoundedCornerShape(10.dp))
                .background(GlassPanelFill)
                .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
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
            fontSize = 12.sp,
            lineHeight = 18.sp
        )
    }
}

@Composable
private fun ArcadeSection(arcadeLevel: Int) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "CYCLE ${arcadeLevel.toString().padStart(2, '0')}",
            fontFamily = CinzelFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 26.sp,
            letterSpacing = 2.sp,
            color = TextWhite
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ClassicSection(
    state: GameUiState,
    onSelectMapPack: (MapPack) -> Unit,
    onSelectHeroColor: (Int) -> Unit,
    onSelectKoreColor: (Int) -> Unit,
    onSelectStartingTurn: (Int) -> Unit,
    onToggleEditor: () -> Unit,
    onToggleCustomBlock: (Int, Int) -> Unit,
    onClearCustomBlocks: () -> Unit,
    onRandomizeCustomBlocks: () -> Unit,
    onSelectMap: (Int) -> Unit,
    onSelectDifficulty: (Int) -> Unit
) {
    val visibleMaps: List<IndexedValue<SectorMap>> = when (state.mapPack) {
        MapPack.ALL -> ALL_MAPS.withIndex().toList()
        MapPack.SECTOR -> SECTOR_MAPS.withIndex().toList()
        MapPack.ARCADE_19 -> ATAXX_ARCADE_MAPS.mapIndexed { idx, map ->
            IndexedValue(SECTOR_MAPS.size + idx, map)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Hero Tint & Kore Tint
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(GlassPanelFill)
                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GAME_PALETTE.forEachIndexed { idx, opt ->
                        ColorDot(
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
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GAME_PALETTE.forEachIndexed { idx, opt ->
                        ColorDot(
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
                Text(
                    text = stringResource(R.string.label_first_move).uppercase(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.sp,
                    letterSpacing = 1.sp,
                    color = TextGray500
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(GlassPanelFill)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SmallCtaButton(
                        label = stringResource(R.string.btn_hero),
                        selected = state.startingTurn == CELL_HERO,
                        testTag = "start_hero_button",
                        modifier = Modifier.weight(1f),
                        onClick = { onSelectStartingTurn(CELL_HERO) }
                    )
                    SmallCtaButton(
                        label = stringResource(R.string.btn_kore),
                        selected = state.startingTurn == CELL_KORE,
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
                    .background(if (state.isEditorVisible) GoldAccent else GlassPanelFill)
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
                    letterSpacing = 0.8.sp,
                    color = if (state.isEditorVisible) ObsidianVoid else GoldAccent,
                    maxLines = 1
                )
            }
        }

        // Collapsible Architect Editor
        AnimatedVisibility(
            visible = state.isEditorVisible,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(GlassPanelFill)
                    .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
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
                                val locked = isCornerCell(r, c)
                                val blocked = state.customBlocks.contains(GridPos(r, c))
                                val cellCd = stringResource(R.string.cd_editor_cell, r + 1, c + 1)
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(
                                            when {
                                                locked -> HeroBlue.copy(alpha = 0.30f)
                                                blocked -> DangerRed
                                                else -> Color.Transparent
                                            }
                                        )
                                        .border(
                                            width = 1.dp,
                                            color = if (blocked) DangerRed.copy(alpha = 0.8f) else GlassBorderSubtle,
                                            shape = RoundedCornerShape(3.dp)
                                        )
                                        .clickable(enabled = !locked) { onToggleCustomBlock(r, c) }
                                        .semantics { contentDescription = cellCd }
                                        .testTag("editor_cell_${r}_$c")
                                )
                            }
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SmallCtaButton(
                        label = stringResource(R.string.btn_clean),
                        selected = false,
                        testTag = "editor_clean_button",
                        onClick = onClearCustomBlocks
                    )
                    SmallCtaButton(
                        label = stringResource(R.string.btn_noise),
                        selected = false,
                        testTag = "editor_noise_button",
                        onClick = onRandomizeCustomBlocks
                    )
                }
            }
        }

        // Sector Maps & Ataxx 19 Arcade Boards selector
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.label_sector_maps).uppercase(),
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 1.8.sp,
                    color = TextGray400
                )
                Text(
                    text = state.selectedMapLabel,
                    fontFamily = JetBrainsMonoFontFamily,
                    fontSize = 9.sp,
                    color = if (state.currentMapIndex >= SECTOR_MAPS.size) GoldAccent else HeroBlueBright,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PackChip(
                    label = stringResource(R.string.map_pack_all),
                    selected = state.mapPack == MapPack.ALL,
                    accent = HeroBlue,
                    testTag = "pack_all_chip",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMapPack(MapPack.ALL) }
                )
                PackChip(
                    label = stringResource(R.string.map_pack_sector),
                    selected = state.mapPack == MapPack.SECTOR,
                    accent = HeroBlue,
                    testTag = "pack_sector_chip",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMapPack(MapPack.SECTOR) }
                )
                PackChip(
                    label = stringResource(R.string.map_pack_arcade),
                    selected = state.mapPack == MapPack.ARCADE_19,
                    accent = GoldAccent,
                    testTag = "pack_arcade19_chip",
                    modifier = Modifier.weight(1f),
                    onClick = { onSelectMapPack(MapPack.ARCADE_19) }
                )
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 48.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(126.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                contentPadding = PaddingValues(end = 2.dp)
            ) {
                items(visibleMaps, key = { it.index }) { entry ->
                    MapPreviewCard(
                        map = entry.value,
                        selected = state.currentMapIndex == entry.index,
                        testTag = "map_card_${entry.index}",
                        onClick = { onSelectMap(entry.index) }
                    )
                }
            }
        }

        // Logic Level selector (4 x 2 grid)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = stringResource(R.string.label_logic_level).uppercase(),
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.sp,
                letterSpacing = 1.8.sp,
                color = TextGray400
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (rowIdx in 0..1) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (colIdx in 0..3) {
                            val diffIndex = rowIdx * 4 + colIdx
                            SmallCtaButton(
                                label = DIFF_NAMES[diffIndex],
                                selected = state.currentDiff == diffIndex,
                                testTag = "diff_button_$diffIndex",
                                modifier = Modifier.weight(1f),
                                onClick = { onSelectDifficulty(diffIndex) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PackChip(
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
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.22f) else GlassPanelFill)
            .border(
                width = 1.dp,
                color = if (selected) accent else GlassBorder,
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = JetBrainsMonoFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 9.sp,
            color = if (selected) TextWhite else TextGray400,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ColorDot(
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
            .size(28.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick)
            .semantics { contentDescription = cd }
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(if (selected) 26.dp else 22.dp)
                .then(
                    if (selected) {
                        Modifier.shadow(8.dp, CircleShape, ambientColor = color, spotColor = color)
                    } else {
                        Modifier
                    }
                )
                .clip(CircleShape)
                .background(color)
                .border(
                    width = 2.dp,
                    color = if (selected) TextWhite else Color.Transparent,
                    shape = CircleShape
                )
        )
    }
}

@Composable
private fun SmallCtaButton(
    label: String,
    selected: Boolean,
    testTag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) HeroBlue else GlassPanelFill)
            .border(
                width = 1.dp,
                color = if (selected) HeroBlue else GlassBorder,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label.uppercase(),
            fontFamily = SpaceGroteskFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            letterSpacing = 0.8.sp,
            color = TextWhite,
            maxLines = 1
        )
    }
}

@Composable
private fun MapPreviewCard(
    map: SectorMap,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val blockSet = map.blocks.toSet()
    val accent = if (map.isArcadePack) GoldAccent else HeroBlue
    val cd = stringResource(R.string.cd_map_preview, map.name)
    Column(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(5.dp))
            .background(if (selected) accent.copy(alpha = 0.16f) else Color.Transparent)
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = when {
                    selected -> accent
                    map.isArcadePack -> GoldAccent.copy(alpha = 0.28f)
                    else -> GlassBorder
                },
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
                    val isBlocked = blockSet.contains(GridPos(r, c))
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .background(
                                when {
                                    isBlocked && map.isArcadePack -> GoldAccent.copy(alpha = 0.60f)
                                    isBlocked -> TextWhite.copy(alpha = 0.42f)
                                    else -> GlassPanelFill
                                }
                            )
                    )
                }
            }
        }
    }
}
