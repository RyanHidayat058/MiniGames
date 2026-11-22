package com.ryan.minigames

import com.ryan.minigames.game.flowfree.FlowCell
import com.ryan.minigames.game.flowfree.FlowFreeEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FlowFreeEngineTest {
    @Test
    fun drawingAgainFromStartingDotKeepsPipeAnchored() {
        val engine = FlowFreeEngine(8)
        assertTrue(engine.startPath(2, 0))
        assertTrue(engine.extendPath(0, 0))
        assertTrue(engine.extendPath(0, 3))
        engine.endPath()

        assertTrue(engine.startPath(2, 0))
        assertTrue(engine.extendPath(2, 1))
        assertEquals(listOf(FlowCell(2, 0), FlowCell(2, 1)), engine.paths[4])
        assertFalse(engine.isConnected(4))
    }

    @Test
    fun draggingOverAnotherPipeLeavesBothPipesIntact() {
        val engine = FlowFreeEngine(8)
        assertTrue(engine.startPath(2, 0))
        assertTrue(engine.extendPath(2, 1))
        engine.endPath()

        assertTrue(engine.startPath(6, 2))
        assertTrue(engine.extendPath(2, 2))
        val blueBefore = engine.paths[1]?.toList()
        assertFalse(engine.extendPath(2, 1))
        assertEquals(blueBefore, engine.paths[1])
        assertEquals(listOf(FlowCell(2, 0), FlowCell(2, 1)), engine.paths[4])
    }
}
