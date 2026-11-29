package com.ludoroyale.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val BoardBg = Color(0xFF121217)
private val TrackLight = Color(0xFF23232C)
private val TrackBorder = Color(0xFF3A3A46)
private val TokenRed = Color(0xFFE53935)
private val TokenGreen = Color(0xFF2E9E5B)
private val TokenYellow = Color(0xFFFBC02D)
private val TokenBlue = Color(0xFF1E88E5)

fun PlayerColor.toComposeColor(): Color = when (this) {
    PlayerColor.RED -> TokenRed
    PlayerColor.GREEN -> TokenGreen
    PlayerColor.YELLOW -> TokenYellow
    PlayerColor.BLUE -> TokenBlue
}

@Composable
fun LudoGameScreen(
    initialState: GameMatchState,
    playerDisplayName: String,
    onExitMatch: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var matchState by remember { mutableStateOf(initialState) }
    var isRollingAnim by remember { mutableStateOf(false) }
    var quickChatMessage by remember { mutableStateOf<String?>(null) }
    var showInGameChatDialog by remember { mutableStateOf(false) }
    var inGameChatDraft by remember { mutableStateOf("") }
    var inGameMessages by remember { mutableStateOf(listOf("System: Voice Mic, Video Call & Room Chat ready!")) }
    var victoryCaption by remember { mutableStateOf("") }
    var hasSharedVictory by remember { mutableStateOf(false) }
    var recordedHistory by remember { mutableStateOf(false) }

    val diceRotation by animateFloatAsState(
        targetValue = if (isRollingAnim) 360f else 0f,
        animationSpec = tween(durationMillis = 320),
        label = "dice_spin"
    )

    val matchFinished = matchState.winners.size >= matchState.seats.count { it.value != SeatType.OFF } - 1
    LaunchedEffect(matchFinished) {
        if (matchFinished && !recordedHistory) {
            recordedHistory = true
            val firstWinner = matchState.winners.firstOrNull()
            val localColor = matchState.localOnlineColor ?: PlayerColor.RED
            RoyaleSocialStore.recordMatch(
                mode = matchState.modeTitle,
                opponents = matchState.playerNames.values.filter { it != "Closed" && it != playerDisplayName }.joinToString(", "),
                won = firstWinner == localColor
            )
        }
    }

    // AI Bot auto-turn handler
    LaunchedEffect(matchState.currentTurn, matchState.hasRolled, matchState.winners) {
        if (matchFinished) return@LaunchedEffect
        val currentSeat = matchState.seats[matchState.currentTurn]
        if (currentSeat == SeatType.AI) {
            delay(650)
            if (!matchState.hasRolled) {
                isRollingAnim = true
                delay(280)
                isRollingAnim = false
                matchState = LudoRulesEngine.applyRoll(matchState)
            } else {
                delay(450)
                val chosen = LudoRulesEngine.chooseSmartAiToken(matchState)
                if (chosen != null) {
                    matchState = LudoRulesEngine.applyMove(matchState, chosen)
                }
            }
        }
    }

    // Online Room State & Live Chat Polling Sync
    LaunchedEffect(matchState.isOnlineRoom, matchState.roomCode) {
        if (!matchState.isOnlineRoom || matchState.roomCode.isBlank()) return@LaunchedEffect
        while (true) {
            delay(1800)
            val remote = OnlineRoomManager.fetchLatestState(matchState.roomCode, matchState.lastActionId)
            if (remote != null && remote.lastActionId > matchState.lastActionId) {
                matchState = remote.copy(
                    localOnlineColor = matchState.localOnlineColor,
                    playerNames = matchState.playerNames
                )
            }
            val remoteChats = OnlineRoomManager.fetchRoomChats(matchState.roomCode)
            if (remoteChats.isNotEmpty()) {
                inGameMessages = remoteChats
                    .filter { !RoyaleSocialStore.isBlocked(it.first) }
                    .map { "${it.first}: ${it.second}" }
            }
        }
    }

    // Victory Celebration & Post-to-Feed Dialog
    if (matchFinished) {
        val winnerColor = matchState.winners.firstOrNull() ?: PlayerColor.RED
        val winnerName = matchState.playerNames[winnerColor] ?: winnerColor.displayName
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF17171D),
            title = {
                Text("🏆 VICTORY CROWN!", color = Color(0xFFD4AF37), fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "$winnerName won ${matchState.modeTitle}!",
                        color = Color(0xFFF5F3EE),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!hasSharedVictory) {
                        Text(
                            "Post your victory to the Royale Feed so other players can see and challenge you:",
                            color = Color(0xFF92929B),
                            fontSize = 12.sp
                        )
                        OutlinedTextField(
                            value = victoryCaption,
                            onValueChange = { victoryCaption = it },
                            placeholder = { Text("Won ${matchState.modeTitle}! Challenge me...") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                RoyaleSocialStore.addVictoryPost(
                                    author = playerDisplayName,
                                    mode = matchState.modeTitle,
                                    caption = victoryCaption.trim()
                                )
                                hasSharedVictory = true
                                Toast.makeText(context, "Victory posted to Community Feed!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD4AF37), contentColor = Color(0xFF0B0B0F))
                        ) {
                            Text("SHARE VICTORY POST", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("✅ Posted to Community Victory Feed!", color = Color(0xFF2E9E5B), fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = onExitMatch) {
                    Text("BACK TO LOBBY")
                }
            }
        )
    }

    // In-Game Live Room Chat Dialog
    if (showInGameChatDialog) {
        AlertDialog(
            onDismissRequest = { showInGameChatDialog = false },
            containerColor = Color(0xFF17171D),
            title = { Text("In-Game Room Chat", color = Color(0xFFD4AF37), fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.height(280.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(inGameMessages) { msg ->
                            Text(msg, color = Color(0xFFF5F3EE), fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = inGameChatDraft,
                            onValueChange = { inGameChatDraft = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Say something...") }
                        )
                        Spacer(Modifier.width(6.dp))
                        IconButton(
                            onClick = {
                                if (inGameChatDraft.isNotBlank()) {
                                    val text = inGameChatDraft.trim()
                                    inGameMessages = inGameMessages + "$playerDisplayName: $text"
                                    inGameChatDraft = ""
                                    if (matchState.isOnlineRoom) {
                                        scope.launch {
                                            OnlineRoomManager.sendRoomChat(matchState.roomCode, playerDisplayName, text)
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.background(Color(0xFFD4AF37), CircleShape)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF0B0B0F))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInGameChatDialog = false }) {
                    Text("Close", color = Color(0xFFD4AF37))
                }
            }
        )
    }

    fun triggerRoll() {
        if (isRollingAnim || matchState.hasRolled) return
        if (matchState.isOnlineRoom && matchState.localOnlineColor != null &&
            matchState.currentTurn != matchState.localOnlineColor
        ) {
            Toast.makeText(context, "Wait for opponent's turn!", Toast.LENGTH_SHORT).show()
            return
        }
        if (matchState.seats[matchState.currentTurn] == SeatType.AI) return

        scope.launch {
            isRollingAnim = true
            delay(260)
            isRollingAnim = false
            val updated = LudoRulesEngine.applyRoll(matchState)
            matchState = updated
            if (updated.isOnlineRoom) {
                OnlineRoomManager.publishState(updated.roomCode, updated, playerDisplayName)
            }
        }
    }

    fun triggerTokenTap(token: TokenState) {
        if (!matchState.hasRolled || token.color != matchState.currentTurn) return
        if (token.index !in matchState.movableTokenIndices) return
        if (matchState.isOnlineRoom && matchState.localOnlineColor != null &&
            matchState.currentTurn != matchState.localOnlineColor
        ) return

        val updated = LudoRulesEngine.applyMove(matchState, token.index)
        matchState = updated
        if (updated.isOnlineRoom) {
            scope.launch {
                OnlineRoomManager.publishState(updated.roomCode, updated, playerDisplayName)
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B0B0F))
            .padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Match Bar with Mic, Video Call & Room Chat controls
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onExitMatch) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Leave", tint = Color(0xFFD4AF37))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = matchState.modeTitle.uppercase(),
                    color = Color(0xFFD4AF37),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
                if (matchState.isOnlineRoom) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = "Room: ${matchState.roomCode}",
                            color = Color(0xFFF5F3EE),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(Modifier.width(4.dp))
                        Icon(
                            Icons.Default.ContentCopy,
                            contentDescription = "Copy",
                            tint = Color(0xFFD4AF37),
                            modifier = Modifier
                                .size(15.dp)
                                .clickable {
                                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cb.setPrimaryClip(ClipData.newPlainText("Room Code", matchState.roomCode))
                                    Toast.makeText(context, "Room code copied!", Toast.LENGTH_SHORT).show()
                                }
                        )
                    }
                } else {
                    Text(text = playerDisplayName, color = Color(0xFF92929B), fontSize = 11.sp)
                }
            }

            // Live Mic Button
            IconButton(
                onClick = {
                    val peer = matchState.playerNames.values.firstOrNull { it != playerDisplayName && it != "Closed" } ?: "Match Room"
                    if (RoyaleSocialStore.activeCallPeer.value == null) {
                        RoyaleSocialStore.startCall(peer, video = false)
                    } else {
                        RoyaleSocialStore.isMicMuted.value = !RoyaleSocialStore.isMicMuted.value
                    }
                }
            ) {
                Icon(
                    if (RoyaleSocialStore.isMicMuted.value) Icons.Default.MicOff else Icons.Default.Mic,
                    contentDescription = "Voice Mic",
                    tint = if (RoyaleSocialStore.activeCallPeer.value != null) Color(0xFF2E9E5B) else Color(0xFFD4AF37)
                )
            }

            // Live Video Call Button
            IconButton(
                onClick = {
                    val peer = matchState.playerNames.values.firstOrNull { it != playerDisplayName && it != "Closed" } ?: "Match Room"
                    RoyaleSocialStore.startCall(peer, video = true)
                }
            ) {
                Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = Color(0xFFD4AF37))
            }

            // In-Game Chat Room Button
            IconButton(onClick = { showInGameChatDialog = true }) {
                Icon(Icons.Default.Chat, contentDescription = "Room Chat", tint = Color(0xFFD4AF37))
            }
        }

        // Active Voice/Video Call Banner if open
        VoiceVideoCallOverlay(localPlayerName = playerDisplayName)

        // Top Players Row (Red & Green)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PlayerBadge(
                color = PlayerColor.RED,
                name = matchState.playerNames[PlayerColor.RED] ?: "Red",
                seat = matchState.seats[PlayerColor.RED] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.RED,
                finishedCount = matchState.tokens.count { it.color == PlayerColor.RED && it.isFinished },
                onBlockClick = {
                    val n = matchState.playerNames[PlayerColor.RED] ?: ""
                    if (n.isNotBlank() && n != playerDisplayName) {
                        RoyaleSocialStore.toggleBlockUser(n)
                        Toast.makeText(context, "$n blocked", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            PlayerBadge(
                color = PlayerColor.GREEN,
                name = matchState.playerNames[PlayerColor.GREEN] ?: "Green",
                seat = matchState.seats[PlayerColor.GREEN] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.GREEN,
                finishedCount = matchState.tokens.count { it.color == PlayerColor.GREEN && it.isFinished },
                onBlockClick = {
                    val n = matchState.playerNames[PlayerColor.GREEN] ?: ""
                    if (n.isNotBlank() && n != playerDisplayName) {
                        RoyaleSocialStore.toggleBlockUser(n)
                        Toast.makeText(context, "$n blocked", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        Spacer(Modifier.height(6.dp))

        // 15x15 Royal Ludo Board
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .border(2.dp, Color(0xFFD4AF37), RoundedCornerShape(14.dp))
                .background(BoardBg)
        ) {
            LudoBoardCanvas(
                state = matchState,
                onTokenClick = { triggerTokenTap(it) }
            )
        }

        Spacer(Modifier.height(6.dp))

        // Bottom Players Row (Blue & Yellow)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            PlayerBadge(
                color = PlayerColor.BLUE,
                name = matchState.playerNames[PlayerColor.BLUE] ?: "Blue",
                seat = matchState.seats[PlayerColor.BLUE] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.BLUE,
                finishedCount = matchState.tokens.count { it.color == PlayerColor.BLUE && it.isFinished },
                onBlockClick = {
                    val n = matchState.playerNames[PlayerColor.BLUE] ?: ""
                    if (n.isNotBlank() && n != playerDisplayName) {
                        RoyaleSocialStore.toggleBlockUser(n)
                        Toast.makeText(context, "$n blocked", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            PlayerBadge(
                color = PlayerColor.YELLOW,
                name = matchState.playerNames[PlayerColor.YELLOW] ?: "Yellow",
                seat = matchState.seats[PlayerColor.YELLOW] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.YELLOW,
                finishedCount = matchState.tokens.count { it.color == PlayerColor.YELLOW && it.isFinished },
                onBlockClick = {
                    val n = matchState.playerNames[PlayerColor.YELLOW] ?: ""
                    if (n.isNotBlank() && n != playerDisplayName) {
                        RoyaleSocialStore.toggleBlockUser(n)
                        Toast.makeText(context, "$n blocked", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        }

        Spacer(Modifier.height(6.dp))

        // Status Banner + Interactive Royal Dice
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFF17171D), RoundedCornerShape(16.dp))
                .border(1.dp, Color(0xFF34343D), RoundedCornerShape(16.dp))
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    text = matchState.statusBanner,
                    color = Color(0xFFF5F3EE),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
                if (quickChatMessage != null) {
                    Text(
                        text = "💬 $quickChatMessage",
                        color = Color(0xFFF5D77A),
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .size(58.dp)
                    .rotate(diceRotation)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFF5D77A), Color(0xFFD4AF37))))
                    .border(2.dp, Color.White.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                    .clickable { triggerRoll() },
                contentAlignment = Alignment.Center
            ) {
                DiceFaceCanvas(value = matchState.diceValue)
            }
        }

        Spacer(Modifier.height(4.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            listOf("🎲 Good Luck!", "🔥 Nice!", "😱 Oh No!", "👑 GG!").forEach { reaction ->
                AssistChip(
                    onClick = {
                        quickChatMessage = "$playerDisplayName: $reaction"
                        inGameMessages = inGameMessages + "$playerDisplayName: $reaction"
                    },
                    label = { Text(reaction, fontSize = 10.sp, color = Color(0xFFF5F3EE)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xFF17171D))
                )
            }
        }
    }
}

@Composable
private fun PlayerBadge(
    color: PlayerColor,
    name: String,
    seat: SeatType,
    isActive: Boolean,
    finishedCount: Int,
    onBlockClick: () -> Unit
) {
    val activeBorder = if (isActive) Color(0xFFD4AF37) else Color(0xFF2D2D36)
    Row(
        modifier = Modifier
            .width(162.dp)
            .background(Color(0xFF17171D), RoundedCornerShape(12.dp))
            .border(if (isActive) 2.dp else 1.dp, activeBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(12.dp)
                .background(
                    if (seat == SeatType.OFF) Color.DarkGray else color.toComposeColor(),
                    CircleShape
                )
        )
        Spacer(Modifier.width(6.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (seat == SeatType.OFF) "Closed" else name,
                color = if (seat == SeatType.OFF) Color.Gray else Color(0xFFF5F3EE),
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = if (seat == SeatType.OFF) "—" else "Home: $finishedCount/4",
                color = Color(0xFF92929B),
                fontSize = 9.sp
            )
        }
        if (seat == SeatType.ONLINE) {
            Icon(
                Icons.Default.Block,
                contentDescription = "Block Player",
                tint = Color(0xFFE53935),
                modifier = Modifier
                    .size(14.dp)
                    .clickable { onBlockClick() }
            )
        }
    }
}

@Composable
private fun DiceFaceCanvas(value: Int) {
    Canvas(modifier = Modifier.size(40.dp)) {
        val r = size.minDimension * 0.11f
        val c = size.minDimension / 2f
        val q1 = size.minDimension * 0.25f
        val q3 = size.minDimension * 0.75f
        val pipColor = Color(0xFF0B0B0F)

        val pips = when (value) {
            1 -> listOf(Offset(c, c))
            2 -> listOf(Offset(q1, q1), Offset(q3, q3))
            3 -> listOf(Offset(q1, q1), Offset(c, c), Offset(q3, q3))
            4 -> listOf(Offset(q1, q1), Offset(q3, q1), Offset(q1, q3), Offset(q3, q3))
            5 -> listOf(Offset(q1, q1), Offset(q3, q1), Offset(c, c), Offset(q1, q3), Offset(q3, q3))
            else -> listOf(
                Offset(q1, q1), Offset(q3, q1),
                Offset(q1, c), Offset(q3, c),
                Offset(q1, q3), Offset(q3, q3)
            )
        }
        pips.forEach { drawCircle(color = pipColor, radius = r, center = it) }
    }
}

@Composable
private fun LudoBoardCanvas(
    state: GameMatchState,
    onTokenClick: (TokenState) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boardPx = constraints.maxWidth.toFloat()
        val cell = boardPx / 15f

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(TokenRed.copy(alpha = 0.85f), Offset(0f, 0f), Size(cell * 6, cell * 6))
            drawRect(TokenGreen.copy(alpha = 0.85f), Offset(cell * 9, 0f), Size(cell * 6, cell * 6))
            drawRect(TokenYellow.copy(alpha = 0.85f), Offset(cell * 9, cell * 9), Size(cell * 6, cell * 6))
            drawRect(TokenBlue.copy(alpha = 0.85f), Offset(0f, cell * 9), Size(cell * 6, cell * 6))

            val pad = cell * 1.1f
            val innerSize = Size(cell * 3.8f, cell * 3.8f)
            drawRect(Color(0xFF17171D), Offset(pad, pad), innerSize)
            drawRect(Color(0xFF17171D), Offset(cell * 9 + pad, pad), innerSize)
            drawRect(Color(0xFF17171D), Offset(cell * 9 + pad, cell * 9 + pad), innerSize)
            drawRect(Color(0xFF17171D), Offset(pad, cell * 9 + pad), innerSize)

            LudoBoardGeometry.mainTrackCoords.forEachIndexed { idx, coord ->
                val fillColor = when (idx) {
                    0 -> TokenRed
                    13 -> TokenGreen
                    26 -> TokenYellow
                    39 -> TokenBlue
                    in LudoBoardGeometry.safeGlobalIndices -> Color(0xFF3E3826)
                    else -> TrackLight
                }
                drawRect(
                    color = fillColor,
                    topLeft = Offset(coord.col * cell, coord.row * cell),
                    size = Size(cell, cell)
                )
                if (idx in LudoBoardGeometry.safeGlobalIndices) {
                    drawCircle(
                        color = Color(0xFFD4AF37),
                        radius = cell * 0.22f,
                        center = Offset((coord.col + 0.5f) * cell, (coord.row + 0.5f) * cell)
                    )
                }
            }

            LudoBoardGeometry.homeStretchCoords.forEach { (color, coords) ->
                coords.take(5).forEach { coord ->
                    drawRect(
                        color = color.toComposeColor().copy(alpha = 0.78f),
                        topLeft = Offset(coord.col * cell, coord.row * cell),
                        size = Size(cell, cell)
                    )
                }
            }

            val cx = cell * 7.5f
            val cy = cell * 7.5f
            val left = cell * 6f
            val right = cell * 9f
            val top = cell * 6f
            val bottom = cell * 9f

            drawPath(Path().apply { moveTo(left, top); lineTo(cx, cy); lineTo(left, bottom); close() }, TokenRed)
            drawPath(Path().apply { moveTo(left, top); lineTo(right, top); lineTo(cx, cy); close() }, TokenGreen)
            drawPath(Path().apply { moveTo(right, top); lineTo(right, bottom); lineTo(cx, cy); close() }, TokenYellow)
            drawPath(Path().apply { moveTo(left, bottom); lineTo(right, bottom); lineTo(cx, cy); close() }, TokenBlue)

            for (r in 0..15) {
                for (c in 0..15) {
                    val inYard = (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
                    val inCenter = (r in 6..8 && c in 6..8)
                    if (!inYard && !inCenter) {
                        drawRect(
                            color = TrackBorder,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.2f)
                        )
                    }
                }
            }
        }

        val activeTokens = state.tokens.filter { state.seats[it.color] != SeatType.OFF }
        val groupedByCoord = activeTokens.groupBy { LudoBoardGeometry.getCoord(it) }

        groupedByCoord.forEach { (coord, tokensAtSpot) ->
            tokensAtSpot.forEachIndexed { stackIdx, token ->
                val isMovable = state.hasRolled &&
                    token.color == state.currentTurn &&
                    token.index in state.movableTokenIndices

                val offsetShift = if (tokensAtSpot.size > 1) (stackIdx - 0.5f) * 4f else 0f
                val xDp = with(LocalDensity.current) { (coord.col * cell + offsetShift).toDp() }
                val yDp = with(LocalDensity.current) { (coord.row * cell + offsetShift).toDp() }
                val sizeDp = with(LocalDensity.current) { cell.toDp() }

                Box(
                    modifier = Modifier
                        .offset(x = xDp, y = yDp)
                        .size(sizeDp)
                        .clickable(enabled = isMovable) { onTokenClick(token) },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .size(sizeDp * if (isMovable) 0.84f else 0.72f)
                            .background(token.color.toComposeColor(), CircleShape)
                            .border(
                                width = if (isMovable) 3.dp else 1.8.dp,
                                color = if (isMovable) Color(0xFFF5D77A) else Color.White,
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (token.isFinished) {
                            Icon(Icons.Default.Star, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
                        }
                    }
                }
            }
        }
    }
}
