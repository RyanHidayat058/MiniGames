package com.ryan.minigames.game.blockpuzzle

enum class TetrominoType(val colorHex: Int) {
    I(0xFF38BDF8.toInt()), // Cyan
    O(0xFFFBBF24.toInt()), // Yellow
    T(0xFFA855F7.toInt()), // Purple
    S(0xFF34D399.toInt()), // Green
    Z(0xFFF87171.toInt()), // Red
    J(0xFF60A5FA.toInt()), // Blue
    L(0xFFFB923C.toInt()); // Orange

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
