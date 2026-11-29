package com.ludoroyale.app

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VictoryPost(
    val id: String,
    val authorName: String,
    val authorLevel: Int,
    val matchMode: String,
    val caption: String,
    val timestamp: String,
    val likes: Int = 0,
    val isLikedByMe: Boolean = false
)

data class MatchHistoryRecord(
    val id: String,
    val mode: String,
    val opponentSummary: String,
    val result: String, // "WON" or "COMPLETED"
    val coinsEarned: Int,
    val dateStr: String
)

data class LobbyChatItem(
    val id: String,
    val sender: String,
    val message: String,
    val time: String,
    val isSystem: Boolean = false
)

data class RoyalePlayerProfile(
    val id: String,
    val name: String,
    val level: Int,
    val status: String,
    val isOnline: Boolean
)

/**
 * Shared in-memory social state for Feed Posts, Match History, Chat Room, Voice/Video Call status & Block List.
 */
object RoyaleSocialStore {
    val blockedUsers = mutableStateListOf<String>()

    val directoryPlayers = mutableStateListOf(
        RoyalePlayerProfile("u1", "Ayan Khan", 8, "Online • Ready for 1v1", true),
        RoyalePlayerProfile("u2", "Sara Malik", 5, "Online • In Lobby Chat", true),
        RoyalePlayerProfile("u3", "Bilal Ahmed", 12, "In Match • 4 Players", true),
        RoyalePlayerProfile("u4", "Zainab Ali", 4, "Offline • Last seen 1h ago", false),
        RoyalePlayerProfile("u5", "Usman Tariq", 9, "Online • Voice Room", true)
    )

    val victoryPosts = mutableStateListOf(
        VictoryPost(
            id = "p1",
            authorName = "Ayan Khan",
            authorLevel = 8,
            matchMode = "1 vs 1 Quick Duel",
            caption = "Captured 3 tokens on the final stretch and claimed the Royal Crown! Who wants a rematch?",
            timestamp = "12 mins ago",
            likes = 14
        ),
        VictoryPost(
            id = "p2",
            authorName = "Sara Malik",
            authorLevel = 5,
            matchMode = "4 Players Classic",
            caption = "Unbeaten streak! Rolling three 6s almost cost me the match, but Yellow brought it home!",
            timestamp = "45 mins ago",
            likes = 23
        )
    )

    val matchHistory = mutableStateListOf(
        MatchHistoryRecord("h1", "4 Players Classic", "vs Bot Zoya, Kabir, Hamza", "WON", 500, "Today"),
        MatchHistoryRecord("h2", "1 vs 1 Quick Duel", "vs Grandmaster AI", "WON", 250, "Yesterday")
    )

    val lobbyChat = mutableStateListOf(
        LobbyChatItem("c1", "System", "Welcome to Ludo Royale Global Chat! Tap any player name to Invite, Call, or Block.", "Now", true),
        LobbyChatItem("c2", "Ayan Khan", "Salam everyone! Anyone joining Private Room?", "10:42 AM"),
        LobbyChatItem("c3", "Sara Malik", "Drop your room code here, mic is ready!", "10:44 AM")
    )

    val activeCallPeer = mutableStateOf<String?>(null)
    val isVideoCallActive = mutableStateOf(false)
    val isMicMuted = mutableStateOf(false)
    val isCameraEnabled = mutableStateOf(true)

    fun nowTime(): String = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(Date())

    fun addVictoryPost(author: String, mode: String, caption: String) {
        victoryPosts.add(
            0,
            VictoryPost(
                id = "post_${System.currentTimeMillis()}",
                authorName = author,
                authorLevel = 2,
                matchMode = mode,
                caption = caption.ifBlank { "Just won a thrilling match in $mode! Challenge me anytime." },
                timestamp = "Just now",
                likes = 1,
                isLikedByMe = true
            )
        )
    }

    fun recordMatch(mode: String, opponents: String, won: Boolean) {
        matchHistory.add(
            0,
            MatchHistoryRecord(
                id = "hist_${System.currentTimeMillis()}",
                mode = mode,
                opponentSummary = opponents,
                result = if (won) "WON" else "PLAYED",
                coinsEarned = if (won) 500 else 100,
                dateStr = nowTime()
            )
        )
    }

    fun toggleBlockUser(userName: String) {
        if (userName == "System") return
        if (blockedUsers.contains(userName)) {
            blockedUsers.remove(userName)
        } else {
            blockedUsers.add(userName)
        }
    }

    fun isBlocked(userName: String): Boolean = blockedUsers.contains(userName)

    fun startCall(peerName: String, video: Boolean) {
        activeCallPeer.value = peerName
        isVideoCallActive.value = video
        isMicMuted.value = false
        isCameraEnabled.value = video
    }

    fun endCall() {
        activeCallPeer.value = null
        isVideoCallActive.value = false
    }
}
