package com.ludoroyale.app

import android.widget.Toast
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val CardDark = Color(0xFF17171D)
private val GoldAccent = Color(0xFFD4AF37)
private val TextLight = Color(0xFFF5F3EE)
private val TextDim = Color(0xFF92929B)

/**
 * Victory Feed & Social Hub:
 * - Players can post their match victories & view others' posts
 * - Like posts, tap any player to Invite to match, Voice/Video Call, or Block/Unblock
 */
@Composable
fun VictoryFeedTab(
    modifier: Modifier,
    playerName: String,
    onInvitePlayer: (String) -> Unit
) {
    val context = LocalContext.current
    var newPostCaption by remember { mutableStateOf("") }
    var selectedPlayerSheet by remember { mutableStateOf<String?>(null) }

    if (selectedPlayerSheet != null) {
        val target = selectedPlayerSheet!!
        val blocked = RoyaleSocialStore.isBlocked(target)
        AlertDialog(
            onDismissRequest = { selectedPlayerSheet = null },
            containerColor = CardDark,
            title = { Text(target, color = GoldAccent, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Connect with $target in Ludo Royale:", color = TextLight, fontSize = 13.sp)
                    Button(
                        onClick = {
                            selectedPlayerSheet = null
                            onInvitePlayer(target)
                        },
                        enabled = !blocked,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF0B0B0F))
                    ) {
                        Icon(Icons.Default.SportsEsports, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("INVITE TO LUDO MATCH", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            selectedPlayerSheet = null
                            RoyaleSocialStore.startCall(target, video = false)
                        },
                        enabled = !blocked,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, GoldAccent)
                    ) {
                        Icon(Icons.Default.Call, contentDescription = null, tint = GoldAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("VOICE CALL (MIC)", color = GoldAccent)
                    }
                    OutlinedButton(
                        onClick = {
                            selectedPlayerSheet = null
                            RoyaleSocialStore.startCall(target, video = true)
                        },
                        enabled = !blocked,
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, GoldAccent)
                    ) {
                        Icon(Icons.Default.Videocam, contentDescription = null, tint = GoldAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("VIDEO CALL", color = GoldAccent)
                    }
                    OutlinedButton(
                        onClick = {
                            RoyaleSocialStore.toggleBlockUser(target)
                            selectedPlayerSheet = null
                            Toast.makeText(
                                context,
                                if (!blocked) "$target Blocked" else "$target Unblocked",
                                Toast.LENGTH_SHORT
                            ).show()
                        },
                        modifier = Modifier.fillMaxWidth(),
                        border = BorderStroke(1.dp, Color(0xFFE53935))
                    ) {
                        Icon(Icons.Default.Block, contentDescription = null, tint = Color(0xFFE53935))
                        Spacer(Modifier.width(8.dp))
                        Text(if (blocked) "UNBLOCK PLAYER" else "BLOCK PLAYER", color = Color(0xFFE53935))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { selectedPlayerSheet = null }) {
                    Text("Close", color = TextDim)
                }
            }
        )
    }

    val visiblePosts = RoyaleSocialStore.victoryPosts.filter { !RoyaleSocialStore.isBlocked(it.authorName) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text("VICTORY FEED & COMMUNITY", color = GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
            Text("Share your wins, see other champions & invite them to play", color = TextDim, fontSize = 12.sp)
        }

        // Create Victory Post Box
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardDark, RoundedCornerShape(16.dp))
                    .border(1.dp, GoldAccent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Text("POST YOUR VICTORY", color = GoldAccent, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = newPostCaption,
                    onValueChange = { newPostCaption = it },
                    placeholder = { Text("Write about your win or share room code...") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 3
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = {
                        RoyaleSocialStore.addVictoryPost(
                            author = playerName,
                            mode = "Ludo Royale Arena",
                            caption = newPostCaption.trim()
                        )
                        newPostCaption = ""
                        Toast.makeText(context, "Victory post published to feed!", Toast.LENGTH_SHORT).show()
                    },
                    modifier = Modifier.align(Alignment.End),
                    colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF0B0B0F))
                ) {
                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("PUBLISH POST", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                }
            }
        }

        items(visiblePosts, key = { it.id }) { post ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(CardDark, RoundedCornerShape(16.dp))
                    .border(1.dp, Color(0xFF2E2E38), RoundedCornerShape(16.dp))
                    .padding(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            if (post.authorName != playerName) {
                                selectedPlayerSheet = post.authorName
                            }
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .background(GoldAccent.copy(alpha = 0.2f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            post.authorName.take(1).uppercase(),
                            color = GoldAccent,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(post.authorName, color = TextLight, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("Level ${post.authorLevel} • ${post.matchMode} • ${post.timestamp}", color = TextDim, fontSize = 11.sp)
                    }
                    if (post.authorName != playerName) {
                        OutlinedButton(
                            onClick = { onInvitePlayer(post.authorName) },
                            border = BorderStroke(1.dp, GoldAccent),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text("Invite", color = GoldAccent, fontSize = 11.sp)
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(post.caption, color = TextLight, fontSize = 13.sp)
                Spacer(Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            val idx = RoyaleSocialStore.victoryPosts.indexOfFirst { it.id == post.id }
                            if (idx >= 0) {
                                val liked = !post.isLikedByMe
                                RoyaleSocialStore.victoryPosts[idx] = post.copy(
                                    isLikedByMe = liked,
                                    likes = if (liked) post.likes + 1 else (post.likes - 1).coerceAtLeast(0)
                                )
                            }
                        }
                    ) {
                        Icon(
                            if (post.isLikedByMe) Icons.Default.Favorite else Icons.Default.FavoriteBorder,
                            contentDescription = null,
                            tint = if (post.isLikedByMe) Color(0xFFE53935) else TextDim,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("${post.likes} Likes", color = TextLight, fontSize = 12.sp)
                    }

                    if (post.authorName != playerName) {
                        Row {
                            IconButton(onClick = { RoyaleSocialStore.startCall(post.authorName, video = false) }) {
                                Icon(Icons.Default.Call, contentDescription = "Voice Call", tint = GoldAccent, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { RoyaleSocialStore.startCall(post.authorName, video = true) }) {
                                Icon(Icons.Default.Videocam, contentDescription = "Video Call", tint = GoldAccent, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = {
                                RoyaleSocialStore.toggleBlockUser(post.authorName)
                                Toast.makeText(context, "${post.authorName} blocked", Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(Icons.Default.Block, contentDescription = "Block", tint = Color(0xFFE53935), modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GlobalChatRoomTab(
    modifier: Modifier,
    playerName: String,
    onInvitePlayer: (String) -> Unit
) {
    val context = LocalContext.current
    var draft by remember { mutableStateOf("") }
    var actionTarget by remember { mutableStateOf<String?>(null) }

    if (actionTarget != null) {
        val target = actionTarget!!
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = CardDark,
            title = { Text(target, color = GoldAccent, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { actionTarget = null; onInvitePlayer(target) },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(containerColor = GoldAccent, contentColor = Color(0xFF0B0B0F))
                    ) {
                        Text("INVITE TO GAME", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { actionTarget = null; RoyaleSocialStore.startCall(target, video = false) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("VOICE CALL (OPEN MIC)", color = GoldAccent)
                    }
                    OutlinedButton(
                        onClick = { actionTarget = null; RoyaleSocialStore.startCall(target, video = true) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("VIDEO CALL", color = GoldAccent)
                    }
                    OutlinedButton(
                        onClick = {
                            RoyaleSocialStore.toggleBlockUser(target)
                            actionTarget = null
                            Toast.makeText(context, "$target blocked!", Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("BLOCK USER", color = Color(0xFFE53935))
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { actionTarget = null }) { Text("Close", color = TextDim) }
            }
        )
    }

    val visibleMessages = RoyaleSocialStore.lobbyChat.filter { !RoyaleSocialStore.isBlocked(it.sender) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(18.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("ROYALE CHAT ROOM", color = GoldAccent, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp)
                Text("Tap any player to Invite, Call, or Block", color = TextDim, fontSize = 11.sp)
            }
            IconButton(onClick = { RoyaleSocialStore.startCall("Lobby Voice Channel", video = false) }) {
                Icon(Icons.Default.Mic, contentDescription = "Open Voice Room", tint = GoldAccent)
            }
        }
        Spacer(Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(visibleMessages, key = { it.id }) { item ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (item.isSystem) Color(0xFF242017) else CardDark,
                            RoundedCornerShape(12.dp)
                        )
                        .clickable(enabled = !item.isSystem && item.sender != playerName) {
                            actionTarget = item.sender
                        }
                        .padding(12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.sender,
                            color = if (item.isSystem) GoldAccent else Color(0xFFF5D77A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Text(item.time, color = TextDim, fontSize = 10.sp)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(item.message, color = TextLight, fontSize = 13.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                modifier = Modifier.weight(1f),
                singleLine = true,
                placeholder = { Text("Message players or drop room code...") }
            )
            Spacer(Modifier.width(8.dp))
            IconButton(
                onClick = {
                    if (draft.isNotBlank()) {
                        RoyaleSocialStore.lobbyChat.add(
                            LobbyChatItem(
                                id = "msg_${System.currentTimeMillis()}",
                                sender = playerName,
                                message = draft.trim(),
                                time = RoyaleSocialStore.nowTime()
                            )
                        )
                        draft = ""
                    }
                },
                modifier = Modifier.background(GoldAccent, CircleShape)
            ) {
                Icon(Icons.Default.Send, contentDescription = "Send", tint = Color(0xFF0B0B0F))
            }
        }
    }
}
