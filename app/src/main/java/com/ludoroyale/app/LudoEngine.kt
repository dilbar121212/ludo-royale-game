package com.ludoroyale.app

import kotlin.random.Random

enum class PlayerColor(val displayName: String, val startOffset: Int) {
    RED("Red", 0),
    GREEN("Green", 13),
    YELLOW("Yellow", 26),
    BLUE("Blue", 39)
}

enum class SeatType {
    HUMAN,
    AI,
    ONLINE,
    OFF
}

data class TokenState(
    val color: PlayerColor,
    val index: Int,
    val step: Int = -1
) {
    val isInYard: Boolean get() = step == -1
    val isFinished: Boolean get() = step == 56
    val isOnMainTrack: Boolean get() = step in 0..50

    fun globalTrackIndex(): Int? {
        if (!isOnMainTrack) return null
        return (color.startOffset + step) % 52
    }
}

data class GridCoord(val row: Int, val col: Int)

object LudoBoardGeometry {
    val mainTrackCoords: List<GridCoord> = listOf(
        GridCoord(6, 1), GridCoord(6, 2), GridCoord(6, 3), GridCoord(6, 4), GridCoord(6, 5),
        GridCoord(5, 6), GridCoord(4, 6), GridCoord(3, 6), GridCoord(2, 6), GridCoord(1, 6), GridCoord(0, 6),
        GridCoord(0, 7), GridCoord(0, 8),
        GridCoord(1, 8), GridCoord(2, 8), GridCoord(3, 8), GridCoord(4, 8), GridCoord(5, 8),
        GridCoord(6, 9), GridCoord(6, 10), GridCoord(6, 11), GridCoord(6, 12), GridCoord(6, 13), GridCoord(6, 14),
        GridCoord(7, 14), GridCoord(8, 14),
        GridCoord(8, 13), GridCoord(8, 12), GridCoord(8, 11), GridCoord(8, 10), GridCoord(8, 9),
        GridCoord(9, 8), GridCoord(10, 8), GridCoord(11, 8), GridCoord(12, 8), GridCoord(13, 8), GridCoord(14, 8),
        GridCoord(14, 7), GridCoord(14, 6),
        GridCoord(13, 6), GridCoord(12, 6), GridCoord(11, 6), GridCoord(10, 6), GridCoord(9, 6),
        GridCoord(8, 5), GridCoord(8, 4), GridCoord(8, 3), GridCoord(8, 2), GridCoord(8, 1), GridCoord(8, 0),
        GridCoord(7, 0), GridCoord(6, 0)
    )

    val safeGlobalIndices: Set<Int> = setOf(0, 8, 13, 21, 26, 34, 39, 47)

    val homeStretchCoords: Map<PlayerColor, List<GridCoord>> = mapOf(
        PlayerColor.RED to listOf(GridCoord(7, 1), GridCoord(7, 2), GridCoord(7, 3), GridCoord(7, 4), GridCoord(7, 5), GridCoord(7, 6)),
        PlayerColor.GREEN to listOf(GridCoord(1, 7), GridCoord(2, 7), GridCoord(3, 7), GridCoord(4, 7), GridCoord(5, 7), GridCoord(6, 7)),
        PlayerColor.YELLOW to listOf(GridCoord(7, 13), GridCoord(7, 12), GridCoord(7, 11), GridCoord(7, 10), GridCoord(7, 9), GridCoord(7, 8)),
        PlayerColor.BLUE to listOf(GridCoord(13, 7), GridCoord(12, 7), GridCoord(11, 7), GridCoord(10, 7), GridCoord(9, 7), GridCoord(8, 7))
    )

    val yardTokenCoords: Map<PlayerColor, List<GridCoord>> = mapOf(
        PlayerColor.RED to listOf(GridCoord(2, 2), GridCoord(2, 3), GridCoord(3, 2), GridCoord(3, 3)),
        PlayerColor.GREEN to listOf(GridCoord(2, 11), GridCoord(2, 12), GridCoord(3, 11), GridCoord(3, 12)),
        PlayerColor.YELLOW to listOf(GridCoord(11, 11), GridCoord(11, 12), GridCoord(12, 11), GridCoord(12, 12)),
        PlayerColor.BLUE to listOf(GridCoord(11, 2), GridCoord(11, 3), GridCoord(12, 2), GridCoord(12, 3))
    )

    fun getCoord(token: TokenState): GridCoord {
        if (token.step == -1) return yardTokenCoords[token.color]!![token.index]
        if (token.step in 0..50) {
            val gIdx = (token.color.startOffset + token.step) % 52
            return mainTrackCoords[gIdx]
        }
        val stretchIdx = (token.step - 51).coerceIn(0, 5)
        return homeStretchCoords[token.color]!![stretchIdx]
    }
}

data class GameMatchState(
    val modeTitle: String = "Classic 4 Players",
    val seats: Map<PlayerColor, SeatType> = mapOf(
        PlayerColor.RED to SeatType.HUMAN,
        PlayerColor.GREEN to SeatType.AI,
        PlayerColor.YELLOW to SeatType.AI,
        PlayerColor.BLUE to SeatType.AI
    ),
    val playerNames: Map<PlayerColor, String> = mapOf(
        PlayerColor.RED to "You",
        PlayerColor.GREEN to "Royal Bot 1",
        PlayerColor.YELLOW to "Royal Bot 2",
        PlayerColor.BLUE to "Royal Bot 3"
    ),
    val tokens: List<TokenState> = PlayerColor.entries.flatMap { c ->
        (0..3).map { idx -> TokenState(c, idx, -1) }
    },
    val currentTurn: PlayerColor = PlayerColor.RED,
    val diceValue: Int = 6,
    val hasRolled: Boolean = false,
    val consecutiveSixes: Int = 0,
    val statusBanner: String = "Red's Turn — Tap Dice to Roll",
    val winners: List<PlayerColor> = emptyList(),
    val movableTokenIndices: List<Int> = emptyList(),
    val isOnlineRoom: Boolean = false,
    val roomCode: String = "",
    val localOnlineColor: PlayerColor? = null,
    val lastActionId: Long = 0L
)

object LudoRulesEngine {
    fun getMovableTokens(state: GameMatchState, dice: Int): List<Int> {
        val colorTokens = state.tokens.filter { it.color == state.currentTurn }
        val movable = mutableListOf<Int>()
        for (t in colorTokens) {
            if (t.isFinished) continue
            if (t.isInYard) {
                if (dice == 6) movable.add(t.index)
            } else if (t.step + dice <= 56) {
                movable.add(t.index)
            }
        }
        return movable
    }

    fun applyRoll(state: GameMatchState, forcedDice: Int? = null): GameMatchState {
        if (state.hasRolled || state.winners.size >= activePlayersCount(state) - 1) return state
        val dice = forcedDice ?: Random.nextInt(1, 7)
        val newSixes = if (dice == 6) state.consecutiveSixes + 1 else 0

        if (newSixes >= 3) {
            val next = nextActivePlayer(state, state.currentTurn)
            return state.copy(
                diceValue = dice,
                hasRolled = false,
                consecutiveSixes = 0,
                currentTurn = next,
                movableTokenIndices = emptyList(),
                statusBanner = "${state.currentTurn.displayName} rolled three 6s! Turn skipped → ${next.displayName}",
                lastActionId = state.lastActionId + 1
            )
        }

        val movable = getMovableTokens(state, dice)
        if (movable.isEmpty()) {
            val next = nextActivePlayer(state, state.currentTurn)
            return state.copy(
                diceValue = dice,
                hasRolled = false,
                consecutiveSixes = 0,
                currentTurn = next,
                movableTokenIndices = emptyList(),
                statusBanner = "${state.currentTurn.displayName} rolled $dice (no moves) → ${next.displayName}",
                lastActionId = state.lastActionId + 1
            )
        }

        return state.copy(
            diceValue = dice,
            hasRolled = true,
            consecutiveSixes = newSixes,
            movableTokenIndices = movable,
            statusBanner = "${state.currentTurn.displayName} rolled $dice — Select a glowing token",
            lastActionId = state.lastActionId + 1
        )
    }

    fun applyMove(state: GameMatchState, tokenIndex: Int): GameMatchState {
        if (!state.hasRolled || tokenIndex !in state.movableTokenIndices) return state
        val dice = state.diceValue
        val movingColor = state.currentTurn
        var capturedOpponent = false
        var reachedHome = false

        val updatedTokens = state.tokens.map { token ->
            if (token.color == movingColor && token.index == tokenIndex) {
                val newStep = if (token.isInYard) 0 else token.step + dice
                if (newStep == 56) reachedHome = true
                token.copy(step = newStep)
            } else {
                token
            }
        }.toMutableList()

        val movedToken = updatedTokens.first { it.color == movingColor && it.index == tokenIndex }
        val landedGlobal = movedToken.globalTrackIndex()
        if (landedGlobal != null && landedGlobal !in LudoBoardGeometry.safeGlobalIndices) {
            for (i in updatedTokens.indices) {
                val other = updatedTokens[i]
                if (other.color != movingColor && other.globalTrackIndex() == landedGlobal) {
                    val sameColorCount = updatedTokens.count {
                        it.color == other.color && it.globalTrackIndex() == landedGlobal
                    }
                    if (sameColorCount == 1) {
                        updatedTokens[i] = other.copy(step = -1)
                        capturedOpponent = true
                    }
                }
            }
        }

        val newWinners = state.winners.toMutableList()
        if (updatedTokens.count { it.color == movingColor && it.isFinished } == 4 && movingColor !in newWinners) {
            newWinners.add(movingColor)
        }

        val bonusTurn = (dice == 6 || capturedOpponent || reachedHome) && (movingColor !in newWinners)
        val nextPlayer = if (bonusTurn) movingColor else nextActivePlayer(state.copy(winners = newWinners), movingColor)

        val reason = when {
            capturedOpponent -> "Captured opponent! Bonus roll for ${movingColor.displayName}"
            reachedHome -> "Token reached Home! Bonus roll for ${movingColor.displayName}"
            dice == 6 && movingColor !in newWinners -> "Rolled 6! Extra roll for ${movingColor.displayName}"
            else -> "${nextPlayer.displayName}'s Turn — Tap Dice"
        }

        return state.copy(
            tokens = updatedTokens,
            hasRolled = false,
            consecutiveSixes = if (bonusTurn && dice == 6) state.consecutiveSixes else 0,
            currentTurn = nextPlayer,
            movableTokenIndices = emptyList(),
            winners = newWinners,
            statusBanner = if (newWinners.size >= activePlayersCount(state) - 1) {
                "🏆 Match Complete! Winner: ${newWinners.firstOrNull()?.displayName ?: movingColor.displayName}"
            } else reason,
            lastActionId = state.lastActionId + 1
        )
    }

    fun chooseSmartAiToken(state: GameMatchState): Int? {
        val candidates = state.movableTokenIndices
        if (candidates.isEmpty()) return null
        val dice = state.diceValue
        val color = state.currentTurn

        var bestIdx = candidates.first()
        var bestScore = -1000

        for (idx in candidates) {
            val t = state.tokens.first { it.color == color && it.index == idx }
            var score = 0
            val targetStep = if (t.isInYard) 0 else t.step + dice
            if (t.isInYard && dice == 6) score += 80
            if (targetStep == 56) score += 120
            if (targetStep in 51..55) score += 60

            if (targetStep in 0..50) {
                val gIdx = (color.startOffset + targetStep) % 52
                if (gIdx in LudoBoardGeometry.safeGlobalIndices) score += 45
                val canCapture = state.tokens.any {
                    it.color != color && it.globalTrackIndex() == gIdx && gIdx !in LudoBoardGeometry.safeGlobalIndices
                }
                if (canCapture) score += 150
            }
            score += targetStep
            if (score > bestScore) {
                bestScore = score
                bestIdx = idx
            }
        }
        return bestIdx
    }

    private fun activePlayersCount(state: GameMatchState): Int =
        state.seats.count { it.value != SeatType.OFF }

    private fun nextActivePlayer(state: GameMatchState, current: PlayerColor): PlayerColor {
        val order = PlayerColor.entries
        val startIdx = order.indexOf(current)
        for (offset in 1..4) {
            val candidate = order[(startIdx + offset) % 4]
            if (state.seats[candidate] != SeatType.OFF && candidate !in state.winners) {
                return candidate
            }
        }
        return current
    }
}
