package com.ryan.minigames.game.unblockme

import kotlin.random.Random

internal class UnblockMeGenerator(private val random: Random = Random.Default) {

    fun generateForStage(stageNumber: Int): List<UnblockBlock> {
        val validStage = stageNumber.coerceIn(1, 100)
        val isBoss = validStage % 10 == 0
        val seeded = Random(0x554E424CL + validStage * 7919L)
        val tier = (validStage - 1) / 10 // 0..9
        val minPieces = (5 + tier / 2 + if (isBoss) 2 else 0).coerceIn(5, 11)
        val maxPieces = (minPieces + 3).coerceAtMost(13)
        val minScramble = (5 + tier + if (isBoss) 4 else 0).coerceIn(5, 18)
        val maxScramble = (minScramble + 4).coerceAtMost(24)

        var best: List<UnblockBlock>? = null
        for (attempt in 0 until 8) {
            val candidate = scrambleWith(seeded, minPieces, maxPieces, minScramble, maxScramble, isBoss)
            if (UnblockMeRules.isValid(candidate) && candidate.none { UnblockMeRules.isAtExit(it) }) {
                best = candidate
                break
            }
        }
        return best ?: scramble()
    }

    private fun scrambleWith(
        rng: Random,
        minPieces: Int,
        maxPieces: Int,
        minScramble: Int,
        maxScramble: Int,
        isBoss: Boolean
    ): List<UnblockBlock> {
        val target = UnblockBlock(0, UNBLOCK_EXIT_ROW, rng.nextInt(0, if (isBoss) 2 else 3), 2, true, true)
        val blocks = mutableListOf(target)
        var reserved = (target.col until UNBLOCK_GRID_SIZE).fold(0L) { used, col ->
            used or (1L shl (UNBLOCK_EXIT_ROW * UNBLOCK_GRID_SIZE + col))
        }
        val blockerColumns = (target.col + target.length until UNBLOCK_GRID_SIZE).shuffled(rng)
        val minBlockers = if (isBoss) 2 else 1
        val maxBlockers = minOf(3, blockerColumns.size).coerceAtLeast(minBlockers)
        val blockerCount = if (maxBlockers > minBlockers) rng.nextInt(minBlockers, maxBlockers + 1) else minBlockers
        repeat(blockerCount.coerceAtMost(blockerColumns.size)) { i ->
            val length = rng.nextInt(2, 4)
            val blocker = UnblockBlock(blocks.size, rng.nextInt(1, 3), blockerColumns[i], length, false)
            blocks.add(blocker)
            for (row in blocker.row..UNBLOCK_EXIT_ROW + 1) {
                reserved = reserved or UnblockMeRules.mask(blocker, row)
            }
        }

        val pieceCount = rng.nextInt(minPieces, maxPieces + 1)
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
        for (candidate in candidates.shuffled(rng)) {
            if (blocks.size >= pieceCount) break
            val area = UnblockMeRules.mask(candidate)
            if ((area and reserved) == 0L) {
                blocks.add(candidate.copy(id = blocks.size))
                reserved = reserved or area
            }
        }

        var lastBlocked = blocks.toList()
        var previousBlock = -1
        repeat(rng.nextInt(minScramble, maxScramble + 1)) {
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
            val (index, coord) = moves.randomOrNull(rng) ?: return lastBlocked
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
