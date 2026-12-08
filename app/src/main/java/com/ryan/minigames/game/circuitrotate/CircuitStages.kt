package com.ryan.minigames.game.circuitrotate

import kotlin.random.Random

enum class CircuitDifficulty(val label: String) {
    EASY("Mudah"),
    MEDIUM("Menengah"),
    HARD("Sulit")
}

data class CircuitStageDef(
    val stageNumber: Int,
    val size: Int,
    val difficulty: CircuitDifficulty,
    val scrambleRatio: Float,
    val defaultScrambleSeed: Int,
    val solution: IntArray
)

object CircuitStages {
    const val TOTAL_STAGES = 100

    private val dx = intArrayOf(0, 1, 0, -1)
    private val dy = intArrayOf(-1, 0, 1, 0)

    private val allStages: List<CircuitStageDef> by lazy {
        val seenSignatures = HashSet<String>(TOTAL_STAGES * 2)
        val result = ArrayList<CircuitStageDef>(TOTAL_STAGES)

        for (stage in 1..TOTAL_STAGES) {
            val posInBlock = ((stage - 1) % 10) + 1
            val (difficulty, size, ratio) = when {
                posInBlock == 10 -> Triple(
                    CircuitDifficulty.HARD,
                    if (stage >= 60) 8 else 7,
                    1.0f
                )
                posInBlock <= 3 -> Triple(
                    CircuitDifficulty.EASY,
                    5,
                    0.55f + (posInBlock - 1) * 0.10f
                )
                else -> Triple(
                    CircuitDifficulty.MEDIUM,
                    6,
                    0.65f + (posInBlock - 4) * 0.06f
                )
            }

            var treeSeed = stage * 7919 + size * 101
            var tree = generateSpanningTree(size, Random(treeSeed))
            var sig = "$size:${tree.joinToString(",")}"
            while (!seenSignatures.add(sig)) {
                treeSeed += 37
                tree = generateSpanningTree(size, Random(treeSeed))
                sig = "$size:${tree.joinToString(",")}"
            }

            result.add(
                CircuitStageDef(
                    stageNumber = stage,
                    size = size,
                    difficulty = difficulty,
                    scrambleRatio = ratio.coerceIn(0.5f, 1.0f),
                    defaultScrambleSeed = stage * 104729 + 17,
                    solution = tree
                )
            )
        }
        result
    }

    fun getStage(stageNumber: Int): CircuitStageDef {
        val idx = stageNumber.coerceIn(1, TOTAL_STAGES) - 1
        return allStages[idx]
    }

    fun isBossStage(stageNumber: Int): Boolean = stageNumber % 10 == 0

    fun pickRandomScrambleSeed(stageNumber: Int, excludeSeed: Int): Int {
        val def = getStage(stageNumber)
        val rng = Random(System.nanoTime() xor (stageNumber.toLong() * 41L) xor excludeSeed.toLong())
        var candidate = 100_000 + rng.nextInt(899_999)
        var tries = 0
        while ((candidate == excludeSeed || candidate == def.defaultScrambleSeed) && tries < 20) {
            candidate = 100_000 + rng.nextInt(899_999)
            tries++
        }
        return candidate
    }

    fun scrambleRotations(solution: IntArray, scrambleRatio: Float, seed: Int): IntArray {
        val rng = Random(seed)
        val out = solution.copyOf()
        var changedCount = 0
        for (i in out.indices) {
            val orig = out[i]
            // Skip 4-way cross (15) which is rotationally invariant
            if (orig == 15) continue
            if (rng.nextFloat() <= scrambleRatio) {
                val turns = 1 + rng.nextInt(3)
                var t = orig
                repeat(turns) { t = CircuitGame.rotate(t) }
                if (t != orig) {
                    out[i] = t
                    changedCount++
                }
            }
        }
        // Guarantee at least 2 tiles are rotated so the puzzle never starts already solved
        if (changedCount < 2) {
            for (i in out.indices) {
                if (out[i] != 15 && out[i] == solution[i]) {
                    out[i] = CircuitGame.rotate(out[i])
                    changedCount++
                    if (changedCount >= 2) break
                }
            }
        }
        return out
    }

    private fun generateSpanningTree(size: Int, random: Random): IntArray {
        val source = size * (size / 2) + size / 2
        val board = IntArray(size * size)
        val visited = BooleanArray(board.size)
        val frontier = mutableListOf<Pair<Int, Int>>()

        fun nearby(cell: Int, dir: Int): Int {
            val x = cell % size + dx[dir]
            val y = cell / size + dy[dir]
            return if (x in 0 until size && y in 0 until size) y * size + x else -1
        }

        fun visit(cell: Int) {
            visited[cell] = true
            for (dir in 0..3) {
                val other = nearby(cell, dir)
                if (other >= 0 && !visited[other]) frontier.add(cell to dir)
            }
        }

        visit(source)
        while (frontier.isNotEmpty()) {
            val (cell, dir) = frontier.removeAt(random.nextInt(frontier.size))
            val other = nearby(cell, dir)
            if (visited[other]) continue
            board[cell] = board[cell] or (1 shl dir)
            board[other] = board[other] or (1 shl ((dir + 2) % 4))
            visit(other)
        }
        return board
    }
}
