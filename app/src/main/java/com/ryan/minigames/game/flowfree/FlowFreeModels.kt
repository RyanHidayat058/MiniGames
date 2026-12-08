package com.ryan.minigames.game.flowfree

import android.graphics.Color
import kotlin.math.abs
import kotlin.random.Random

enum class FlowDifficulty(val label: String) {
    EASY("Mudah"),
    MEDIUM("Menengah"),
    HARD("Sulit")
}

data class FlowCell(val row: Int, val col: Int)

data class FlowDot(val colorId: Int, val row: Int, val col: Int)

data class FlowLevel(
    val levelNumber: Int,
    val size: Int,
    val difficulty: FlowDifficulty,
    val dots: List<FlowDot>,
    val solutionPaths: Map<Int, List<FlowCell>>
)

object FlowColors {
    val PALETTE_LIGHT = intArrayOf(
        Color.parseColor("#EF4444"), // 0: Red
        Color.parseColor("#3B82F6"), // 1: Blue
        Color.parseColor("#EAB308"), // 2: Yellow
        Color.parseColor("#10B981"), // 3: Green
        Color.parseColor("#F97316"), // 4: Orange
        Color.parseColor("#8B5CF6"), // 5: Purple
        Color.parseColor("#06B6D4"), // 6: Cyan
        Color.parseColor("#EC4899")  // 7: Pink
    )
}

object FlowFreeLevels {
    const val TOTAL_STAGES = 100

    val ALL_LEVELS: List<FlowLevel> by lazy { generateAll100Stages() }

    fun getLevel(levelNumber: Int): FlowLevel {
        val idx = (levelNumber - 1).coerceIn(0, ALL_LEVELS.size - 1)
        return ALL_LEVELS[idx]
    }

    fun isBossStage(stageNumber: Int): Boolean = stageNumber % 10 == 0

    private fun generateAll100Stages(): List<FlowLevel> {
        val seenSignatures = HashSet<String>(TOTAL_STAGES * 2)
        val result = ArrayList<FlowLevel>(TOTAL_STAGES)

        for (stage in 1..TOTAL_STAGES) {
            val pos = ((stage - 1) % 10) + 1
            val (difficulty, size, colorCount) = when {
                pos == 10 -> Triple(
                    FlowDifficulty.HARD,
                    if (stage >= 60) 8 else 7,
                    if (stage >= 60) 8 else 7
                )
                pos <= 3 -> Triple(
                    FlowDifficulty.EASY,
                    5,
                    if (pos == 1) 4 else 5
                )
                pos <= 6 -> Triple(
                    FlowDifficulty.MEDIUM,
                    6,
                    if (pos == 4) 5 else 6
                )
                else -> Triple(
                    FlowDifficulty.MEDIUM,
                    7,
                    6
                )
            }

            var seed = stage * 13_337 + size * 97 + colorCount * 31
            var built: FlowLevel? = null
            while (built == null) {
                val candidate = buildFullBoardStage(stage, size, colorCount, difficulty, Random(seed))
                if (candidate != null) {
                    val sig = "$size:" + candidate.dots
                        .sortedWith(compareBy<FlowDot> { it.row }.thenBy { it.col })
                        .joinToString(";") { "${it.row},${it.col}" }
                    if (seenSignatures.add(sig)) {
                        built = candidate
                    }
                }
                seed += 73
            }
            result.add(built)
        }
        return result
    }

    /**
     * Generates a 100% full-board solvable Flow Free puzzle by creating a randomized
     * Hamiltonian path via backbite moves and splitting it into K non-trivial segments
     * where every cell in the N x N grid is covered and no two same-color endpoints touch.
     */
    private fun buildFullBoardStage(
        stageNumber: Int,
        size: Int,
        colorCount: Int,
        difficulty: FlowDifficulty,
        rng: Random
    ): FlowLevel? {
        val total = size * size
        val path = ArrayList<FlowCell>(total)

        // Start with serpentine Hamiltonian path
        val transpose = rng.nextBoolean()
        val flipRow = rng.nextBoolean()
        val flipCol = rng.nextBoolean()
        for (r0 in 0 until size) {
            val r = if (flipRow) size - 1 - r0 else r0
            val cols = if (r0 % 2 == 0) (0 until size) else (size - 1 downTo 0)
            for (c0 in cols) {
                val c = if (flipCol) size - 1 - c0 else c0
                path.add(if (transpose) FlowCell(c, r) else FlowCell(r, c))
            }
        }

        // Apply backbite moves to wind the Hamiltonian path organically across the grid
        val dirs = arrayOf(-1 to 0, 1 to 0, 0 to -1, 0 to 1)
        val iterations = size * size * 10
        for (step in 0 until iterations) {
            val fromEnd = rng.nextBoolean()
            val endCell = if (fromEnd) path[total - 1] else path[0]
            val dOrder = dirs.indices.toMutableList().apply { shuffle(rng) }
            for (di in dOrder) {
                val nr = endCell.row + dirs[di].first
                val nc = endCell.col + dirs[di].second
                if (nr !in 0 until size || nc !in 0 until size) continue
                val nbIdx = path.indexOfFirst { it.row == nr && it.col == nc }
                if (fromEnd) {
                    if (nbIdx in 0 until total - 2) {
                        reverseSublist(path, nbIdx + 1, total - 1)
                        break
                    }
                } else {
                    if (nbIdx in 2 until total) {
                        reverseSublist(path, 0, nbIdx - 1)
                        break
                    }
                }
            }
        }

        // Try splitting the Hamiltonian path into `colorCount` segments of length >= 3
        // with non-adjacent endpoints so every pipe requires real routing
        val minLen = 3
        for (attempt in 0 until 40) {
            val lengths = IntArray(colorCount) { minLen }
            var rem = total - colorCount * minLen
            if (rem < 0) return null
            while (rem > 0) {
                val idx = rng.nextInt(colorCount)
                lengths[idx]++
                rem--
            }

            var cursor = 0
            var valid = true
            val solMap = LinkedHashMap<Int, List<FlowCell>>(colorCount)
            val dots = ArrayList<FlowDot>(colorCount * 2)

            for (cId in 0 until colorCount) {
                val len = lengths[cId]
                val seg = path.subList(cursor, cursor + len).toList()
                cursor += len
                val first = seg.first()
                val last = seg.last()
                val dist = abs(first.row - last.row) + abs(first.col - last.col)
                if (dist < 2) {
                    valid = false
                    break
                }
                solMap[cId] = seg
                dots.add(FlowDot(cId, first.row, first.col))
                dots.add(FlowDot(cId, last.row, last.col))
            }

            if (valid) {
                return FlowLevel(
                    levelNumber = stageNumber,
                    size = size,
                    difficulty = difficulty,
                    dots = dots,
                    solutionPaths = solMap
                )
            }
        }
        return null
    }

    private fun reverseSublist(list: MutableList<FlowCell>, from: Int, to: Int) {
        var l = from
        var r = to
        while (l < r) {
            val tmp = list[l]
            list[l] = list[r]
            list[r] = tmp
            l++
            r--
        }
    }
}
