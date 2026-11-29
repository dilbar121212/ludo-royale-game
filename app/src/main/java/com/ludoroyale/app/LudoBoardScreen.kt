package com.ludoroyale.app

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Paint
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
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

// Classic Tabletop Ludo Palette
private val ObsidianBg = Color(0xFF09090D)
private val VelvetSurface = Color(0xFF14131B)
private val VelvetElevated = Color(0xFF1E1C28)

private val BoardWhite = Color(0xFFFAFAFA)
private val BoardCellAlt = Color(0xFFF0F0F0)
private val BoardLineInk = Color(0xFF222222)
private val BoardFrameBlack = Color(0xFF18181C)

private val ClassicRed = Color(0xFFD92323)
private val ClassicRedDark = Color(0xFF8C1111)
private val ClassicGreen = Color(0xFF1E9B4B)
private val ClassicGreenDark = Color(0xFF0E5A29)
private val ClassicYellow = Color(0xFFF5C400)
private val ClassicYellowDark = Color(0xFFA68200)
private val ClassicBlue = Color(0xFF1967D2)
private val ClassicBlueDark = Color(0xFF0D3B7A)

private val GoldChampagne = Color(0xFFFFE89E)
private val GoldBullion = Color(0xFFD4AF37)

fun PlayerColor.toComposeColor(): Color = when (this) {
    PlayerColor.RED -> ClassicRed
    PlayerColor.GREEN -> ClassicGreen
    PlayerColor.YELLOW -> ClassicYellow
    PlayerColor.BLUE -> ClassicBlue
}

fun PlayerColor.toDeepColor(): Color = when (this) {
    PlayerColor.RED -> ClassicRedDark
    PlayerColor.GREEN -> ClassicGreenDark
    PlayerColor.YELLOW -> ClassicYellowDark
    PlayerColor.BLUE -> ClassicBlueDark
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
    var turnTimeLeft by remember { mutableStateOf(20) }

    // Start soft ambient background music when board opens & stop on exit
    DisposableEffect(Unit) {
        LudoSoundEngine.startBackgroundMusic()
        onDispose {
            LudoSoundEngine.stopBackgroundMusic()
        }
    }

    LaunchedEffect(matchState.currentTurn, matchState.hasRolled) {
        turnTimeLeft = 20
        while (turnTimeLeft > 0) {
            delay(1000)
            turnTimeLeft -= 1
        }
    }

    val diceRotation by animateFloatAsState(
        targetValue = if (isRollingAnim) 720f else 0f,
        animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing),
        label = "dice_spin"
    )

    val diceScale by animateFloatAsState(
        targetValue = if (isRollingAnim) 1.22f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "dice_spring"
    )

    val infiniteTransition = rememberInfiniteTransition(label = "pawn_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse_alpha"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.95f,
        targetValue = 1.14f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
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
                delay(300)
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
            containerColor = VelvetElevated,
            title = {
                Text("🏆 VICTORY CROWN!", color = GoldChampagne, fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "$winnerName won ${matchState.modeTitle}!",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    if (!hasSharedVictory) {
                        Text(
                            "Post your victory to the Royale Feed so other players can see & challenge you:",
                            color = Color(0xFFA0A0B0),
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
                                Toast.makeText(context, "Victory Post Published!", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(containerColor = GoldBullion, contentColor = ObsidianBg)
                        ) {
                            Text("SHARE VICTORY POST", fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        Text("✅ Live on Community Victory Feed!", color = ClassicGreen, fontSize = 12.sp)
                    }
                }
            },
            confirmButton = {
                Button(onClick = onExitMatch) { Text("BACK TO LOBBY") }
            }
        )
    }

    if (showInGameChatDialog) {
        AlertDialog(
            onDismissRequest = { showInGameChatDialog = false },
            containerColor = VelvetElevated,
            title = { Text("Room Live Chat", color = GoldChampagne, fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.height(280.dp)) {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(inGameMessages) { msg ->
                            Text(msg, color = Color.White, fontSize = 13.sp)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = inGameChatDraft,
                            onValueChange = { inGameChatDraft = it },
                            modifier = Modifier.weight(1f),
                            singleLine = true,
                            placeholder = { Text("Type message...") }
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
                            modifier = Modifier.background(GoldBullion, CircleShape)
                        ) {
                            Icon(Icons.Default.Send, contentDescription = "Send", tint = ObsidianBg)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showInGameChatDialog = false }) { Text("Close", color = GoldBullion) }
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
            LudoSoundEngine.playDiceRoll()
            isRollingAnim = true
            delay(280)
            isRollingAnim = false
            val updated = LudoRulesEngine.applyRoll(matchState)
            if (updated.diceValue == 6) {
                LudoSoundEngine.playSixFanfare()
            }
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

        val beforeActiveCount = matchState.tokens.count { !it.isInYard }
        val beforeFinishedCount = matchState.tokens.count { it.isFinished }
        val updated = LudoRulesEngine.applyMove(matchState, token.index)
        val afterActiveCount = updated.tokens.count { !it.isInYard }
        val afterFinishedCount = updated.tokens.count { it.isFinished }

        when {
            updated.winners.size > matchState.winners.size -> LudoSoundEngine.playVictoryFanfare()
            afterActiveCount < beforeActiveCount -> LudoSoundEngine.playCaptureOpponent() // Opponent token killed!
            afterFinishedCount > beforeFinishedCount -> LudoSoundEngine.playTokenHome()
            token.isInYard -> LudoSoundEngine.playTokenExitYard()
            else -> LudoSoundEngine.playPawnStep()
        }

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
            .background(ObsidianBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Top Header with Room Code, Mic, Video Call & Chat
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = VelvetSurface,
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, GoldBullion.copy(alpha = 0.45f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onExitMatch,
                    modifier = Modifier.size(36.dp).background(VelvetElevated, CircleShape)
                ) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Leave", tint = GoldChampagne, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(
                        text = matchState.modeTitle.uppercase(),
                        color = GoldChampagne,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (matchState.isOnlineRoom) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "Room: ${matchState.roomCode}",
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(Modifier.width(5.dp))
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "Copy",
                                tint = GoldBullion,
                                modifier = Modifier
                                    .size(14.dp)
                                    .clickable {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                        cb.setPrimaryClip(ClipData.newPlainText("Room Code", matchState.roomCode))
                                        Toast.makeText(context, "Room Code Copied!", Toast.LENGTH_SHORT).show()
                                    }
                            )
                        }
                    } else {
                        Text(text = playerDisplayName, color = Color(0xFF9E9EAE), fontSize = 11.sp)
                    }
                }

                IconButton(
                    onClick = {
                        val peer = matchState.playerNames.values.firstOrNull { it != playerDisplayName && it != "Closed" } ?: "Match Voice"
                        if (RoyaleSocialStore.activeCallPeer.value == null) {
                            RoyaleSocialStore.startCall(peer, video = false)
                        } else {
                            RoyaleSocialStore.isMicMuted.value = !RoyaleSocialStore.isMicMuted.value
                        }
                    },
                    modifier = Modifier.size(36.dp).background(VelvetElevated, CircleShape)
                ) {
                    Icon(
                        if (RoyaleSocialStore.isMicMuted.value) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = "Mic",
                        tint = if (RoyaleSocialStore.activeCallPeer.value != null) ClassicGreen else GoldChampagne,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        val peer = matchState.playerNames.values.firstOrNull { it != playerDisplayName && it != "Closed" } ?: "Match Video"
                        RoyaleSocialStore.startCall(peer, video = true)
                    },
                    modifier = Modifier.size(36.dp).background(VelvetElevated, CircleShape)
                ) {
                    Icon(Icons.Default.Videocam, contentDescription = "Video", tint = GoldChampagne, modifier = Modifier.size(18.dp))
                }

                Spacer(Modifier.width(6.dp))

                IconButton(
                    onClick = { showInGameChatDialog = true },
                    modifier = Modifier.size(36.dp).background(VelvetElevated, CircleShape)
                ) {
                    Icon(Icons.Default.Chat, contentDescription = "Chat", tint = GoldChampagne, modifier = Modifier.size(18.dp))
                }
            }
        }

        VoiceVideoCallOverlay(localPlayerName = playerDisplayName)

        Spacer(Modifier.height(6.dp))

        // Top Players Row (Red & Green)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ClassicPlayerPod(
                color = PlayerColor.RED,
                name = matchState.playerNames[PlayerColor.RED] ?: "Red",
                seat = matchState.seats[PlayerColor.RED] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.RED,
                timerProgress = if (matchState.currentTurn == PlayerColor.RED) turnTimeLeft / 20f else 0f,
                finishedCount = matchState.tokens.count { it.color == PlayerColor.RED && it.isFinished },
                onBlockClick = {
                    val n = matchState.playerNames[PlayerColor.RED] ?: ""
                    if (n.isNotBlank() && n != playerDisplayName) {
                        RoyaleSocialStore.toggleBlockUser(n)
                        Toast.makeText(context, "$n blocked", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            ClassicPlayerPod(
                color = PlayerColor.GREEN,
                name = matchState.playerNames[PlayerColor.GREEN] ?: "Green",
                seat = matchState.seats[PlayerColor.GREEN] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.GREEN,
                timerProgress = if (matchState.currentTurn == PlayerColor.GREEN) turnTimeLeft / 20f else 0f,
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

        // Classic Tabletop Black-Framed White Ludo Board (Exact Match to Reference Photo)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .shadow(18.dp, RoundedCornerShape(14.dp))
                .clip(RoundedCornerShape(14.dp))
                .background(BoardFrameBlack)
                .padding(7.dp) // Outer black tabletop frame
                .clip(RoundedCornerShape(8.dp))
                .background(BoardWhite)
                .border(2.dp, BoardLineInk, RoundedCornerShape(8.dp))
        ) {
            ClassicTabletopBoardCanvas(
                state = matchState,
                pulseScale = pulseScale,
                pulseAlpha = pulseAlpha,
                onTokenClick = { triggerTokenTap(it) }
            )
        }

        Spacer(Modifier.height(8.dp))

        // Bottom Players Row (Blue & Yellow)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            ClassicPlayerPod(
                color = PlayerColor.BLUE,
                name = matchState.playerNames[PlayerColor.BLUE] ?: "Blue",
                seat = matchState.seats[PlayerColor.BLUE] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.BLUE,
                timerProgress = if (matchState.currentTurn == PlayerColor.BLUE) turnTimeLeft / 20f else 0f,
                finishedCount = matchState.tokens.count { it.color == PlayerColor.BLUE && it.isFinished },
                onBlockClick = {
                    val n = matchState.playerNames[PlayerColor.BLUE] ?: ""
                    if (n.isNotBlank() && n != playerDisplayName) {
                        RoyaleSocialStore.toggleBlockUser(n)
                        Toast.makeText(context, "$n blocked", Toast.LENGTH_SHORT).show()
                    }
                }
            )
            ClassicPlayerPod(
                color = PlayerColor.YELLOW,
                name = matchState.playerNames[PlayerColor.YELLOW] ?: "Yellow",
                seat = matchState.seats[PlayerColor.YELLOW] ?: SeatType.OFF,
                isActive = matchState.currentTurn == PlayerColor.YELLOW,
                timerProgress = if (matchState.currentTurn == PlayerColor.YELLOW) turnTimeLeft / 20f else 0f,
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

        // Status & Crisp White 3D Tabletop Dice Box
        val canRollNow = !matchState.hasRolled && matchState.seats[matchState.currentTurn] != SeatType.AI
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = VelvetSurface,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.2.dp, matchState.currentTurn.toComposeColor())
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .background(matchState.currentTurn.toComposeColor(), CircleShape)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "${matchState.currentTurn.displayName.uppercase()} TURN • ${turnTimeLeft}s",
                            color = GoldChampagne,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = matchState.statusBanner,
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    if (quickChatMessage != null) {
                        Text(
                            text = "💬 $quickChatMessage",
                            color = GoldChampagne,
                            fontSize = 11.sp
                        )
                    }
                }

                Spacer(Modifier.width(12.dp))

                // Classic White Tabletop Dice with Black/Red Pips
                Box(
                    modifier = Modifier
                        .size(62.dp)
                        .scale(if (canRollNow) pulseScale * 0.96f else diceScale)
                        .rotate(diceRotation)
                        .shadow(10.dp, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .background(
                            Brush.verticalGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE5E5E5)))
                        )
                        .border(
                            width = if (canRollNow) 3.dp else 1.5.dp,
                            color = if (canRollNow) GoldBullion else Color(0xFF444444),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .clickable { triggerRoll() },
                    contentAlignment = Alignment.Center
                ) {
                    ClassicDiceFaceCanvas(value = matchState.diceValue)
                }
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
                    label = { Text(reaction, fontSize = 10.sp, color = Color.White) },
                    border = BorderStroke(1.dp, Color(0xFF2B2938)),
                    colors = AssistChipDefaults.assistChipColors(containerColor = VelvetSurface)
                )
            }
        }
    }
}

@Composable
private fun ClassicPlayerPod(
    color: PlayerColor,
    name: String,
    seat: SeatType,
    isActive: Boolean,
    timerProgress: Float,
    finishedCount: Int,
    onBlockClick: () -> Unit
) {
    val activeBorder = if (isActive) color.toComposeColor() else Color(0xFF2B2938)
    Row(
        modifier = Modifier
            .width(164.dp)
            .background(if (isActive) VelvetElevated else VelvetSurface, RoundedCornerShape(14.dp))
            .border(if (isActive) 2.dp else 1.dp, activeBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 9.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(30.dp), contentAlignment = Alignment.Center) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(color = Color(0xFF2B2938), style = Stroke(width = 3f))
                if (isActive && seat != SeatType.OFF) {
                    drawArc(
                        color = color.toComposeColor(),
                        startAngle = -90f,
                        sweepAngle = 360f * timerProgress,
                        useCenter = false,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(21.dp)
                    .background(
                        if (seat == SeatType.OFF) Color.DarkGray else color.toComposeColor(),
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (seat != SeatType.OFF) {
                    Text(
                        text = name.take(1).uppercase(),
                        color = if (color == PlayerColor.YELLOW) Color.Black else Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = if (seat == SeatType.OFF) "Closed" else name,
                color = if (seat == SeatType.OFF) Color.Gray else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = if (seat == SeatType.OFF) "—" else "Home: $finishedCount/4",
                color = if (isActive) GoldChampagne else Color(0xFF92929B),
                fontSize = 10.sp
            )
        }
        if (seat == SeatType.ONLINE) {
            Icon(
                Icons.Default.Block,
                contentDescription = "Block",
                tint = ClassicRed,
                modifier = Modifier
                    .size(15.dp)
                    .clickable { onBlockClick() }
            )
        }
    }
}

@Composable
private fun ClassicDiceFaceCanvas(value: Int) {
    Canvas(modifier = Modifier.size(44.dp)) {
        val r = size.minDimension * 0.12f
        val c = size.minDimension / 2f
        val q1 = size.minDimension * 0.24f
        val q3 = size.minDimension * 0.76f
        val pipColor = if (value == 1 || value == 6) ClassicRed else Color(0xFF141414)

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
            drawCircle(color = pipColor, radius = r, center = pt)
        }
    }
}

// 8-ray starburst symbol matching the reference tabletop Ludo board
private fun DrawScope.drawStarburstFlower(center: Offset, radius: Float, color: Color) {
    for (i in 0 until 8) {
        val angle = (i * 45.0) * PI / 180.0
        val endX = center.x + (radius * cos(angle)).toFloat()
        val endY = center.y + (radius * sin(angle)).toFloat()
        drawLine(
            color = color,
            start = center,
            end = Offset(endX, endY),
            strokeWidth = 2.6f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(color = BoardWhite, radius = radius * 0.22f, center = center)
}

@Composable
private fun ClassicTabletopBoardCanvas(
    state: GameMatchState,
    pulseScale: Float,
    pulseAlpha: Float,
    onTokenClick: (TokenState) -> Unit
) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val boardPx = constraints.maxWidth.toFloat()
        val cell = boardPx / 15f

        val numberPaint = remember(cell) {
            Paint().apply {
                color = android.graphics.Color.DKGRAY
                textSize = cell * 0.26f
                textAlign = Paint.Align.CENTER
                isAntiAlias = true
            }
        }

        Canvas(modifier = Modifier.fillMaxSize()) {
            // 1. Clean White Corner Quarters with Circular Colored Home Yards (Matching Reference Photo)
            drawRect(BoardWhite, Offset(0f, 0f), Size(cell * 6, cell * 6))
            drawRect(BoardWhite, Offset(cell * 9, 0f), Size(cell * 6, cell * 6))
            drawRect(BoardWhite, Offset(cell * 9, cell * 9), Size(cell * 6, cell * 6))
            drawRect(BoardWhite, Offset(0f, cell * 9), Size(cell * 6, cell * 6))

            data class YardCircleSpec(val color: PlayerColor, val cx: Float, val cy: Float)
            val yards = listOf(
                YardCircleSpec(PlayerColor.RED, cell * 3f, cell * 3f),
                YardCircleSpec(PlayerColor.GREEN, cell * 12f, cell * 3f),
                YardCircleSpec(PlayerColor.YELLOW, cell * 12f, cell * 12f),
                YardCircleSpec(PlayerColor.BLUE, cell * 3f, cell * 12f)
            )

            yards.forEach { y ->
                // Outer colored ring
                drawCircle(
                    color = y.color.toComposeColor(),
                    radius = cell * 2.25f,
                    center = Offset(y.cx, y.cy)
                )
                drawCircle(
                    color = BoardLineInk,
                    radius = cell * 2.25f,
                    center = Offset(y.cx, y.cy),
                    style = Stroke(width = 2.2f)
                )
                // Inner white circle
                drawCircle(
                    color = BoardWhite,
                    radius = cell * 1.48f,
                    center = Offset(y.cx, y.cy)
                )
                drawCircle(
                    color = BoardLineInk,
                    radius = cell * 1.48f,
                    center = Offset(y.cx, y.cy),
                    style = Stroke(width = 1.8f)
                )
                // Center starburst flower inside the yard (like reference image)
                drawStarburstFlower(
                    center = Offset(y.cx, y.cy),
                    radius = cell * 0.45f,
                    color = y.color.toComposeColor()
                )
            }

            // 4 Yard Token Sockets
            LudoBoardGeometry.yardTokenCoords.forEach { (pColor, coords) ->
                coords.forEach { coord ->
                    val center = Offset((coord.col + 0.5f) * cell, (coord.row + 0.5f) * cell)
                    drawCircle(color = BoardWhite, radius = cell * 0.34f, center = center)
                    drawCircle(
                        color = pColor.toDeepColor(),
                        radius = cell * 0.34f,
                        center = center,
                        style = Stroke(width = 2f)
                    )
                }
            }

            // 2. White Numbered Track Squares + Colored Start Arrows + Safe Starbursts
            LudoBoardGeometry.mainTrackCoords.forEachIndexed { idx, coord ->
                val isStartSquare = idx in listOf(0, 13, 26, 39)
                val squareBg = when (idx) {
                    0 -> ClassicRed
                    13 -> ClassicGreen
                    26 -> ClassicYellow
                    39 -> ClassicBlue
                    else -> if (idx % 2 == 0) BoardWhite else BoardCellAlt
                }
                val topLeft = Offset(coord.col * cell, coord.row * cell)
                drawRect(color = squareBg, topLeft = topLeft, size = Size(cell, cell))

                val center = Offset((coord.col + 0.5f) * cell, (coord.row + 0.5f) * cell)

                if (isStartSquare) {
                    // White circle with directional triangle arrow on start cell
                    drawCircle(color = BoardWhite, radius = cell * 0.34f, center = center)
                    val arrowColor = when (idx) {
                        0 -> ClassicRed
                        13 -> ClassicGreen
                        26 -> ClassicYellow
                        else -> ClassicBlue
                    }
                    val arrow = Path().apply {
                        when (idx) {
                            0 -> { // Point Right
                                moveTo(center.x - cell * 0.12f, center.y - cell * 0.16f)
                                lineTo(center.x + cell * 0.18f, center.y)
                                lineTo(center.x - cell * 0.12f, center.y + cell * 0.16f)
                            }
                            13 -> { // Point Down
                                moveTo(center.x - cell * 0.16f, center.y - cell * 0.12f)
                                lineTo(center.x + cell * 0.16f, center.y - cell * 0.12f)
                                lineTo(center.x, center.y + cell * 0.18f)
                            }
                            26 -> { // Point Left
                                moveTo(center.x + cell * 0.12f, center.y - cell * 0.16f)
                                lineTo(center.x - cell * 0.18f, center.y)
                                lineTo(center.x + cell * 0.12f, center.y + cell * 0.16f)
                            }
                            else -> { // Point Up
                                moveTo(center.x - cell * 0.16f, center.y + cell * 0.12f)
                                lineTo(center.x + cell * 0.16f, center.y + cell * 0.12f)
                                lineTo(center.x, center.y - cell * 0.18f)
                            }
                        }
                        close()
                    }
                    drawPath(arrow, color = arrowColor)
                } else if (idx in LudoBoardGeometry.safeGlobalIndices) {
                    val starTint = when (idx) {
                        8 -> ClassicGreen
                        21 -> ClassicYellow
                        34 -> ClassicBlue
                        else -> ClassicRed
                    }
                    drawStarburstFlower(center = center, radius = cell * 0.34f, color = starTint)
                } else {
                    // Authentic printed track square number (1..52)
                    drawContext.canvas.nativeCanvas.drawText(
                        "${idx + 1}",
                        center.x,
                        center.y + (cell * 0.1f),
                        numberPaint
                    )
                }
            }

            // 3. Colored Home Stretches
            LudoBoardGeometry.homeStretchCoords.forEach { (color, coords) ->
                coords.take(5).forEach { coord ->
                    drawRect(
                        color = color.toComposeColor(),
                        topLeft = Offset(coord.col * cell, coord.row * cell),
                        size = Size(cell, cell)
                    )
                }
            }

            // 4. Center 3x3 Four-Color Triangles
            val cx = cell * 7.5f
            val cy = cell * 7.5f
            val left = cell * 6f
            val right = cell * 9f
            val top = cell * 6f
            val bottom = cell * 9f

            drawPath(Path().apply { moveTo(left, top); lineTo(cx, cy); lineTo(left, bottom); close() }, ClassicRed)
            drawPath(Path().apply { moveTo(left, top); lineTo(right, top); lineTo(cx, cy); close() }, ClassicGreen)
            drawPath(Path().apply { moveTo(right, top); lineTo(right, bottom); lineTo(cx, cy); close() }, ClassicYellow)
            drawPath(Path().apply { moveTo(left, bottom); lineTo(right, bottom); lineTo(cx, cy); close() }, ClassicBlue)

            // Crisp Black Lines dividing center triangles & all grid cells
            drawLine(BoardLineInk, Offset(left, top), Offset(right, bottom), strokeWidth = 2f)
            drawLine(BoardLineInk, Offset(right, top), Offset(left, bottom), strokeWidth = 2f)

            for (r in 0..15) {
                for (c in 0..15) {
                    val inYard = (r < 6 && c < 6) || (r < 6 && c > 8) || (r > 8 && c < 6) || (r > 8 && c > 8)
                    val inCenter = (r in 6..8 && c in 6..8)
                    if (!inYard && !inCenter) {
                        drawRect(
                            color = BoardLineInk,
                            topLeft = Offset(c * cell, r * cell),
                            size = Size(cell, cell),
                            style = Stroke(width = 1.4f)
                        )
                    }
                }
            }

            // Thick black quadrant divider lines
            drawRect(BoardLineInk, Offset(0f, 0f), Size(cell * 6, cell * 6), style = Stroke(width = 2.4f))
            drawRect(BoardLineInk, Offset(cell * 9, 0f), Size(cell * 6, cell * 6), style = Stroke(width = 2.4f))
            drawRect(BoardLineInk, Offset(cell * 9, cell * 9), Size(cell * 6, cell * 6), style = Stroke(width = 2.4f))
            drawRect(BoardLineInk, Offset(0f, cell * 9), Size(cell * 6, cell * 6), style = Stroke(width = 2.4f))
            drawRect(BoardLineInk, Offset(left, top), Size(cell * 3, cell * 3), style = Stroke(width = 2.4f))
        }

        // 5. Tall Realistic 3D Cone Pawns (Matching Reference Photo Bottom Row!)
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
                        val cx = size.width / 2f
                        val cy = size.height / 2f
                        val r = size.minDimension * (if (isMovable) 0.44f else 0.39f)

                        if (isMovable) {
                            drawCircle(
                                color = GoldBullion.copy(alpha = pulseAlpha * 0.65f),
                                radius = r * 1.4f,
                                center = Offset(cx, cy)
                            )
                        }

                        // Ground Contact Shadow
                        drawOval(
                            color = Color.Black.copy(alpha = 0.45f),
                            topLeft = Offset(cx - r * 0.85f, cy + r * 0.45f),
                            size = Size(r * 1.7f, r * 0.55f)
                        )

                        // Tall Cone Body (Exact silhouette from reference photo)
                        val coneBody = Path().apply {
                            moveTo(cx - r * 0.72f, cy + r * 0.72f)
                            lineTo(cx - r * 0.28f, cy - r * 0.35f)
                            lineTo(cx + r * 0.28f, cy - r * 0.35f)
                            lineTo(cx + r * 0.72f, cy + r * 0.72f)
                            close()
                        }
                        drawPath(
                            path = coneBody,
                            brush = Brush.horizontalGradient(
                                listOf(token.color.toDeepColor(), token.color.toComposeColor(), token.color.toDeepColor())
                            )
                        )
                        drawPath(path = coneBody, color = BoardLineInk, style = Stroke(width = 1.6f))

                        // Glossy Round Pawn Top Knob
                        val knobCenter = Offset(cx, cy - r * 0.48f)
                        val knobRadius = r * 0.42f
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(Color.White.copy(alpha = 0.9f), token.color.toComposeColor(), token.color.toDeepColor()),
                                center = Offset(knobCenter.x - knobRadius * 0.3f, knobCenter.y - knobRadius * 0.3f),
                                radius = knobRadius * 1.4f
                            ),
                            radius = knobRadius,
                            center = knobCenter
                        )
                        drawCircle(
                            color = if (isMovable) GoldChampagne else BoardLineInk,
                            radius = knobRadius,
                            center = knobCenter,
                            style = Stroke(width = if (isMovable) 2.2f else 1.5f)
                        )
                    }
                }
            }
        }
    }
}
