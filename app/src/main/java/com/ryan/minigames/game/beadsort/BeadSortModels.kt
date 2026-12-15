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

class BeadTray {
    // Unified 18-slot tray (two 3x3 trays fused into 6x3), mixed colors allowed, auto-grouped by color!
    val slots: MutableList<Int> = mutableListOf()

    val count: Int get() = slots.size
    val isEmpty: Boolean get() = slots.isEmpty()
    val isFull: Boolean get() = slots.size >= CAPACITY
    val remainingSpace: Int get() = (CAPACITY - slots.size).coerceAtLeast(0)

    fun colorAt(slotIndex: Int): Int? = slots.getOrNull(slotIndex)

    fun countOfColor(color: Int): Int = slots.count { it == color }

    fun indicesOfColor(color: Int): List<Int> =
        slots.mapIndexedNotNull { idx, c -> if (c == color) idx else null }

    fun addBeadsAutoGroup(color: Int, addCount: Int): List<Int> {
        val actual = addCount.coerceAtMost(remainingSpace)
        if (actual <= 0) return emptyList()
        val lastSameIdx = slots.indexOfLast { it == color }
        val insertAt = if (lastSameIdx >= 0) lastSameIdx + 1 else slots.size
        val insertedIndices = ArrayList<Int>(actual)
        for (i in 0 until actual) {
            slots.add(insertAt + i, color)
            insertedIndices.add(insertAt + i)
        }
        return insertedIndices
    }

    fun removeBeadsOfColor(color: Int, removeCount: Int): List<Int> {
        val matching = indicesOfColor(color)
        val actual = removeCount.coerceAtMost(matching.size)
        if (actual <= 0) return emptyList()
        // Remove from the tail of this color's group so remaining beads shift smoothly
        val removedIndices = matching.takeLast(actual)
        for (idx in removedIndices.asReversed()) {
            slots.removeAt(idx)
        }
        return removedIndices
    }

    fun clear() {
        slots.clear()
    }

    companion object {
        const val CAPACITY = 18
        const val COLS = 6
        const val ROWS = 3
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
        val destSlots: List<Int>
    ) : BeadMoveResult()

    data class BoardToBoard(
        val fromCells: List<Pair<Int, Int>>,
        val toCells: List<Pair<Int, Int>>,
        val color: Int
    ) : BeadMoveResult()

    data class TrayToBoard(
        val fromSlots: List<Int>,
        val toCells: List<Pair<Int, Int>>,
        val color: Int
    ) : BeadMoveResult()

    object SelectionChanged : BeadMoveResult()
    object Invalid : BeadMoveResult()
}
