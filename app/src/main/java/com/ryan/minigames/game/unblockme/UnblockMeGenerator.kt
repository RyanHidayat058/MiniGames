package com.ryan.minigames.game.unblockme

import kotlin.random.Random

internal class UnblockMeGenerator(private val random: Random = Random.Default) {

    fun generate(previous: List<UnblockBlock> = emptyList()): List<UnblockBlock> {
        var blocks: List<UnblockBlock>
        do {
            blocks = scramble()
        } while (blocks.signature() == previous.signature())
        return blocks
    }

    private fun scramble(): List<UnblockBlock> {
        val target = UnblockBlock(0, UNBLOCK_EXIT_ROW, random.nextInt(0, 3), 2, true, true)
        val blocks = mutableListOf(target)
        // Keep the path used to reverse the first moves free of the filler pieces.
        var reserved = (target.col until UNBLOCK_GRID_SIZE).fold(0L) { used, col ->
            used or (1L shl (UNBLOCK_EXIT_ROW * UNBLOCK_GRID_SIZE + col))
        }
        val blockerColumns = (target.col + target.length until UNBLOCK_GRID_SIZE).shuffled(random)
        repeat(random.nextInt(1, minOf(3, blockerColumns.size) + 1)) { i ->
            val length = random.nextInt(2, 4)
            val blocker = UnblockBlock(blocks.size, random.nextInt(1, 3), blockerColumns[i], length, false)
            blocks.add(blocker)
            for (row in blocker.row..UNBLOCK_EXIT_ROW + 1) {
                reserved = reserved or UnblockMeRules.mask(blocker, row)
            }
        }

        val pieceCount = random.nextInt(6, 13)
        val candidates = buildList {
            for (horizontal in listOf(true, false)) {
                for (length in 2..3) {
                    for (lane in 0 until UNBLOCK_GRID_SIZE) {
                        for (coord in 0..UNBLOCK_GRID_SIZE - length) {
                            val row = if (horizontal) lane else coord
                            val col = if (horizontal) coord else lane
                            add(UnblockBlock(-1, row, col, length, horizontal))
                        }
                    }
                }
            }
        }
        for (candidate in candidates.shuffled(random)) {
            if (blocks.size >= pieceCount) break
            val area = UnblockMeRules.mask(candidate)
            if ((area and reserved) == 0L) {
                blocks.add(candidate.copy(id = blocks.size))
                reserved = reserved or area
            }
        }

        var lastBlocked = blocks.toList()
        var previousBlock = -1
        repeat(random.nextInt(5, 13)) {
            val areas = blocks.map { UnblockMeRules.mask(it) }
            val occupied = areas.fold(0L) { used, area -> used or area }
            val moves = buildList {
                for ((i, block) in blocks.withIndex()) {
                    if (i == previousBlock) continue
                    val range = UnblockMeRules.validRange(block, block.coordinate, occupied xor areas[i])
                    for (next in range) {
                        if (next != block.coordinate && !UnblockMeRules.isAtExit(block, next)) {
                            add(i to next)
                        }
                    }
                }
            }
            val (index, coord) = moves.randomOrNull(random) ?: return lastBlocked
            blocks[index] = blocks[index].at(coord)
            previousBlock = index
            val currentTarget = blocks.first()
            val others = blocks.drop(1).fold(0L) { used, block -> used or UnblockMeRules.mask(block) }
            if (UnblockMeRules.validRange(currentTarget, currentTarget.coordinate, others).last <
                UNBLOCK_GRID_SIZE - currentTarget.length
            ) lastBlocked = blocks.toList()
        }
        return lastBlocked
    }

    private fun List<UnblockBlock>.signature(): Set<UnblockBlock> =
        map { it.copy(id = 0, colorIndex = 0) }.toSet()
}
