package com.ryan.minigames.game.mahjong

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MahjongBoardGeometryTest {
    @Test
    fun all100StagesFitStrictlyInsideEveryViewportWithDepthLiftAndWobble() {
        val viewports = listOf(320f to 380f, 340f to 520f, 460f to 620f)
        for (def in MahjongStages.allStages()) {
            val tiles = def.tiles
            for ((width, height) in viewports) {
                val grid = requireNotNull(MahjongBoardGeometry.fit(tiles, width, height, 68f))
                val left = tiles.minOf(grid::left) - grid.wobble - grid.stroke / 2
                val right = tiles.maxOf(grid::left) + grid.tileWidth + grid.depth + grid.wobble + grid.stroke / 2
                val top = tiles.minOf(grid::top) - grid.lift - grid.stroke / 2
                val bottom = tiles.maxOf(grid::top) + grid.tileHeight + grid.depth + grid.stroke / 2

                assertTrue(
                    "Stage ${def.stageNumber} extends outside ${width}x$height",
                    left >= -0.001f && right <= width + 0.001f && top >= -0.001f && bottom <= height + 0.001f
                )
                assertEquals(width / 2, (left + right) / 2, 0.001f)
                assertEquals(height / 2, (top + bottom) / 2, 0.001f)
            }
        }
    }
}
