package com.ludoroyale.app

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import kotlin.random.Random

object OnlineRoomManager {
    private const val RELAY_BASE = "https://ntfy.sh"

    fun generateRoomCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val suffix = (1..4).map { chars[Random.nextInt(chars.length)] }.joinToString("")
        return "ROYALE-$suffix"
    }

    private fun topicUrl(roomCode: String): String {
        val clean = roomCode.trim().uppercase().replace(Regex("[^A-Z0-9-]"), "")
        return "$RELAY_BASE/ludoroyale_room_$clean"
    }

    private fun chatTopicUrl(roomCode: String): String {
        val clean = roomCode.trim().uppercase().replace(Regex("[^A-Z0-9-]"), "")
        return "$RELAY_BASE/ludoroyale_chat_$clean"
    }

    suspend fun publishState(roomCode: String, state: GameMatchState, senderName: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val json = serializeState(state, senderName)
                val url = URL(topicUrl(roomCode))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 5000
                    readTimeout = 5000
                    setRequestProperty("Title", "LudoRoyaleSync")
                    setRequestProperty("Content-Type", "text/plain; charset=utf-8")
                }
                conn.outputStream.use { it.write(json.toByteArray(Charsets.UTF_8)) }
                val code = conn.responseCode
                conn.disconnect()
                code in 200..299
            } catch (_: Exception) {
                false
            }
        }

    suspend fun fetchLatestState(roomCode: String, currentActionId: Long): GameMatchState? =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("${topicUrl(roomCode)}/json?poll=1&since=10m")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@withContext null
                }
                val lines = BufferedReader(InputStreamReader(conn.inputStream)).readLines()
                conn.disconnect()

                var newest: GameMatchState? = null
                var maxAction = currentActionId
                for (line in lines) {
                    if (line.isBlank()) continue
                    val wrapper = JSONObject(line)
                    val msg = wrapper.optString("message", "")
                    if (!msg.startsWith("{")) continue
                    val parsed = deserializeState(msg, roomCode) ?: continue
                    if (parsed.lastActionId > maxAction) {
                        maxAction = parsed.lastActionId
                        newest = parsed
                    }
                }
                newest
            } catch (_: Exception) {
                null
            }
        }

    suspend fun sendRoomChat(roomCode: String, sender: String, text: String): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val payload = JSONObject().apply {
                    put("sender", sender)
                    put("text", text)
                    put("ts", System.currentTimeMillis())
                }.toString()
                val url = URL(chatTopicUrl(roomCode))
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    doOutput = true
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
                val ok = conn.responseCode in 200..299
                conn.disconnect()
                ok
            } catch (_: Exception) {
                false
            }
        }

    suspend fun fetchRoomChats(roomCode: String): List<Pair<String, String>> =
        withContext(Dispatchers.IO) {
            try {
                val url = URL("${chatTopicUrl(roomCode)}/json?poll=1&since=30m")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 4000
                    readTimeout = 4000
                }
                if (conn.responseCode !in 200..299) {
                    conn.disconnect()
                    return@withContext emptyList()
                }
                val lines = BufferedReader(InputStreamReader(conn.inputStream)).readLines()
                conn.disconnect()
                val result = mutableListOf<Pair<String, String>>()
                for (line in lines) {
                    if (line.isBlank()) continue
                    val wrapper = JSONObject(line)
                    val msg = wrapper.optString("message", "")
                    if (!msg.startsWith("{")) continue
                    val obj = JSONObject(msg)
                    result.add(obj.optString("sender", "Player") to obj.optString("text", ""))
                }
                result
            } catch (_: Exception) {
                emptyList()
            }
        }

    private fun serializeState(state: GameMatchState, senderName: String): String {
        val root = JSONObject()
        root.put("actionId", state.lastActionId)
        root.put("turn", state.currentTurn.name)
        root.put("dice", state.diceValue)
        root.put("hasRolled", state.hasRolled)
        root.put("sixes", state.consecutiveSixes)
        root.put("banner", state.statusBanner)
        root.put("sender", senderName)

        val tokensArr = JSONArray()
        for (t in state.tokens) {
            tokensArr.put(JSONObject().apply {
                put("c", t.color.name)
                put("i", t.index)
                put("s", t.step)
            })
        }
        root.put("tokens", tokensArr)

        val movableArr = JSONArray()
        state.movableTokenIndices.forEach { movableArr.put(it) }
        root.put("movable", movableArr)

        val winnersArr = JSONArray()
        state.winners.forEach { winnersArr.put(it.name) }
        root.put("winners", winnersArr)
        return root.toString()
    }

    private fun deserializeState(raw: String, roomCode: String): GameMatchState? {
        return try {
            val root = JSONObject(raw)
            val actionId = root.getLong("actionId")
            val turn = PlayerColor.valueOf(root.getString("turn"))
            val dice = root.getInt("dice")
            val hasRolled = root.getBoolean("hasRolled")
            val sixes = root.getInt("sixes")
            val banner = root.optString("banner", "")

            val tokensArr = root.getJSONArray("tokens")
            val tokens = (0 until tokensArr.length()).map { i ->
                val obj = tokensArr.getJSONObject(i)
                TokenState(
                    color = PlayerColor.valueOf(obj.getString("c")),
                    index = obj.getInt("i"),
                    step = obj.getInt("s")
                )
            }
            val movableArr = root.optJSONArray("movable") ?: JSONArray()
            val movable = (0 until movableArr.length()).map { movableArr.getInt(it) }
            val winnersArr = root.optJSONArray("winners") ?: JSONArray()
            val winners = (0 until winnersArr.length()).map { PlayerColor.valueOf(winnersArr.getString(it)) }

            GameMatchState(
                modeTitle = "Online Private Room",
                seats = mapOf(
                    PlayerColor.RED to SeatType.ONLINE,
                    PlayerColor.GREEN to SeatType.OFF,
                    PlayerColor.YELLOW to SeatType.ONLINE,
                    PlayerColor.BLUE to SeatType.OFF
                ),
                playerNames = mapOf(
                    PlayerColor.RED to "Host (Red)",
                    PlayerColor.GREEN to "Empty",
                    PlayerColor.YELLOW to "Guest (Yellow)",
                    PlayerColor.BLUE to "Empty"
                ),
                tokens = tokens,
                currentTurn = turn,
                diceValue = dice,
                hasRolled = hasRolled,
                consecutiveSixes = sixes,
                statusBanner = banner,
                winners = winners,
                movableTokenIndices = movable,
                isOnlineRoom = true,
                roomCode = roomCode,
                lastActionId = actionId
            )
        } catch (_: Exception) {
            null
        }
    }
}
