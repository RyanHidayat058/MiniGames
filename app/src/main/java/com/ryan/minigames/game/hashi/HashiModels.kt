package com.ryan.minigames.game.hashi

enum class HashiDifficulty(val displayName: String, val subtitle: String) {
    EASY("Mudah", "Grid 5x5 - 6x6 • 4 - 6 Pulau"),
    MEDIUM("Sedang", "Grid 7x7 - 9x8 • 7 - 12 Pulau"),
    HARD("Sulit", "Grid 9x9 - 10x10 • 10 - 15 Pulau"),
    EXTREME("Extreme", "Grid Portrait • 16 - 30 Pulau")
}

data class HashiIsland(
    val id: Int,
    val row: Int,
    val col: Int,
    val requiredBridges: Int
)

data class HashiBridge(
    val island1Id: Int,
    val island2Id: Int,
    val count: Int // 1 or 2
)

data class HashiLevel(
    val levelNumber: Int,
    val rows: Int,
    val cols: Int,
    val islands: List<HashiIsland>
)

object HashiLevels {

    val EASY_LEVELS: List<HashiLevel> = listOf(
        // Easy 1: 5x5, 4 islands
        HashiLevel(
            levelNumber = 1,
            rows = 5,
            cols = 5,
            islands = listOf(
                HashiIsland(0, 2, 0, 2),
                HashiIsland(1, 1, 1, 3),
                HashiIsland(2, 1, 4, 2),
                HashiIsland(3, 2, 1, 3)
            )
        ),
        // Easy 2: 5x5, 4 islands
        HashiLevel(
            levelNumber = 2,
            rows = 5,
            cols = 5,
            islands = listOf(
                HashiIsland(0, 0, 0, 2),
                HashiIsland(1, 4, 0, 3),
                HashiIsland(2, 4, 2, 2),
                HashiIsland(3, 4, 3, 1)
            )
        ),
        // Easy 3: 5x5, 5 islands
        HashiLevel(
            levelNumber = 3,
            rows = 5,
            cols = 5,
            islands = listOf(
                HashiIsland(0, 1, 0, 3),
                HashiIsland(1, 1, 4, 1),
                HashiIsland(2, 3, 0, 3),
                HashiIsland(3, 3, 3, 3),
                HashiIsland(4, 4, 3, 2)
            )
        ),
        // Easy 4: 6x6, 5 islands
        HashiLevel(
            levelNumber = 4,
            rows = 6,
            cols = 6,
            islands = listOf(
                HashiIsland(0, 0, 4, 2),
                HashiIsland(1, 1, 1, 2),
                HashiIsland(2, 1, 3, 3),
                HashiIsland(3, 3, 3, 3),
                HashiIsland(4, 3, 4, 4)
            )
        ),
        // Easy 5: 6x6, 6 islands
        HashiLevel(
            levelNumber = 5,
            rows = 6,
            cols = 6,
            islands = listOf(
                HashiIsland(0, 5, 0, 1),
                HashiIsland(1, 2, 2, 4),
                HashiIsland(2, 5, 2, 4),
                HashiIsland(3, 5, 3, 2),
                HashiIsland(4, 4, 2, 3),
                HashiIsland(5, 1, 2, 2)
            )
        ),
        // Easy 6: 6x6, 6 islands
        HashiLevel(
            levelNumber = 6,
            rows = 6,
            cols = 6,
            islands = listOf(
                HashiIsland(0, 1, 0, 4),
                HashiIsland(1, 1, 1, 3),
                HashiIsland(2, 1, 2, 3),
                HashiIsland(3, 1, 5, 2),
                HashiIsland(4, 2, 0, 4),
                HashiIsland(5, 3, 0, 2)
            )
        )
    )

    val MEDIUM_LEVELS: List<HashiLevel> = listOf(
        // Medium 1: 7x7, 7 islands
        HashiLevel(
            levelNumber = 1,
            rows = 7,
            cols = 7,
            islands = listOf(
                HashiIsland(0, 5, 5, 1),
                HashiIsland(1, 2, 3, 2),
                HashiIsland(2, 3, 5, 3),
                HashiIsland(3, 2, 2, 3),
                HashiIsland(4, 3, 3, 3),
                HashiIsland(5, 0, 2, 1),
                HashiIsland(6, 2, 0, 1)
            )
        ),
        // Medium 2: 7x7, 8 islands
        HashiLevel(
            levelNumber = 2,
            rows = 7,
            cols = 7,
            islands = listOf(
                HashiIsland(0, 3, 1, 5),
                HashiIsland(1, 2, 4, 2),
                HashiIsland(2, 3, 5, 1),
                HashiIsland(3, 1, 4, 1),
                HashiIsland(4, 3, 4, 4),
                HashiIsland(5, 6, 5, 2),
                HashiIsland(6, 6, 1, 3),
                HashiIsland(7, 3, 0, 2)
            )
        ),
        // Medium 3: 8x8, 10 islands
        HashiLevel(
            levelNumber = 3,
            rows = 8,
            cols = 8,
            islands = listOf(
                HashiIsland(0, 3, 3, 4),
                HashiIsland(1, 7, 6, 2),
                HashiIsland(2, 5, 6, 2),
                HashiIsland(3, 2, 0, 2),
                HashiIsland(4, 1, 3, 1),
                HashiIsland(5, 2, 3, 3),
                HashiIsland(6, 2, 2, 3),
                HashiIsland(7, 7, 3, 3),
                HashiIsland(8, 7, 5, 2),
                HashiIsland(9, 3, 6, 2)
            )
        ),
        // Medium 4: 8x8, 10 islands
        HashiLevel(
            levelNumber = 4,
            rows = 8,
            cols = 8,
            islands = listOf(
                HashiIsland(0, 4, 4, 4),
                HashiIsland(1, 7, 4, 1),
                HashiIsland(2, 0, 1, 3),
                HashiIsland(3, 1, 2, 1),
                HashiIsland(4, 0, 4, 3),
                HashiIsland(5, 3, 4, 3),
                HashiIsland(6, 6, 4, 2),
                HashiIsland(7, 4, 2, 5),
                HashiIsland(8, 4, 1, 3),
                HashiIsland(9, 3, 5, 1)
            )
        ),
        // Medium 5: 8x8, 11 islands
        HashiLevel(
            levelNumber = 5,
            rows = 8,
            cols = 8,
            islands = listOf(
                HashiIsland(0, 7, 4, 3),
                HashiIsland(1, 5, 5, 1),
                HashiIsland(2, 1, 2, 2),
                HashiIsland(3, 3, 4, 4),
                HashiIsland(4, 2, 7, 3),
                HashiIsland(5, 5, 7, 5),
                HashiIsland(6, 7, 3, 1),
                HashiIsland(7, 1, 4, 5),
                HashiIsland(8, 6, 7, 2),
                HashiIsland(9, 1, 7, 2),
                HashiIsland(10, 4, 7, 4)
            )
        ),
        // Medium 6: 9x9, 12 islands
        HashiLevel(
            levelNumber = 6,
            rows = 9,
            cols = 9,
            islands = listOf(
                HashiIsland(0, 4, 0, 2),
                HashiIsland(1, 7, 7, 2),
                HashiIsland(2, 1, 5, 4),
                HashiIsland(3, 4, 3, 4),
                HashiIsland(4, 0, 0, 3),
                HashiIsland(5, 0, 6, 2),
                HashiIsland(6, 1, 7, 2),
                HashiIsland(7, 7, 6, 1),
                HashiIsland(8, 5, 3, 2),
                HashiIsland(9, 1, 3, 2),
                HashiIsland(10, 8, 5, 1),
                HashiIsland(11, 3, 5, 3)
            )
        )
    )

    val HARD_LEVELS: List<HashiLevel> = listOf(
        // Hard 1: 9x9, 10 islands
        HashiLevel(
            levelNumber = 1,
            rows = 9,
            cols = 9,
            islands = listOf(
                HashiIsland(0, 0, 8, 2),
                HashiIsland(1, 1, 1, 2),
                HashiIsland(2, 3, 2, 1),
                HashiIsland(3, 7, 2, 3),
                HashiIsland(4, 7, 5, 3),
                HashiIsland(5, 7, 7, 2),
                HashiIsland(6, 8, 1, 3),
                HashiIsland(7, 8, 2, 4),
                HashiIsland(8, 8, 6, 3),
                HashiIsland(9, 8, 8, 3)
            )
        ),
        // Hard 2: 9x9, 11 islands
        HashiLevel(
            levelNumber = 2,
            rows = 9,
            cols = 9,
            islands = listOf(
                HashiIsland(0, 0, 0, 2),
                HashiIsland(1, 0, 1, 5),
                HashiIsland(2, 0, 6, 5),
                HashiIsland(3, 0, 7, 2),
                HashiIsland(4, 3, 0, 3),
                HashiIsland(5, 4, 1, 2),
                HashiIsland(6, 4, 6, 1),
                HashiIsland(7, 6, 0, 4),
                HashiIsland(8, 6, 5, 1),
                HashiIsland(9, 8, 0, 2),
                HashiIsland(10, 8, 2, 1)
            )
        ),
        // Hard 3: 9x9, 12 islands
        HashiLevel(
            levelNumber = 3,
            rows = 9,
            cols = 9,
            islands = listOf(
                HashiIsland(0, 0, 0, 2),
                HashiIsland(1, 0, 3, 1),
                HashiIsland(2, 1, 0, 5),
                HashiIsland(3, 1, 8, 2),
                HashiIsland(4, 3, 3, 3),
                HashiIsland(5, 3, 6, 1),
                HashiIsland(6, 4, 0, 4),
                HashiIsland(7, 4, 3, 5),
                HashiIsland(8, 5, 3, 2),
                HashiIsland(9, 5, 7, 3),
                HashiIsland(10, 7, 0, 1),
                HashiIsland(11, 7, 7, 3)
            )
        ),
        // Hard 4: 10x10, 12 islands
        HashiLevel(
            levelNumber = 4,
            rows = 10,
            cols = 10,
            islands = listOf(
                HashiIsland(0, 1, 8, 2),
                HashiIsland(1, 2, 2, 2),
                HashiIsland(2, 2, 3, 4),
                HashiIsland(3, 2, 8, 3),
                HashiIsland(4, 4, 9, 1),
                HashiIsland(5, 6, 4, 3),
                HashiIsland(6, 6, 9, 3),
                HashiIsland(7, 8, 4, 2),
                HashiIsland(8, 8, 8, 2),
                HashiIsland(9, 9, 3, 2),
                HashiIsland(10, 9, 5, 2),
                HashiIsland(11, 9, 8, 2)
            )
        ),
        // Hard 5: 10x10, 13 islands
        HashiLevel(
            levelNumber = 5,
            rows = 10,
            cols = 10,
            islands = listOf(
                HashiIsland(0, 3, 0, 2),
                HashiIsland(1, 3, 1, 3),
                HashiIsland(2, 3, 4, 3),
                HashiIsland(3, 3, 6, 3),
                HashiIsland(4, 5, 0, 2),
                HashiIsland(5, 5, 1, 5),
                HashiIsland(6, 5, 2, 4),
                HashiIsland(7, 6, 2, 2),
                HashiIsland(8, 6, 8, 1),
                HashiIsland(9, 9, 1, 2),
                HashiIsland(10, 9, 5, 1),
                HashiIsland(11, 9, 6, 4),
                HashiIsland(12, 9, 8, 2)
            )
        ),
        // Hard 6: 10x10, 14 islands
        HashiLevel(
            levelNumber = 6,
            rows = 10,
            cols = 10,
            islands = listOf(
                HashiIsland(0, 2, 5, 1),
                HashiIsland(1, 2, 6, 3),
                HashiIsland(2, 3, 6, 4),
                HashiIsland(3, 5, 4, 1),
                HashiIsland(4, 5, 9, 2),
                HashiIsland(5, 7, 0, 1),
                HashiIsland(6, 7, 4, 3),
                HashiIsland(7, 8, 2, 2),
                HashiIsland(8, 8, 4, 4),
                HashiIsland(9, 8, 5, 3),
                HashiIsland(10, 8, 6, 7),
                HashiIsland(11, 8, 8, 3),
                HashiIsland(12, 8, 9, 3),
                HashiIsland(13, 9, 6, 1)
            )
        ),
        // Hard 7: 10x10, 15 islands
        HashiLevel(
            levelNumber = 7,
            rows = 10,
            cols = 10,
            islands = listOf(
                HashiIsland(0, 0, 0, 1),
                HashiIsland(1, 0, 1, 5),
                HashiIsland(2, 0, 8, 4),
                HashiIsland(3, 1, 2, 2),
                HashiIsland(4, 1, 8, 5),
                HashiIsland(5, 4, 6, 1),
                HashiIsland(6, 4, 7, 2),
                HashiIsland(7, 5, 1, 4),
                HashiIsland(8, 5, 2, 5),
                HashiIsland(9, 5, 7, 5),
                HashiIsland(10, 6, 5, 4),
                HashiIsland(11, 6, 7, 6),
                HashiIsland(12, 7, 7, 4),
                HashiIsland(13, 7, 8, 4),
                HashiIsland(14, 8, 5, 2)
            )
        )
    )

    fun getPool(diff: HashiDifficulty): List<HashiLevel> = when (diff) {
        HashiDifficulty.EASY -> EASY_LEVELS
        HashiDifficulty.MEDIUM -> MEDIUM_LEVELS
        HashiDifficulty.HARD, HashiDifficulty.EXTREME -> HARD_LEVELS
    }

    fun getPuzzle(diff: HashiDifficulty, index: Int = -1, excludeIndex: Int = -1): Pair<Int, HashiLevel> {
        val pool = getPool(diff)
        if (index in pool.indices) {
            return Pair(index, pool[index])
        }
        val candidates = pool.indices.filter { it != excludeIndex }
        val chosen = if (candidates.isNotEmpty()) candidates.random() else pool.indices.random()
        return Pair(chosen, pool[chosen])
    }
}
