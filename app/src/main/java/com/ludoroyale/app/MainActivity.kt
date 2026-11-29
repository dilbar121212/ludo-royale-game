package com.ludoroyale.app

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private val RoyalBlack = Color(0xFF0B0B0F)
private val DeepCharcoal = Color(0xFF17171D)
private val RoyalGold = Color(0xFFD4AF37)
private val LightGold = Color(0xFFF5D77A)
private val RoyalWhite = Color(0xFFF5F3EE)
private val MutedGrey = Color(0xFF92929B)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            LudoRoyaleTheme {
                LudoRoyaleApp()
            }
        }
    }
}

@Composable
private fun LudoRoyaleTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = RoyalGold,
            onPrimary = RoyalBlack,
            background = RoyalBlack,
            surface = DeepCharcoal,
            onSurface = RoyalWhite,
            secondary = LightGold
        ),
        content = content
    )
}

@Composable
private fun LudoRoyaleApp() {
    var screen by remember { mutableStateOf("welcome") }
    var playerName by remember { mutableStateOf("Royal Guest") }
    var activeMatch by remember { mutableStateOf<GameMatchState?>(null) }

    if (activeMatch != null) {
        LudoGameScreen(
            initialState = activeMatch!!,
            playerDisplayName = playerName,
            onExitMatch = { activeMatch = null }
        )
        return
    }

    when (screen) {
        "welcome" -> WelcomeScreen(onContinue = { screen = "login" })
        "login" -> LoginScreen(
            onAuthenticated = { chosenName ->
                playerName = chosenName
                screen = "home"
            },
            onBack = { screen = "welcome" }
        )
        else -> HomeScreen(
            playerName = playerName,
            onUpdateName = { playerName = it },
            onStartMatch = { match -> activeMatch = match },
            onLogout = { screen = "login" }
        )
    }
}

@Composable
private fun WelcomeScreen(onContinue: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xFF242017), RoyalBlack, RoyalBlack)))
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(126.dp)
                    .background(DeepCharcoal, RoundedCornerShape(34.dp))
                    .border(1.dp, RoyalGold.copy(alpha = .8f), RoundedCornerShape(34.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = "Royal crown", tint = RoyalGold, modifier = Modifier.size(76.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text("LUDO", color = RoyalWhite, fontSize = 20.sp, letterSpacing = 7.sp, fontWeight = FontWeight.Medium)
            Text("ROYALE", color = RoyalGold, fontSize = 38.sp, letterSpacing = 3.sp, fontWeight = FontWeight.ExtraBold)
            Spacer(Modifier.height(10.dp))
            Text("PLAY • CONNECT • COMPETE", color = MutedGrey, fontSize = 11.sp, letterSpacing = 2.sp)
            Spacer(Modifier.height(54.dp))
            GoldButton(text = "GET STARTED", onClick = onContinue)
            Spacer(Modifier.height(18.dp))
            Text("A new way to enjoy Ludo with friends", color = MutedGrey, fontSize = 12.sp, textAlign = TextAlign.Center)
        }
        Text("VERSION 1.1.0", color = MutedGrey, fontSize = 10.sp, modifier = Modifier.align(Alignment.BottomCenter))
    }
}

@Composable
private fun LoginScreen(onAuthenticated: (String) -> Unit, onBack: () -> Unit) {
    var nameInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RoyalBlack)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = RoyalGold)
            }
            Text("WELCOME", color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 18.sp)
        }
        Spacer(Modifier.height(24.dp))
        Icon(Icons.Default.AccountCircle, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(72.dp))
        Spacer(Modifier.height(12.dp))
        Text("Join the Royale", color = RoyalWhite, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        Text("Enter your player name or choose a quick sign-in", color = MutedGrey, fontSize = 13.sp)
        Spacer(Modifier.height(20.dp))

        OutlinedTextField(
            value = nameInput,
            onValueChange = { nameInput = it },
            singleLine = true,
            label = { Text("Player Name (e.g. Dilbar)") },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp)
        )
        Spacer(Modifier.height(16.dp))

        val resolvedName = nameInput.trim().ifEmpty { "Royal Player" }

        LoginOption("Continue with Google", Icons.Default.MailOutline) {
            onAuthenticated(nameInput.trim().ifEmpty { "Google Player" })
        }
        Spacer(Modifier.height(10.dp))
        LoginOption("Continue with Facebook", Icons.Default.Groups) {
            onAuthenticated(nameInput.trim().ifEmpty { "FB Royale" })
        }
        Spacer(Modifier.height(10.dp))
        LoginOption("Continue with phone number", Icons.Default.PhoneAndroid) {
            onAuthenticated(nameInput.trim().ifEmpty { "Mobile Champion" })
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onAuthenticated(resolvedName) },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, RoyalGold)
        ) {
            Text("PLAY AS GUEST", color = RoyalGold, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.weight(1f))
        Text("By continuing, you agree to our Terms & Privacy Policy.", color = MutedGrey, fontSize = 10.sp, textAlign = TextAlign.Center)
    }
}

@Composable
private fun LoginOption(label: String, icon: ImageVector, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, Color(0xFF34343D))
    ) {
        Icon(icon, contentDescription = null, tint = RoyalGold)
        Spacer(Modifier.width(12.dp))
        Text(label, color = RoyalWhite)
    }
}

@Composable
private fun HomeScreen(
    playerName: String,
    onUpdateName: (String) -> Unit,
    onStartMatch: (GameMatchState) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf(0) }
    var showPrivateRoomDialog by remember { mutableStateOf(false) }
    var invitedTargetName by remember { mutableStateOf<String?>(null) }
    var joinCodeInput by remember { mutableStateOf("") }
    var isConnectingRoom by remember { mutableStateOf(false) }
    var coins by remember { mutableStateOf(2500) }

    fun createAndLaunchOnlineRoom(opponentLabel: String = "Friend (Yellow)") {
        val code = OnlineRoomManager.generateRoomCode()
        val state = GameMatchState(
            modeTitle = "Private Room (Host)",
            seats = mapOf(
                PlayerColor.RED to SeatType.ONLINE,
                PlayerColor.GREEN to SeatType.OFF,
                PlayerColor.YELLOW to SeatType.ONLINE,
                PlayerColor.BLUE to SeatType.OFF
            ),
            playerNames = mapOf(
                PlayerColor.RED to playerName,
                PlayerColor.GREEN to "Closed",
                PlayerColor.YELLOW to opponentLabel,
                PlayerColor.BLUE to "Closed"
            ),
            statusBanner = "Room $code ready! Invited $opponentLabel.",
            isOnlineRoom = true,
            roomCode = code,
            localOnlineColor = PlayerColor.RED,
            lastActionId = 1L
        )
        RoyaleSocialStore.lobbyChat.add(
            LobbyChatItem(
                id = "inv_${System.currentTimeMillis()}",
                sender = playerName,
                message = "🎮 Invited $opponentLabel to Private Room Code: $code",
                time = RoyaleSocialStore.nowTime()
            )
        )
        isConnectingRoom = true
        scope.launch {
            OnlineRoomManager.publishState(code, state, playerName)
            isConnectingRoom = false
            showPrivateRoomDialog = false
            invitedTargetName = null
            onStartMatch(state)
        }
    }

    if (showPrivateRoomDialog || invitedTargetName != null) {
        AlertDialog(
            onDismissRequest = {
                if (!isConnectingRoom) {
                    showPrivateRoomDialog = false
                    invitedTargetName = null
                }
            },
            containerColor = DeepCharcoal,
            title = {
                Text(
                    if (invitedTargetName != null) "Invite $invitedTargetName" else "Private Online Room",
                    color = RoyalGold,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        if (invitedTargetName != null)
                            "Create a private room & automatically post the room invite code for $invitedTargetName!"
                        else
                            "Create a new room code to share with a friend, or enter an existing room code to join live.",
                        color = RoyalWhite,
                        fontSize = 13.sp
                    )
                    Button(
                        onClick = { createAndLaunchOnlineRoom(invitedTargetName ?: "Friend (Yellow)") },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalBlack)
                    ) {
                        Text(
                            if (isConnectingRoom) "CREATING ROOM..." else "CREATE & INVITE NOW",
                            fontWeight = FontWeight.Bold
                        )
                    }

                    HorizontalDivider(color = Color(0xFF34343D))

                    OutlinedTextField(
                        value = joinCodeInput,
                        onValueChange = { joinCodeInput = it.uppercase() },
                        singleLine = true,
                        label = { Text("Enter Room Code (e.g. ROYALE-AB12)") },
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedButton(
                        onClick = {
                            val cleanCode = joinCodeInput.trim().uppercase()
                            if (cleanCode.length < 4) {
                                Toast.makeText(context, "Enter a valid room code", Toast.LENGTH_SHORT).show()
                                return@OutlinedButton
                            }
                            isConnectingRoom = true
                            scope.launch {
                                val existing = OnlineRoomManager.fetchLatestState(cleanCode, 0L)
                                isConnectingRoom = false
                                showPrivateRoomDialog = false
                                invitedTargetName = null
                                val joinedState = (existing ?: GameMatchState(
                                    modeTitle = "Private Room (Guest)",
                                    seats = mapOf(
                                        PlayerColor.RED to SeatType.ONLINE,
                                        PlayerColor.GREEN to SeatType.OFF,
                                        PlayerColor.YELLOW to SeatType.ONLINE,
                                        PlayerColor.BLUE to SeatType.OFF
                                    ),
                                    statusBanner = "Joined $cleanCode as Yellow!",
                                    isOnlineRoom = true,
                                    roomCode = cleanCode
                                )).copy(
                                    localOnlineColor = PlayerColor.YELLOW,
                                    playerNames = mapOf(
                                        PlayerColor.RED to "Host (Red)",
                                        PlayerColor.GREEN to "Closed",
                                        PlayerColor.YELLOW to playerName,
                                        PlayerColor.BLUE to "Closed"
                                    )
                                )
                                onStartMatch(joinedState)
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, RoyalGold)
                    ) {
                        Text(if (isConnectingRoom) "CONNECTING..." else "JOIN ROOM", color = RoyalGold, fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showPrivateRoomDialog = false; invitedTargetName = null }) {
                    Text("Cancel", color = MutedGrey)
                }
            }
        )
    }

    Scaffold(
        containerColor = RoyalBlack,
        bottomBar = {
            NavigationBar(containerColor = DeepCharcoal, contentColor = RoyalGold) {
                val tabs = listOf(
                    Triple("Home", Icons.Default.Home, 0),
                    Triple("Feed", Icons.Default.Public, 1),
                    Triple("Play", Icons.Default.Casino, 2),
                    Triple("Chat", Icons.Default.ChatBubble, 3),
                    Triple("Profile", Icons.Default.Person, 4)
                )
                tabs.forEach { (label, icon, index) ->
                    NavigationBarItem(
                        selected = selectedTab == index,
                        onClick = {
                            if (index == 2) {
                                onStartMatch(
                                    GameMatchState(
                                        modeTitle = "4 Players Classic",
                                        playerNames = mapOf(
                                            PlayerColor.RED to playerName,
                                            PlayerColor.GREEN to "Bot Zoya",
                                            PlayerColor.YELLOW to "Bot Kabir",
                                            PlayerColor.BLUE to "Bot Hamza"
                                        )
                                    )
                                )
                            } else {
                                selectedTab = index
                            }
                        },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, fontSize = 10.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = RoyalGold,
                            selectedTextColor = RoyalGold,
                            indicatorColor = RoyalGold.copy(alpha = .12f),
                            unselectedIconColor = MutedGrey,
                            unselectedTextColor = MutedGrey
                        )
                    )
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            // Show active voice/video call bar even while browsing Home/Feed/Chat
            VoiceVideoCallOverlay(localPlayerName = playerName)

            when (selectedTab) {
                1 -> VictoryFeedTab(
                    modifier = Modifier.weight(1f),
                    playerName = playerName,
                    onInvitePlayer = { target -> invitedTargetName = target }
                )
                3 -> GlobalChatRoomTab(
                    modifier = Modifier.weight(1f),
                    playerName = playerName,
                    onInvitePlayer = { target -> invitedTargetName = target }
                )
                4 -> ProfileAndHistoryTab(
                    modifier = Modifier.weight(1f),
                    playerName = playerName,
                    coins = coins,
                    onUpdateName = onUpdateName,
                    onLogout = onLogout
                )
                else -> LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text("LUDO ROYALE", color = RoyalGold, fontSize = 12.sp, letterSpacing = 2.sp, fontWeight = FontWeight.Bold)
                                Text("Welcome, $playerName", color = RoyalWhite, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                            }
                            Surface(
                                color = DeepCharcoal,
                                shape = RoundedCornerShape(20.dp),
                                border = BorderStroke(1.dp, RoyalGold.copy(alpha = 0.5f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.MonetizationOn, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("$coins", color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }

                    item {
                        Text("GAME MODES", color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModeCard(
                                title = "1 vs 1",
                                subtitle = "Quick duel vs AI",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onStartMatch(
                                        GameMatchState(
                                            modeTitle = "1 vs 1 Quick Duel",
                                            seats = mapOf(
                                                PlayerColor.RED to SeatType.HUMAN,
                                                PlayerColor.GREEN to SeatType.OFF,
                                                PlayerColor.YELLOW to SeatType.AI,
                                                PlayerColor.BLUE to SeatType.OFF
                                            ),
                                            playerNames = mapOf(
                                                PlayerColor.RED to playerName,
                                                PlayerColor.GREEN to "Closed",
                                                PlayerColor.YELLOW to "Grandmaster AI",
                                                PlayerColor.BLUE to "Closed"
                                            )
                                        )
                                    )
                                }
                            )
                            ModeCard(
                                title = "4 Players",
                                subtitle = "Classic match",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onStartMatch(
                                        GameMatchState(
                                            modeTitle = "4 Players Classic",
                                            playerNames = mapOf(
                                                PlayerColor.RED to playerName,
                                                PlayerColor.GREEN to "Bot Zoya",
                                                PlayerColor.YELLOW to "Bot Kabir",
                                                PlayerColor.BLUE to "Bot Hamza"
                                            )
                                        )
                                    )
                                }
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            ModeCard(
                                title = "Pass & Play",
                                subtitle = "2-4 Friends on 1 Phone",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    onStartMatch(
                                        GameMatchState(
                                            modeTitle = "Local Pass & Play",
                                            seats = mapOf(
                                                PlayerColor.RED to SeatType.HUMAN,
                                                PlayerColor.GREEN to SeatType.HUMAN,
                                                PlayerColor.YELLOW to SeatType.HUMAN,
                                                PlayerColor.BLUE to SeatType.HUMAN
                                            ),
                                            playerNames = mapOf(
                                                PlayerColor.RED to "Player 1",
                                                PlayerColor.GREEN to "Player 2",
                                                PlayerColor.YELLOW to "Player 3",
                                                PlayerColor.BLUE to "Player 4"
                                            )
                                        )
                                    )
                                }
                            )
                            ModeCard(
                                title = "Private Room",
                                subtitle = "Online Mic & Video",
                                modifier = Modifier.weight(1f),
                                onClick = { showPrivateRoomDialog = true }
                            )
                        }
                    }

                    item {
                        GoldButton(text = "PLAY ONLINE ROOM", onClick = { showPrivateRoomDialog = true })
                    }

                    // Active Players Directory with Invite, Voice Call, Video Call & Block
                    item {
                        Text("ONLINE PLAYERS & CALLS", color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                    val visiblePlayers = RoyaleSocialStore.directoryPlayers.filter { !RoyaleSocialStore.isBlocked(it.name) }
                    items(visiblePlayers) { player ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(DeepCharcoal, RoundedCornerShape(14.dp))
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .background(if (player.isOnline) Color(0xFF2E9E5B) else MutedGrey, CircleShape)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(Modifier.weight(1f)) {
                                Text(player.name, color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                Text(player.status, color = MutedGrey, fontSize = 10.sp)
                            }
                            IconButton(onClick = { RoyaleSocialStore.startCall(player.name, video = false) }) {
                                Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = RoyalGold, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { RoyaleSocialStore.startCall(player.name, video = true) }) {
                                Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = RoyalGold, modifier = Modifier.size(18.dp))
                            }
                            OutlinedButton(
                                onClick = { invitedTargetName = player.name },
                                border = BorderStroke(1.dp, RoyalGold),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp)
                            ) {
                                Text("Invite", color = RoyalGold, fontSize = 11.sp)
                            }
                        }
                    }

                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            SmallFeature("Victory Feed", Icons.Default.Public, Modifier.weight(1f)) { selectedTab = 1 }
                            SmallFeature("Chat Room", Icons.Default.Chat, Modifier.weight(1f)) { selectedTab = 3 }
                            SmallFeature("+500 Bonus", Icons.Default.CardGiftcard, Modifier.weight(1f)) {
                                coins += 500
                                Toast.makeText(context, "+500 Royal Coins Claimed!", Toast.LENGTH_SHORT).show()
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileAndHistoryTab(
    modifier: Modifier,
    playerName: String,
    coins: Int,
    onUpdateName: (String) -> Unit,
    onLogout: () -> Unit
) {
    var editName by remember { mutableStateOf(playerName) }
    val context = LocalContext.current

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.AccountCircle, contentDescription = null, tint = RoyalGold, modifier = Modifier.size(76.dp))
                Text(playerName, color = RoyalWhite, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                Text("Royal Coins: $coins", color = RoyalGold, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            }
        }

        item {
            OutlinedTextField(
                value = editName,
                onValueChange = { editName = it },
                label = { Text("Display Name") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(8.dp))
            GoldButton(text = "SAVE PROFILE") {
                if (editName.isNotBlank()) {
                    onUpdateName(editName.trim())
                    Toast.makeText(context, "Profile updated!", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // Match History Section
        item {
            Text("MATCH HISTORY", color = RoyalGold, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        items(RoyaleSocialStore.matchHistory) { rec ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(DeepCharcoal, RoundedCornerShape(12.dp))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Default.EmojiEvents, contentDescription = null, tint = RoyalGold)
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text("${rec.mode} • ${rec.result}", color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    Text("${rec.opponentSummary} (${rec.dateStr})", color = MutedGrey, fontSize = 11.sp)
                }
                Text("+${rec.coinsEarned}", color = Color(0xFF2E9E5B), fontWeight = FontWeight.Bold, fontSize = 12.sp)
            }
        }

        // Blocked Players Section (Unblock support)
        item {
            Text("BLOCKED PLAYERS (${RoyaleSocialStore.blockedUsers.size})", color = Color(0xFFE53935), fontWeight = FontWeight.Bold, fontSize = 14.sp)
        }
        if (RoyaleSocialStore.blockedUsers.isEmpty()) {
            item {
                Text("No blocked players.", color = MutedGrey, fontSize = 12.sp)
            }
        } else {
            items(RoyaleSocialStore.blockedUsers) { blockedName ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(DeepCharcoal, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(blockedName, color = RoyalWhite, modifier = Modifier.weight(1f), fontSize = 13.sp)
                    OutlinedButton(onClick = { RoyaleSocialStore.toggleBlockUser(blockedName) }) {
                        Text("Unblock", color = RoyalGold, fontSize = 11.sp)
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = onLogout,
                modifier = Modifier.fillMaxWidth(),
                border = BorderStroke(1.dp, Color(0xFFE53935))
            ) {
                Text("SWITCH ACCOUNT", color = Color(0xFFE53935))
            }
        }
    }
}

@Composable
private fun ModeCard(title: String, subtitle: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .background(DeepCharcoal, RoundedCornerShape(16.dp))
            .border(1.dp, Color(0xFF34343D), RoundedCornerShape(16.dp))
            .clickable { onClick() }
            .padding(14.dp)
    ) {
        Icon(Icons.Default.Casino, contentDescription = null, tint = RoyalGold)
        Spacer(Modifier.height(8.dp))
        Text(title, color = RoyalWhite, fontWeight = FontWeight.Bold, fontSize = 14.sp)
        Text(subtitle, color = MutedGrey, fontSize = 10.sp)
    }
}

@Composable
private fun SmallFeature(title: String, icon: ImageVector, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Column(
        modifier = modifier
            .background(DeepCharcoal, RoundedCornerShape(14.dp))
            .clickable { onClick() }
            .padding(vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(icon, contentDescription = null, tint = RoyalGold)
        Spacer(Modifier.height(6.dp))
        Text(title, color = RoyalWhite, fontSize = 11.sp)
    }
}

@Composable
private fun GoldButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(54.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = RoyalGold, contentColor = RoyalBlack)
    ) {
        Text(text, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.sp)
    }
}
