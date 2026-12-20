package com.example.ui

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.ALL_MAPS
import com.example.game.GAME_PALETTE
import com.example.game.GameUiState
import com.example.game.OnlineStatus
import com.example.ui.theme.CinzelFontFamily
import com.example.ui.theme.CloneGreen
import com.example.ui.theme.DangerRed
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassPanelFill
import com.example.ui.theme.GoldAccent
import com.example.ui.theme.HeroBlue
import com.example.ui.theme.HeroBlueCta
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.ObsidianVoid
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextGray400
import com.example.ui.theme.TextGray500
import com.example.ui.theme.TextWhite

@Composable
fun OnlinePanel(
    state: GameUiState,
    onHostRoom: () -> Unit,
    onJoinCodeChange: (String) -> Unit,
    onJoinRoom: (String?) -> Unit,
    onCancelLobby: () -> Unit,
    onRefreshLobby: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedToast = stringResource(R.string.online_code_copied)

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Relay info & live status badge
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(GlassPanelFill)
                .border(1.dp, GlassBorder, RoundedCornerShape(12.dp))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.online_title),
                    fontFamily = CinzelFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = TextWhite
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(8.dp)
                            .clip(CircleShape)
                            .background(if (state.isRelayReady) CloneGreen else GoldAccent)
                    )
                    Text(
                        text = state.connectedRelayLabel ?: "connecting...",
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 8.sp,
                        color = if (state.isRelayReady) CloneGreen else TextGray400
                    )
                }
            }
            Text(
                text = stringResource(R.string.online_subtitle),
                fontFamily = SpaceGroteskFontFamily,
                fontSize = 10.sp,
                color = TextGray400
            )
            Text(
                text = "${stringResource(R.string.online_uses_selected_board)}: ${state.selectedMapLabel}",
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 9.sp,
                color = HeroBlue
            )
        }

        if (state.onlineError != null) {
            Text(
                text = state.onlineError,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 10.sp,
                color = DangerRed,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        when (state.onlineStatus) {
            OnlineStatus.HOSTING_WAIT -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassPanelFill)
                        .border(1.dp, GoldAccent.copy(alpha = 0.7f), RoundedCornerShape(16.dp))
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = stringResource(R.string.online_waiting),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        letterSpacing = 1.sp,
                        color = GoldAccent
                    )
                    Text(
                        text = state.onlineRoomCode,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 36.sp,
                        letterSpacing = 6.sp,
                        color = TextWhite,
                        modifier = Modifier.testTag("online_room_code_text")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassPanelFill)
                                .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                                .clickable {
                                    clipboard.setText(AnnotatedString(state.onlineRoomCode))
                                    Toast.makeText(context, copiedToast, Toast.LENGTH_SHORT).show()
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("copy_room_code_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.ContentCopy,
                                    contentDescription = stringResource(R.string.cd_copy_code),
                                    tint = TextWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.online_copy_code).uppercase(),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = TextWhite
                                )
                            }
                        }

                        val shareMsg = stringResource(R.string.online_share_message, state.onlineRoomCode)
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .background(HeroBlueCta)
                                .clickable {
                                    val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, shareMsg)
                                    }
                                    context.startActivity(Intent.createChooser(sendIntent, null))
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("share_room_code_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Share,
                                    contentDescription = stringResource(R.string.cd_share_code),
                                    tint = TextWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = stringResource(R.string.online_share_code).uppercase(),
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = TextWhite
                                )
                            }
                        }
                    }

                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        color = GoldAccent,
                        strokeWidth = 2.dp
                    )

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GlassPanelFill)
                            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onCancelLobby)
                            .padding(vertical = 10.dp)
                            .testTag("cancel_online_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.online_cancel).uppercase(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TextGray400
                        )
                    }
                }
            }

            OnlineStatus.JOINING, OnlineStatus.CONNECTING -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(GlassPanelFill)
                        .border(1.dp, HeroBlue.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(26.dp),
                        color = HeroBlue,
                        strokeWidth = 2.5.dp
                    )
                    Text(
                        text = if (state.onlineRoomCode.isNotBlank()) {
                            stringResource(R.string.online_joining, state.onlineRoomCode)
                        } else {
                            stringResource(R.string.online_connecting)
                        },
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        color = TextWhite,
                        textAlign = TextAlign.Center
                    )
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GlassPanelFill)
                            .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                            .clickable(onClick = onCancelLobby)
                            .padding(horizontal = 24.dp, vertical = 10.dp)
                            .testTag("cancel_join_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stringResource(R.string.online_cancel).uppercase(),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            color = TextGray400
                        )
                    }
                }
            }

            else -> {
                // Host CTA
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 50.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(HeroBlueCta)
                        .clickable(onClick = onHostRoom)
                        .padding(vertical = 14.dp)
                        .testTag("host_room_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.online_host_room),
                        fontFamily = SpaceGroteskFontFamily,
                        fontWeight = FontWeight.Black,
                        fontSize = 12.sp,
                        letterSpacing = 2.5.sp,
                        color = TextWhite
                    )
                }

                // Join by code row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.joinCodeInput,
                        onValueChange = onJoinCodeChange,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("join_code_input"),
                        placeholder = {
                            Text(
                                text = stringResource(R.string.online_room_code_hint),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                color = TextGray500
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Characters,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onJoinRoom(null) }),
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedTextColor = TextWhite,
                            unfocusedTextColor = TextWhite,
                            focusedBorderColor = HeroBlue,
                            unfocusedBorderColor = GlassBorder,
                            cursorColor = HeroBlue,
                            focusedContainerColor = ObsidianVoid.copy(alpha = 0.45f),
                            unfocusedContainerColor = ObsidianVoid.copy(alpha = 0.45f)
                        )
                    )

                    Box(
                        modifier = Modifier
                            .heightIn(min = 54.dp)
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(10.dp))
                            .background(GoldAccent)
                            .clickable { onJoinRoom(null) }
                            .padding(horizontal = 16.dp)
                            .testTag("join_room_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JOIN",
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Black,
                            fontSize = 11.sp,
                            letterSpacing = 1.5.sp,
                            color = ObsidianVoid
                        )
                    }
                }

                // Live public rooms discovered via open MQTT lobby topic
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.online_public_rooms),
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.sp,
                            letterSpacing = 1.5.sp,
                            color = TextGray400
                        )
                        IconButton(onClick = onRefreshLobby) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh_lobby),
                                tint = TextGray400,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    if (state.openRooms.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(GlassPanelFill)
                                .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = stringResource(R.string.online_no_rooms),
                                fontFamily = SpaceGroteskFontFamily,
                                fontSize = 10.sp,
                                color = TextGray500,
                                textAlign = TextAlign.Center
                            )
                        }
                    } else {
                        state.openRooms.forEach { room ->
                            val mapName = ALL_MAPS.getOrNull(room.mapIndex)?.name ?: "Custom Architect"
                            val hostColor = GAME_PALETTE.getOrNull(room.hostColorIndex)?.color ?: HeroBlue
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(GlassPanelFill)
                                    .border(1.dp, GlassBorder, RoundedCornerShape(10.dp))
                                    .clickable { onJoinRoom(room.code) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp)
                                    .testTag("open_room_${room.code}"),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(10.dp)
                                            .clip(CircleShape)
                                            .background(hostColor)
                                    )
                                    Column {
                                        Text(
                                            text = room.code,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = TextWhite
                                        )
                                        Text(
                                            text = mapName,
                                            fontFamily = SpaceGroteskFontFamily,
                                            fontSize = 9.sp,
                                            color = TextGray400
                                        )
                                    }
                                }
                                Text(
                                    text = "JOIN →",
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = GoldAccent
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
