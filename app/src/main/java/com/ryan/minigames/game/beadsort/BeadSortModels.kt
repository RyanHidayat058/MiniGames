package com.ryan.minigames.game.beadsort

object BeadColors {
    const val BLACK = 0xFF1E293B.toInt()
    const val WHITE = 0xFFF8FAFC.toInt()
    const val CREAM = 0xFFF5E6C8.toInt()
    const val PEACH = 0xFFFFBEAA.toInt()
    const val YELLOW = 0xFFFACC15.toInt()
    const val GOLD = 0xFFF59E0B.toInt()
    const val ORANGE = 0xFFF97316.toInt()
    const val RED = 0xFFEF4444.toInt()
    const val CRIMSON = 0xFFBE123C.toInt()
    const val PINK = 0xFFF472B6.toInt()
    const val PURPLE = 0xFF9333EA.toInt()
    const val INDIGO = 0xFF4F46E5.toInt()
    const val DARK_BLUE = 0xFF1E3A8A.toInt()
    const val BLUE = 0xFF0EA5E9.toInt()
    const val CYAN = 0xFF22D3EE.toInt()
    const val EMERALD = 0xFF10B981.toInt()
    const val LIME = 0xFF84CC16.toInt()
    const val BROWN = 0xFF92400E.toInt()
    const val TAN = 0xFFD97706.toInt()
    const val GRAY = 0xFF94A3B8.toInt()
    const val CHARCOAL = 0xFF475569.toInt()

    const val BRAND_CYAN = 0xFFB9E4E8.toInt()

    fun fromChar(ch: Char): Int = when (ch) {
        'K' -> BLACK
        'W' -> WHITE
        'C' -> CREAM
        'P' -> PEACH
        'Y' -> YELLOW
        'G' -> GOLD
        'O' -> ORANGE
        'R' -> RED
        'M' -> CRIMSON
        'S' -> PINK
        'V' -> PURPLE
        'I' -> INDIGO
        'D' -> DARK_BLUE
        'B' -> BLUE
        'T' -> CYAN
        'E' -> EMERALD
        'L' -> LIME
        'N' -> BROWN
        'U' -> TAN
        'A' -> GRAY
        'H' -> CHARCOAL
        else -> 0
    }
}

data class BeadCell(
    val row: Int,
    val col: Int,
    val targetColor: Int,
    var beadColor: Int?,
    var isLocked: Boolean = false
) {
    val isEmpty: Boolean
        get() = beadColor == null

    val isSolved: Boolean
        get() = isLocked && beadColor == targetColor

    val hasWrongBead: Boolean
        get() = beadColor != null && !isLocked && beadColor != targetColor

    fun copyCell(): BeadCell = BeadCell(
        row = row,
        col = col,
        targetColor = targetColor,
        beadColor = beadColor,
        isLocked = isLocked
    )
}

data class BeadTray(
    val index: Int,
    var color: Int = 0,
    var count: Int = 0
) {
    val isEmpty: Boolean get() = count <= 0
    val isFull: Boolean get() = count >= CAPACITY
    val remainingSpace: Int get() = (CAPACITY - count).coerceAtLeast(0)

    fun clear() {
        color = 0
        count = 0
    }

    companion object {
        const val CAPACITY = 9
    }
}

data class StageDefinition(
    val stageNumber: Int,
    val title: String,
    val gridWidth: Int,
    val gridHeight: Int,
    val cells: List<BeadCell>
)

sealed class BeadMoveResult {
    data class BoardToTray(
        val fromCells: List<Pair<Int, Int>>,
        val color: Int,
        val trayIndex: Int,
        val startTraySlot: Int
    ) : BeadMoveResult()

    data class BoardToBoard(
        val fromCells: List<Pair<Int, Int>>,
        val toCells: List<Pair<Int, Int>>,
        val color: Int
    ) : BeadMoveResult()

    data class TrayToBoard(
        val trayIndex: Int,
        val startTraySlot: Int,
        val toCells: List<Pair<Int, Int>>,
        val color: Int
    ) : BeadMoveResult()

    data class TrayTransfer(
        val fromTrayIndex: Int,
        val toTrayIndex: Int,
        val startFromSlot: Int,
        val startToSlot: Int,
        val movedCount: Int,
        val color: Int
    ) : BeadMoveResult()

    object SelectionChanged : BeadMoveResult()
    object Invalid : BeadMoveResult()
}
