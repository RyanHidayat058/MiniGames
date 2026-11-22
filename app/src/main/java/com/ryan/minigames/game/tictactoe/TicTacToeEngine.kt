package com.ryan.minigames.game.tictactoe

class TicTacToeEngine {

    companion object {
        val WIN_COMBOS = arrayOf(
            intArrayOf(0, 1, 2),
            intArrayOf(3, 4, 5),
            intArrayOf(6, 7, 8),
            intArrayOf(0, 3, 6),
            intArrayOf(1, 4, 7),
            intArrayOf(2, 5, 8),
            intArrayOf(0, 4, 8),
            intArrayOf(2, 4, 6)
        )

        fun checkWinner(board: List<String>): String? {
            for (combo in WIN_COMBOS) {
                val a = board[combo[0]]
                val b = board[combo[1]]
                val c = board[combo[2]]
                if (a.isNotEmpty() && a == b && b == c) {
                    return a
                }
            }
            if (board.all { it.isNotEmpty() }) {
                return "DRAW"
            }
            return null
        }

        fun getBestBotMove(board: List<String>, botSymbol: String = "O"): Int {
            val humanSymbol = if (botSymbol == "X") "O" else "X"

            // 1. Check if Bot can win in this move
            for (i in 0 until 9) {
                if (board[i].isEmpty()) {
                    val temp = board.toMutableList()
                    temp[i] = botSymbol
                    if (checkWinner(temp) == botSymbol) {
                        return i
                    }
                }
            }

            // 2. Block Human from winning
            for (i in 0 until 9) {
                if (board[i].isEmpty()) {
                    val temp = board.toMutableList()
                    temp[i] = humanSymbol
                    if (checkWinner(temp) == humanSymbol) {
                        return i
                    }
                }
            }

            // 3. Take Center if available
            if (board[4].isEmpty()) return 4

            // 4. Take Corners
            val corners = listOf(0, 2, 6, 8).filter { board[it].isEmpty() }
            if (corners.isNotEmpty()) {
                return corners.random()
            }

            // 5. Take Sides
            val sides = listOf(1, 3, 5, 7).filter { board[it].isEmpty() }
            if (sides.isNotEmpty()) {
                return sides.random()
            }

            // Fallback
            return board.indexOfFirst { it.isEmpty() }
        }
    }
}

