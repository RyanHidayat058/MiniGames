package com.ryan.minigames.game.blockblast

data class BlockBlastPiece(
    val id: String,
    val matrix: Array<IntArray>,
    val color: Int
) {
    val height: Int = matrix.size
    val width: Int = if (matrix.isNotEmpty()) matrix[0].size else 0
    val blockCount: Int = matrix.sumOf { row -> row.count { it == 1 } }

    companion object {
        // Neobrutalism Vibrant Palette (ARGB Ints for cross-platform pure JVM compatibility)
        const val COLOR_CYAN = 0xFF06B6D4.toInt()
        const val COLOR_ROSE = 0xFFF43F5E.toInt()
        const val COLOR_YELLOW = 0xFFEAB308.toInt()
        const val COLOR_EMERALD = 0xFF10B981.toInt()
        const val COLOR_PURPLE = 0xFF8B5CF6.toInt()
        const val COLOR_ORANGE = 0xFFF97316.toInt()
        const val COLOR_BLUE = 0xFF3B82F6.toInt()
        const val COLOR_PINK = 0xFFEC4899.toInt()

        val ALL_TEMPLATES: List<BlockBlastPiece> by lazy {
            listOf(
                // 1x1 dot
                BlockBlastPiece("dot", arrayOf(intArrayOf(1)), COLOR_YELLOW),

                // 2x1 & 1x2
                BlockBlastPiece("h2", arrayOf(intArrayOf(1, 1)), COLOR_CYAN),
                BlockBlastPiece("v2", arrayOf(intArrayOf(1), intArrayOf(1)), COLOR_CYAN),

                // 3x1 & 1x3
                BlockBlastPiece("h3", arrayOf(intArrayOf(1, 1, 1)), COLOR_EMERALD),
                BlockBlastPiece("v3", arrayOf(intArrayOf(1), intArrayOf(1), intArrayOf(1)), COLOR_EMERALD),

                // 4x1 & 1x4
                BlockBlastPiece("h4", arrayOf(intArrayOf(1, 1, 1, 1)), COLOR_BLUE),
                BlockBlastPiece("v4", arrayOf(intArrayOf(1), intArrayOf(1), intArrayOf(1), intArrayOf(1)), COLOR_BLUE),

                // 5x1 & 1x5
                BlockBlastPiece("h5", arrayOf(intArrayOf(1, 1, 1, 1, 1)), COLOR_ROSE),
                BlockBlastPiece("v5", arrayOf(intArrayOf(1), intArrayOf(1), intArrayOf(1), intArrayOf(1), intArrayOf(1)), COLOR_ROSE),

                // 2x2 Square
                BlockBlastPiece("sq2", arrayOf(intArrayOf(1, 1), intArrayOf(1, 1)), COLOR_ORANGE),

                // 3x3 Big Square
                BlockBlastPiece("sq3", arrayOf(intArrayOf(1, 1, 1), intArrayOf(1, 1, 1), intArrayOf(1, 1, 1)), COLOR_ROSE),

                // 2x2 Mini Corners
                BlockBlastPiece("c2_1", arrayOf(intArrayOf(1, 1), intArrayOf(1, 0)), COLOR_PURPLE),
                BlockBlastPiece("c2_2", arrayOf(intArrayOf(1, 1), intArrayOf(0, 1)), COLOR_PURPLE),
                BlockBlastPiece("c2_3", arrayOf(intArrayOf(1, 0), intArrayOf(1, 1)), COLOR_PURPLE),
                BlockBlastPiece("c2_4", arrayOf(intArrayOf(0, 1), intArrayOf(1, 1)), COLOR_PURPLE),

                // 3x2 L-Shapes
                BlockBlastPiece("l_1", arrayOf(intArrayOf(1, 0), intArrayOf(1, 0), intArrayOf(1, 1)), COLOR_PINK),
                BlockBlastPiece("l_2", arrayOf(intArrayOf(0, 1), intArrayOf(0, 1), intArrayOf(1, 1)), COLOR_PINK),
                BlockBlastPiece("l_3", arrayOf(intArrayOf(1, 1, 1), intArrayOf(1, 0, 0)), COLOR_PINK),
                BlockBlastPiece("l_4", arrayOf(intArrayOf(1, 1, 1), intArrayOf(0, 0, 1)), COLOR_PINK),

                // T-Shapes
                BlockBlastPiece("t_1", arrayOf(intArrayOf(1, 1, 1), intArrayOf(0, 1, 0)), COLOR_YELLOW),
                BlockBlastPiece("t_2", arrayOf(intArrayOf(0, 1, 0), intArrayOf(1, 1, 1)), COLOR_YELLOW),
                BlockBlastPiece("t_3", arrayOf(intArrayOf(1, 0), intArrayOf(1, 1), intArrayOf(1, 0)), COLOR_YELLOW),
                BlockBlastPiece("t_4", arrayOf(intArrayOf(0, 1), intArrayOf(1, 1), intArrayOf(0, 1)), COLOR_YELLOW),

                // 3x3 Large Corners
                BlockBlastPiece("c3_1", arrayOf(intArrayOf(1, 1, 1), intArrayOf(1, 0, 0), intArrayOf(1, 0, 0)), COLOR_EMERALD),
                BlockBlastPiece("c3_2", arrayOf(intArrayOf(1, 1, 1), intArrayOf(0, 0, 1), intArrayOf(0, 0, 1)), COLOR_EMERALD),
                BlockBlastPiece("c3_3", arrayOf(intArrayOf(1, 0, 0), intArrayOf(1, 0, 0), intArrayOf(1, 1, 1)), COLOR_EMERALD),
                BlockBlastPiece("c3_4", arrayOf(intArrayOf(0, 0, 1), intArrayOf(0, 0, 1), intArrayOf(1, 1, 1)), COLOR_EMERALD)
            )
        }

        val SMALL_TEMPLATES: List<BlockBlastPiece> by lazy {
            ALL_TEMPLATES.filter { it.blockCount <= 3 }
        }

        val MEDIUM_TEMPLATES: List<BlockBlastPiece> by lazy {
            ALL_TEMPLATES.filter { it.blockCount in 4..5 && it.height < 4 && it.width < 4 }
        }

        val LARGE_TEMPLATES: List<BlockBlastPiece> by lazy {
            ALL_TEMPLATES.filter { it.blockCount > 5 || it.height >= 4 || it.width >= 4 }
        }

        fun randomPiece(): BlockBlastPiece {
            return ALL_TEMPLATES.random()
        }
    }
}
