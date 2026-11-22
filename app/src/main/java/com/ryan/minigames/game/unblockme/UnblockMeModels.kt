package com.ryan.minigames.game.unblockme

const val UNBLOCK_GRID_SIZE = 6
const val UNBLOCK_EXIT_ROW = 2

data class UnblockBlock(
    val id: Int,
    val row: Int,
    val col: Int,
    val length: Int,
    val isHorizontal: Boolean,
    val isTarget: Boolean = false,
    val colorIndex: Int = 0
) {
    val coordinate: Int get() = if (isHorizontal) col else row

    fun at(coordinate: Int): UnblockBlock =
        if (isHorizontal) copy(col = coordinate) else copy(row = coordinate)

    fun occupies(r: Int, c: Int): Boolean =
        if (isHorizontal) r == row && c in col until col + length
        else c == col && r in row until row + length
}

internal object UnblockMeRules {
    fun mask(block: UnblockBlock, coordinate: Int = block.coordinate): Long {
        val start = if (block.isHorizontal) block.row * UNBLOCK_GRID_SIZE + coordinate
            else coordinate * UNBLOCK_GRID_SIZE + block.col
        val stride = if (block.isHorizontal) 1 else UNBLOCK_GRID_SIZE
        var mask = 0L
        repeat(block.length) { mask = mask or (1L shl (start + it * stride)) }
        return mask
    }

    fun validRange(block: UnblockBlock, coordinate: Int, occupied: Long): IntRange {
        var first = coordinate
        var last = coordinate
        while (first > 0 && (mask(block, first - 1) and occupied) == 0L) first--
        while (last < UNBLOCK_GRID_SIZE - block.length &&
            (mask(block, last + 1) and occupied) == 0L
        ) last++
        return first..last
    }

    fun isAtExit(block: UnblockBlock, coordinate: Int = block.coordinate): Boolean =
        block.isTarget && block.isHorizontal && block.row == UNBLOCK_EXIT_ROW &&
            coordinate == UNBLOCK_GRID_SIZE - block.length

    fun isValid(blocks: List<UnblockBlock>): Boolean {
        if (blocks.count { it.isTarget } != 1 || blocks.map { it.id }.toSet().size != blocks.size) {
            return false
        }
        var occupied = 0L
        for (block in blocks) {
            if (block.length !in 2..3 ||
                block.row !in 0 until UNBLOCK_GRID_SIZE || block.col !in 0 until UNBLOCK_GRID_SIZE ||
                block.coordinate > UNBLOCK_GRID_SIZE - block.length ||
                (block.isTarget && (!block.isHorizontal || block.row != UNBLOCK_EXIT_ROW || block.length != 2))
            ) return false
            val area = mask(block)
            if ((area and occupied) != 0L) return false
            occupied = occupied or area
        }
        return true
    }

    // Bounded search for old saves that did not come from a reversible scramble.
    fun hasSolution(blocks: List<UnblockBlock>): Boolean {
        if (!isValid(blocks)) return false
        val target = blocks.indexOfFirst { it.isTarget }
        val masks = blocks.map { block ->
            LongArray(UNBLOCK_GRID_SIZE - block.length + 1) { mask(block, it) }
        }
        fun coordinate(state: Long, index: Int) = ((state ushr (3 * index)) and 7L).toInt()
        var initial = 0L
        blocks.forEachIndexed { index, block ->
            initial = initial or (block.coordinate.toLong() shl (3 * index))
        }
        val queue = ArrayDeque<Long>()
        val visited = HashSet<Long>()
        queue.add(initial)
        visited.add(initial)
        while (queue.isNotEmpty()) {
            val state = queue.removeFirst()
            if (isAtExit(blocks[target], coordinate(state, target))) return true
            var occupied = 0L
            for (i in blocks.indices) occupied = occupied or masks[i][coordinate(state, i)]
            for (i in blocks.indices) {
                val current = coordinate(state, i)
                val others = occupied xor masks[i][current]
                val shift = 3 * i
                for (next in validRange(blocks[i], current, others)) {
                    if (next == current) continue
                    if (i == target && isAtExit(blocks[i], next)) return true
                    val neighbor = (state and (7L shl shift).inv()) or (next.toLong() shl shift)
                    if (visited.size < 80_000 && visited.add(neighbor)) queue.add(neighbor)
                }
            }
        }
        return false
    }
}
