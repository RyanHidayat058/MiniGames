package com.ryan.minigames.game.flowfree

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowFreeEngineTest {

    @Test
    fun all100StagesAreUniqueFullBoardSolvableAndFollowDifficultyCurve() {
        val seenSigs = HashSet<String>()
        for (stage in 1..FlowFreeLevels.TOTAL_STAGES) {
            val level = FlowFreeLevels.getLevel(stage)
            val pos = ((stage - 1) % 10) + 1
            when {
                pos == 10 -> assertEquals("Stage $stage must be HARD", FlowDifficulty.HARD, level.difficulty)
                pos <= 3 -> assertEquals("Stage $stage must be EASY", FlowDifficulty.EASY, level.difficulty)
                else -> assertEquals("Stage $stage must be MEDIUM", FlowDifficulty.MEDIUM, level.difficulty)
            }

            val sig = "${level.size}:" + level.dots
                .sortedWith(compareBy<FlowDot> { it.row }.thenBy { it.col })
                .joinToString(";") { "${it.row},${it.col}" }
            assertTrue("Duplicate Flow Free stage at $stage", seenSigs.add(sig))

            // Replay exact solutionPaths on FlowFreeEngine and verify 100% coverage & win
            val engine = FlowFreeEngine(stage)
            assertFalse(engine.isWon)
            for ((colorId, solPath) in level.solutionPaths) {
                val first = solPath.first()
                assertTrue("Failed startPath at stage $stage color $colorId", engine.startPath(first.row, first.col))
                for (i in 1 until solPath.size) {
                    val step = solPath[i]
                    assertTrue("Failed extendPath at stage $stage color $colorId step $i", engine.extendPath(step.row, step.col))
                }
                engine.endPath()
                assertTrue("Color $colorId not connected at stage $stage", engine.isConnected(colorId))
            }
            assertEquals("Stage $stage must cover 100% of grid", 1.0f, engine.getGridCoverage(), 0.0001f)
            assertTrue("Stage $stage must be won when all connected & 100% covered", engine.isWon)
        }
        assertEquals(100, seenSigs.size)
    }

    @Test
    fun showcaseModeShowsFullSolvedBoardAndIgnoresInput() {
        val engine = FlowFreeEngine(1)
        engine.loadCompletedShowcase(2)
        assertTrue(engine.isShowcaseMode)
        assertTrue(engine.isWon)
        assertEquals(1.0f, engine.getGridCoverage(), 0.0001f)
        val dot = engine.level.dots.first()
        assertFalse(engine.startPath(dot.row, dot.col))
    }

    @Test
    fun drawingAgainFromStartingDotKeepsPipeAnchored() {
        val engine = FlowFreeEngine(1)
        val solPath = engine.level.solutionPaths.values.first()
        val start = solPath[0]
        val step1 = solPath[1]
        val step2 = solPath[2]

        assertTrue(engine.startPath(start.row, start.col))
        assertTrue(engine.extendPath(step1.row, step1.col))
        assertTrue(engine.extendPath(step2.row, step2.col))
        engine.endPath()

        assertTrue(engine.startPath(start.row, start.col))
        assertTrue(engine.extendPath(step1.row, step1.col))
        val colorId = engine.getDotAt(start.row, start.col)!!.colorId
        assertEquals(listOf(start, step1), engine.paths[colorId])
        assertFalse(engine.isConnected(colorId))
    }

    @Test
    fun winRequires100PercentCoverageNotJustConnectedDots() {
        val engine = FlowFreeEngine(1)
        // Connect all colors using solutionPaths except shorten one color artificially (not possible to keep connected)
        // Instead verify removing any single cell from a solved board makes checkWinCondition() false
        engine.loadCompletedShowcase(1)
        assertTrue(engine.checkWinCondition())
        val firstColor = engine.paths.keys.first()
        val fullPath = engine.paths[firstColor]!!.toMutableList()
        // If one cell is missing from the board coverage, checkWinCondition must be false
        engine.paths[firstColor] = fullPath.dropLast(1).toMutableList()
        assertFalse(engine.checkWinCondition())
    }
}
