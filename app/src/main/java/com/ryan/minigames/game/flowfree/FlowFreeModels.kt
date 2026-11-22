package com.ryan.minigames.game.flowfree

import android.graphics.Color

data class FlowCell(val row: Int, val col: Int)

data class FlowDot(val colorId: Int, val row: Int, val col: Int)

data class FlowLevel(
    val levelNumber: Int,
    val size: Int,
    val dots: List<FlowDot>
)

object FlowColors {
    val PALETTE_LIGHT = intArrayOf(
        Color.parseColor("#EF4444"), // 0: Red
        Color.parseColor("#3B82F6"), // 1: Blue
        Color.parseColor("#EAB308"), // 2: Yellow
        Color.parseColor("#10B981"), // 3: Green
        Color.parseColor("#F97316"), // 4: Orange
        Color.parseColor("#8B5CF6"), // 5: Purple
        Color.parseColor("#06B6D4")  // 6: Cyan
    )
}

object FlowFreeLevels {
    val ALL_LEVELS: List<FlowLevel> = listOf(
        // Level 1: 5x5 (3 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 1,
            size = 5,
            dots = listOf(
                FlowDot(0, 3, 3), FlowDot(0, 1, 4), // Red
                FlowDot(1, 4, 1), FlowDot(1, 0, 4), // Blue
                FlowDot(2, 4, 2), FlowDot(2, 2, 2)  // Yellow
            )
        ),
        // Level 2: 5x5 (4 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 2,
            size = 5,
            dots = listOf(
                FlowDot(0, 0, 1), FlowDot(0, 2, 4), // Red
                FlowDot(1, 1, 3), FlowDot(1, 0, 0), // Blue
                FlowDot(2, 3, 1), FlowDot(2, 4, 3), // Yellow
                FlowDot(3, 4, 4), FlowDot(3, 3, 4)  // Green
            )
        ),
        // Level 3: 5x5 (5 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 3,
            size = 5,
            dots = listOf(
                FlowDot(0, 0, 1), FlowDot(0, 4, 2), // Red
                FlowDot(1, 2, 0), FlowDot(1, 4, 0), // Blue
                FlowDot(2, 2, 3), FlowDot(2, 4, 3), // Yellow
                FlowDot(3, 0, 2), FlowDot(3, 1, 2), // Green
                FlowDot(4, 2, 2), FlowDot(4, 3, 3)  // Orange
            )
        ),
        // Level 4: 6x6 (5 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 4,
            size = 6,
            dots = listOf(
                FlowDot(0, 5, 1), FlowDot(0, 0, 1), // Red
                FlowDot(1, 1, 4), FlowDot(1, 5, 5), // Blue
                FlowDot(2, 4, 5), FlowDot(2, 1, 5), // Yellow
                FlowDot(3, 5, 0), FlowDot(3, 0, 0), // Green
                FlowDot(4, 0, 5), FlowDot(4, 1, 3)  // Orange
            )
        ),
        // Level 5: 6x6 (6 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 5,
            size = 6,
            dots = listOf(
                FlowDot(0, 5, 5), FlowDot(0, 4, 0), // Red
                FlowDot(1, 4, 3), FlowDot(1, 2, 1), // Blue
                FlowDot(2, 1, 5), FlowDot(2, 0, 3), // Yellow
                FlowDot(3, 1, 4), FlowDot(3, 0, 2), // Green
                FlowDot(4, 3, 0), FlowDot(4, 0, 0), // Orange
                FlowDot(5, 2, 5), FlowDot(5, 3, 3)  // Purple
            )
        ),
        // Level 6: 7x7 (6 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 6,
            size = 7,
            dots = listOf(
                FlowDot(0, 4, 4), FlowDot(0, 0, 5), // Red
                FlowDot(1, 2, 1), FlowDot(1, 2, 0), // Blue
                FlowDot(2, 6, 4), FlowDot(2, 5, 4), // Yellow
                FlowDot(3, 0, 2), FlowDot(3, 1, 3), // Green
                FlowDot(4, 6, 0), FlowDot(4, 6, 3), // Orange
                FlowDot(5, 4, 1), FlowDot(5, 4, 2)  // Purple
            )
        ),
        // Level 7: 7x7 (7 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 7,
            size = 7,
            dots = listOf(
                FlowDot(0, 5, 5), FlowDot(0, 6, 5), // Red
                FlowDot(1, 1, 1), FlowDot(1, 0, 4), // Blue
                FlowDot(2, 4, 6), FlowDot(2, 2, 4), // Yellow
                FlowDot(3, 5, 4), FlowDot(3, 5, 3), // Green
                FlowDot(4, 2, 3), FlowDot(4, 6, 1), // Orange
                FlowDot(5, 0, 5), FlowDot(5, 1, 6), // Purple
                FlowDot(6, 2, 2), FlowDot(6, 1, 3)  // Cyan
            )
        ),
        // Level 8: 8x8 (7 Colors, 100% solvable)
        FlowLevel(
            levelNumber = 8,
            size = 8,
            dots = listOf(
                FlowDot(0, 0, 7), FlowDot(0, 5, 7), // Red
                FlowDot(1, 6, 2), FlowDot(1, 1, 6), // Blue
                FlowDot(2, 5, 5), FlowDot(2, 6, 5), // Yellow
                FlowDot(3, 5, 4), FlowDot(3, 4, 4), // Green
                FlowDot(4, 0, 6), FlowDot(4, 2, 0), // Orange
                FlowDot(5, 6, 3), FlowDot(5, 7, 2), // Purple
                FlowDot(6, 3, 5), FlowDot(6, 3, 6)  // Cyan
            )
        )
    )

    fun getLevel(num: Int): FlowLevel {
        val idx = (num - 1).coerceIn(0, ALL_LEVELS.size - 1)
        return ALL_LEVELS[idx]
    }
}
