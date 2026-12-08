package com.ryan.minigames.game.blockpuzzle

enum class TetrominoType(val colorHex: Int) {
    I(0xFF00E5FF.toInt()), // Electric Cyan
    O(0xFFFFD60A.toInt()), // Vibrant Gold Yellow
    T(0xFFB366FF.toInt()), // Neon Amethyst
    S(0xFF10E88A.toInt()), // Emerald Mint
    Z(0xFFFF4D6D.toInt()), // Crimson Coral
    J(0xFF3B82F6.toInt()), // Royal Cobalt
    L(0xFFFF8C00.toInt()); // Tangerine Orange

    companion object {
        fun random(): TetrominoType {
            return values().random()
        }
    }
}

data class Point(val x: Int, val y: Int)

class Tetromino(
    val type: TetrominoType,
    var rotation: Int = 0,
    var x: Int = 6, // Centered in 15 columns
    var y: Int = 0
) {
    fun getBlockCoordinates(rot: Int = rotation, posX: Int = x, posY: Int = y): List<Point> {
        val r = rot % 4
        val offsets: List<Pair<Int, Int>> = when (type) {
            TetrominoType.I -> when (r % 2) {
                0 -> listOf(0 to 1, 1 to 1, 2 to 1, 3 to 1)
                else -> listOf(2 to 0, 2 to 1, 2 to 2, 2 to 3)
            }
            TetrominoType.O -> listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)
            TetrominoType.T -> when (r) {
                0 -> listOf(1 to 0, 0 to 1, 1 to 1, 2 to 1)
                1 -> listOf(1 to 0, 1 to 1, 2 to 1, 1 to 2)
                2 -> listOf(0 to 1, 1 to 1, 2 to 1, 1 to 2)
                else -> listOf(1 to 0, 0 to 1, 1 to 1, 1 to 2)
            }
            TetrominoType.L -> when (r) {
                0 -> listOf(2 to 0, 0 to 1, 1 to 1, 2 to 1)
                1 -> listOf(1 to 0, 1 to 1, 1 to 2, 2 to 2)
                2 -> listOf(0 to 1, 1 to 1, 2 to 1, 0 to 2)
                else -> listOf(0 to 0, 1 to 0, 1 to 1, 1 to 2)
            }
            TetrominoType.J -> when (r) {
                0 -> listOf(0 to 0, 0 to 1, 1 to 1, 2 to 1)
                1 -> listOf(1 to 0, 2 to 0, 1 to 1, 1 to 2)
                2 -> listOf(0 to 1, 1 to 1, 2 to 1, 2 to 2)
                else -> listOf(1 to 0, 1 to 1, 0 to 2, 1 to 2)
            }
            TetrominoType.S -> when (r % 2) {
                0 -> listOf(1 to 0, 2 to 0, 0 to 1, 1 to 1)
                else -> listOf(1 to 0, 1 to 1, 2 to 1, 2 to 2)
            }
            TetrominoType.Z -> when (r % 2) {
                0 -> listOf(0 to 0, 1 to 0, 1 to 1, 2 to 1)
                else -> listOf(2 to 0, 1 to 1, 2 to 1, 1 to 2)
            }
        }
        return offsets.map { Point(posX + it.first, posY + it.second) }
    }
}
