package com.ludoroyale.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val BoardBg = Color(0xFF14131A)
private val TrackCellLight = Color(0xFF282633)
private val TrackCellAlt = Color(0xFF211F2B)
private val TrackGridLine = Color(0xFF3E3B4E)

private val RedPrimary = Color(0xFFE53935)
private val RedDeep = Color(0xFF8E1616)
private val GreenPrimary = Color(0xFF27AE60)
private val GreenDeep = Color(0xFF145A32)
private val YellowPrimary = Color(0xFFF1C40F)
private val YellowDeep = Color(0xFF9A7D0A)
private val BluePrimary = Color(0xFF2980B9)
private val BlueDeep = Color(0xFF154360)

private val GoldBright = Color(0xFFFFDF73)
private val GoldRich = Color(0xFFD4AF37)
private val GoldDark = Color(0xFF8C6D1F)

fun PlayerColor.toComposeColor(): Color = when (this) {
    PlayerColor.RED -> RedPrimary
    PlayerColor.GREEN -> GreenPrimary
    PlayerColor.YELLOW -> YellowPrimary
    PlayerColor.BLUE -> BluePrimary
}

fun PlayerColor.toDeepColor(): Color = when (this) {
    PlayerColor.RED -> RedDeep
    PlayerColor.GREEN -> GreenDeep
    PlayerColor.YELLOW -> YellowDeep
    PlayerColor.BLUE -> BlueDeep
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
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "dice_spin"
    )

    val diceScale by animateFloatAsState(
        targetValue = if (isRollingAnim) 1.18f else 1f,
        animationSpec = tween(durationMillis = 220),
        label = "dice_bounce"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "royal_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(700, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_scale"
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

    if (matchFinished) {
        val winnerColor = matchState.winners.firstOrNull() ?: PlayerColor.RED
        val winnerName = matchState.playerNames[winnerColor] ?: winnerColor.displayName
        AlertDialog(
            onDismissRequest = {},
            containerColor = Color(0xFF17171D),
            title = {
                Text("🏆 VICTORY CROWN!", color = GoldRich, fontWeight = FontWeight.ExtraBold)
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
                            colors = ButtonDefaults.buttonColors(containerColor = GoldRich, contentColor = Color(0xFF0B0B0F))
                        ) {
                            Text("SHARE VICTORY POST", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Text("✅ Posted to Community Victory Feed!", color = GreenPrimary, fontSize = 12.sp)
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

    if (showInGameChatDialog) {
        AlertDialog(
            onDismissRequest = { showInGameChatDialog = false },
            containerColor = Color(0xFF17171D),
            title = { Text("In-Game Room Chat", color = GoldRich, fontWeight = FontWeight.Bold) },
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
                            modifier = Modifier.background(GoldRich, CircleShape)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF0B0B0F))
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInGameChatDialog = false }) {
                    Text("Close", color = GoldRich)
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
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF1B1813), Color(0xFF0B0B0F), Color(0xFF121017))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = Color(0xFF17161E),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GoldRich.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onExitMatch, modifier = Modifier.size(38.dp)) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Leave", tint = GoldRich)
                }
                Column(Modifier.weight(1f)) {
                    Text(
                        text = matchState.modeTitle.uppercase(),
                        color = GoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    if (matchState.isOnlineRoom) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Room: ${matchState.roomCode}",
                                color = Color(0xFFF5F3EE),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Copy",
                                tint = GoldRich,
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
                        Text(text = playerDisplayName, color = Color(0xFFA0A0AB), fontSize = 11.sp)
                    }
                }

                IconButton(
                    onClick = {
                        val peer = matchState.playerNames.values.firstOrNull { it != playerDisplayName && it != "Closed" } ?: "Match Room"
                        if (RoyaleSocialStore.activeCallPeer.value == null) {
                            RoyaleSocialStore.startCall(peer, video = false)
                        } else {
                            RoyaleSocialStore.isMicMuted.value = !RoyaleSocialStore.isMicMuted.value
                        }
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF23222E), CircleShape)
                ) {
                    Icon(
                        if (RoyaleSocialStore.isMicMuted.value) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Voice Mic",
                        tint = if (RoyaleSocialStore.activeCallPeer.value != null) GreenPrimary else GoldRich,
                        modifier = Modifier.size(19.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        val peer = matchState.playerNames.values.firstOrNull { it != playerDisplayName && it != "Closed" } ?: "Match Room"
                        RoyaleSocialStore.startCall(peer, video = true)
                    },
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF23222E), CircleShape)
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = GoldRich, modifier = Modifier.size(19.dp))
                }

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = { showInGameChatDialog = true },
                    modifier = Modifier
                        .size(36.dp)
                        .background(Color(0xFF23222E), CircleShape)
                ) {
                    Icon(Icons.Default.Chat, contentDescription = "Room Chat", tint = GoldRich, modifier = Modifier.size(19.dp))
                }
            }
        }

        VoiceVideoCallOverlay(localPlayerName = playerDisplayName)

        Spacer(Modifier.height(6.dp))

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

        Spacer(Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(16.dp, RoundedCornerShape(18.dp))
                .clip(RoundedCornerShape(18.dp))
                .background(
                    Brush.linearGradient(listOf(GoldBright, GoldRich, GoldDark))
                )
                .padding(5.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(BoardBg)
        ) {
            LudoBoardCanvas(
                state = matchState,
                pulseScale = pulseScale,
                pulseAlpha = pulseAlpha,
                onTokenClick = { triggerTokenTap(it) }
            )
        }

        Spacer(Modifier.height(8.dp))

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

        Spacer(Modifier.height(8.dp))

        val canRollNow = !matchState.hasRolled && matchState.seats[matchState.currentTurn] != SeatType.AI
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(listOf(Color(0xFF191822), Color(0xFF22202C))),
                    RoundedCornerShape(18.dp)
                )
                .border(1.dp, GoldRich.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .background(matchState.currentTurn.toComposeColor(), CircleShape)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "${matchState.currentTurn.displayName.uppercase()} TURN",
                        color = GoldBright,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                }
                Spacer(Modifier.height(3.dp))
                Text(
                    text = matchState.statusBanner,
                    color = Color(0xFFF5F3EE),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                if (quickChatMessage != null) {
                    Text(
                        text = "💬 $quickChatMessage",
                        color = GoldBright,
                        fontSize = 11.sp
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Box(
                modifier = Modifier
                    .size(64.dp)
                    .scale(if (canRollNow) pulseScale * 0.96f else diceScale)
                    .rotate(diceRotation)
                    .shadow(10.dp, RoundedCornerShape(16.dp))
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xFFFFF8E1), Color(0xFFF5D77A), Color(0xFFD4AF37))
                        )
                    )
                    .border(
                        width = if (canRollNow) 2.5.dp else 1.5.dp,
                        color = if (canRollNow) Color.White else GoldDark,
                        shape = RoundedCornerShape(16.dp)
                    )
                    .clickable { triggerRoll() },
                contentAlignment = Alignment.Center
            ) {
                DiceFaceCanvas(value = matchState.diceValue)
            }
        }

        Spacer(Modifier.height(6.dp))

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
                    border = BorderStroke(1.dp, Color(0xFF343242)),
                    colors = AssistChipDefaults.assistChipColors(containerColor = Color(0xFF191822))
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
    val activeBorder = if (isActive) GoldBright else Color(0xFF2D2B38)
    val bgBrush = if (isActive) {
        Brush.horizontalGradient(listOf(color.toDeepColor().copy(alpha = 0.55f), Color(0xFF1A1922)))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF17161E), Color(0xFF17161E)))
    }

    Row(
        modifier = Modifier
            .width(164.dp)
            .background(bgBrush, RoundedCornerShape(14.dp))
            .border(if (isActive) 2.dp else 1.dp, activeBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .background(
                    if (seat == SeatType.OFF) Brush.radialGradient(listOf(Color.Gray, Color.DarkGray))
                    else Brush.radialGradient(listOf(Color.White.copy(alpha = 0.6f), color.toComposeColor(), color.toDeepColor())),
                    CircleShape
                )
                .border(1.2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isActive && seat != SeatType.OFF) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = Color.White, modifier = Modifier.size(12.dp))
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (seat == SeatType.OFF) "Closed" else name,
                color = if (seat == SeatType.OFF) Color.Gray else Color(0xFFF5F3EE),
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = if (seat == SeatType.OFF) "—" else "Home: $finishedCount/4",
                color = if (isActive) GoldBright else Color(0xFF92929B),
                fontSize = 10.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
        if (seat == SeatType.ONLINE) {
            Icon(
                Icons.Default.Block,
                contentDescription = "Block Player",
                tint = Color(0xFFE53935),
                modifier = Modifier
                    .size(15.dp)
                    .clickable { onBlockClick() }
            )
        }
    }
}

@Composable
private fun DiceFaceCanvas(value: Int) {
    Canvas(modifier = Modifier.size(44.dp)) {
        val r = size.minDimension * 0.115f
        val c = size.minDimension / 2f
        val q1 = size.minDimension * 0.24f
        val q3 = size.minDimension * 0.76f
        val pipColor = if (value == 1 || value == 6) Color(0xFFC0392B) else Color(0xFF14131A)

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
        pips.forEach { pt ->
            drawCircle(color = Color.White.copy(alpha = 0.6f), radius = r, center = Offset(pt.x, pt.y + 1.5f))
            drawCircle(color = pipColor, radius = r, center = pt)
        }
    }
}

private fun DrawScope.drawFivePointStar(center: Offset, outerRadius: Float, color: Color) {
    val innerRadius = outerRadius * 0.45f
    val path = Path()
    for (i in 0 until 10) {
        val angle = (i * 36.0 - 90.0) * PI / 180.0
        val r = if (i % 2 == 0) outerRadius else innerRadius
        val x = center.x + (r * cos(angle)).toFloat()
        val y = center.y + (r * sin(angle)).toFloat()
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color = color)
}

@Composable
private fun LudoBoardCanvas(
    state: GameMatchState,
    pulseScale: Float,
    pulseAlpha: Float,
    onTokenClick: (TokenState) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boardPx = constraints.maxWidth.toFloat()
        val cell = boardPx / 15f

        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRect(
                brush = Brush.linearGradient(listOf(RedPrimary, RedDeep)),
                topLeft = Offset(0f, 0f),
                size = Size(cell * 6, cell * 6)
            )
            drawRect(
                brush = Brush.linearGradient(listOf(GreenPrimary, GreenDeep)),
                topLeft = Offset(cell * 9, 0f),
                size = Size(cell * 6, cell * 6)
            )
            drawRect(
                brush = Brush.linearGradient(listOf(YellowPrimary, YellowDeep)),
                topLeft = Offset(cell * 9, cell * 9),
                size = Size(cell * 6, cell * 6)
            )
            drawRect(
                brush = Brush.linearGradient(listOf(BluePrimary, BlueDeep)),
                topLeft = Offset(0f, cell * 9),
                size = Size(cell * 6, cell * 6)
            )

            val pad = cell * 0.95f
            val innerSize = Size(cell * 4.1f, cell * 4.1f)
            val yardOffsets = listOf(
                Offset(pad, pad),
                Offset(cell * 9 + pad, pad),
                Offset(cell * 9 + pad, cell * 9 + pad),
                Offset(pad, cell * 9 + pad)
            )
            yardOffsets.forEach { topLeft ->
                drawRoundRect(
                    color = Color(0xFF15141C),
                    topLeft = topLeft,
                    size = innerSize,
                    cornerRadius = CornerRadius(cell * 0.6f, cell * 0.6f)
                )
                drawRoundRect(
                    color = GoldRich.copy(alpha = 0.75f),
                    topLeft = topLeft,
                    size = innerSize,
                    cornerRadius = CornerRadius(cell * 0.6f, cell * 0.6f),
                    style = Stroke(width = 2.5f)
                )
            }

            LudoBoardGeometry.yardTokenCoords.forEach { (pColor, coords) ->
                coords.forEach { coord ->
                    val center = Offset((coord.col + 0.5f) * cell, (coord.row + 0.5f) * cell)
                    drawCircle(
                        color = pColor.toDeepColor().copy(alpha = 0.45f),
                        radius = cell * 0.44f,
                        center = center
                    )
                    drawCircle(
                        color = pColor.toComposeColor().copy(alpha = 0.85f),
                        radius = cell * 0.44f,
                        center = center,
                        style = Stroke(width = 2.2f)
                    )
                }
            }

            LudoBoardGeometry.mainTrackCoords.forEachIndexed { idx, coord ->
                val fillBrush = when (idx) {
                    0 -> Brush.verticalGradient(listOf(RedPrimary, RedDeep))
                    13 -> Brush.verticalGradient(listOf(GreenPrimary, GreenDeep))
                    26 -> Brush.verticalGradient(listOf(YellowPrimary, YellowDeep))
                    39 -> Brush.verticalGradient(listOf(BluePrimary, BlueDeep))
                    in LudoBoardGeometry.safeGlobalIndices -> Brush.verticalGradient(
                        listOf(Color(0xFF473E24), Color(0xFF2E2817))
                    )
                    else -> {
                        val base = if (idx % 2 == 0) TrackCellLight else TrackCellAlt
                        Brush.verticalGradient(listOf(base, base))
                    }
                }
                drawRect(
                    brush = fillBrush,
                    topLeft = Offset(coord.col * cell, coord.row * cell),
                    size = Size(cell, cell)
                )
                if (idx in LudoBoardGeometry.safeGlobalIndices) {
                    val starColor = if (idx in listOf(0, 13, 26, 39)) Color.White else GoldBright
                    drawFivePointStar(
                        center = Offset((coord.col + 0.5f) * cell, (coord.row + 0.5f) * cell),
                        outerRadius = cell * 0.34f,
                        color = starColor
                    )
                }
            }

            LudoBoardGeometry.homeStretchCoords.forEach { (color, coords) ->
                coords.take(5).forEach { coord ->
                    drawRect(
                        brush = Brush.linearGradient(listOf(color.toComposeColor(), color.toDeepColor())),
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

            drawPath(Path().apply { moveTo(left, top); lineTo(cx, cy); lineTo(left, bottom); close() }, RedPrimary)
            drawPath(Path().apply { moveTo(left, top); lineTo(right, top); lineTo(cx, cy); close() }, GreenPrimary)
            drawPath(Path().apply { moveTo(right, top); lineTo(right, bottom); lineTo(cx, cy); close() }, YellowPrimary)
            drawPath(Path().apply { moveTo(left, bottom); lineTo(right, bottom); lineTo(cx, cy); close() }, BluePrimary)

            drawCircle(color = Color(0xFF15141C), radius = cell * 0.55f, center = Offset(cx, cy))
            drawCircle(color = GoldBright, radius = cell * 0.55f, center = Offset(cx, cy), style = Stroke(width = 3f))
            drawFivePointStar(center = Offset(cx, cy), outerRadius = cell * 0.36f, color = GoldBright)

            for (r in 0..15) {
                for (c in 0..15) {
                    val inYard = (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
                    val inCenter = (r in 6..8 && c in 6..8)
                    if (!inYard && !inCenter) {
                        drawRect(
                            color = TrackGridLine,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell),
                            style = Stroke(width = 1.2f)
                        )
                    }
                }
            }

            drawRect(
                color = GoldRich,
                topLeft = Offset(left, top),
                size = Size(cell * 3, cell * 3),
                style = Stroke(width = 2.5f)
            )
        }

        val activeTokens = state.tokens.filter { state.seats[it.color] != SeatType.OFF }
        val groupedByCoord = activeTokens.groupBy { LudoBoardGeometry.getCoord(it) }

        groupedByCoord.forEach { (coord, tokensAtSpot) ->
            tokensAtSpot.forEachIndexed { stackIdx, token ->
                val isMovable = state.hasRolled &&
                    token.color == state.currentTurn &&
                    token.index in state.movableTokenIndices

                val offsetShift = if (tokensAtSpot.size > 1) (stackIdx - 0.5f) * 5f else 0f
                val xDp = with(LocalDensity.current) { (coord.col * cell + offsetShift).toDp() }
                val yDp = with(LocalDensity.current) { (coord.row * cell + offsetShift).toDp() }
                val sizeDp = with(LocalDensity.current) { cell.toDp() }

                Box(
                    modifier = Modifier
                        .offset(x = xDp, y = yDp)
                        .size(sizeDp)
                        .scale(if (isMovable) pulseScale else 1f)
                        .clickable(enabled = isMovable) { onTokenClick(token) },
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val radius = size.minDimension * (if (isMovable) 0.42f else 0.37f)

                        if (isMovable) {
                            drawCircle(
                                color = GoldBright.copy(alpha = pulseAlpha * 0.55f),
                                radius = radius * 1.32f,
                                center = center
                            )
                        }

                        drawCircle(
                            color = Color.Black.copy(alpha = 0.65f),
                            radius = radius,
                            center = Offset(center.x, center.y + 3f)
                        )

                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.85f),
                                    token.color.toComposeColor(),
                                    token.color.toDeepColor()
                                ),
                                center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
                                radius = radius * 1.35f
                            ),
                            radius = radius,
                            center = center
                        )

                        drawCircle(
                            color = if (isMovable) GoldBright else Color.White.copy(alpha = 0.9f),
                            radius = radius,
                            center = center,
                            style = Stroke(width = if (isMovable) 3.2f else 2f)
                        )

                        drawCircle(
                            color = Color.White.copy(alpha = 0.45f),
                            radius = radius * 0.48f,
                            center = center,
                            style = Stroke(width = 1.5f)
                        )
                    }
                }
            }
        }
    }
}
