package com.ryan.minigames.game.sandbus

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SandBusEngineTest {

    @Test
    fun all100Stages_areDenseDeadlockFree_andHaveExactProportionalBusCapacities() {
        var sawSmall = false
        var sawMedium = false
        var sawLarge = false
        var maxBusCount = 0

        for (stage in 1..SandBusStages.TOTAL_STAGES) {
            val cfg = SandBusStages.generateStage(stage)
            assertEquals(stage, cfg.stageNumber)
            assertEquals(256, cfg.gridWidth)
            assertEquals(256, cfg.visibleHeight)
            assertTrue("Stage $stage should have stacked upper buffer", cfg.totalHeight >= 512)
            assertEquals(stage % 10 == 0, cfg.isBoss)
            assertTrue("Stage $stage must have zero empty cells at start", cfg.sandGrid.all { it > 0 })

            // Verify dense packing (>= 15 buses even on Stage 1, up to ~35-44 on 10x10 stages!)
            assertTrue("Stage $stage should pack densely (got ${cfg.buses.size} buses)", cfg.buses.size >= 15)
            if (cfg.buses.size > maxBusCount) maxBusCount = cfg.buses.size

            val sandPerColor = mutableMapOf<Byte, Int>()
            for (c in cfg.sandGrid) {
                sandPerColor[c] = (sandPerColor[c] ?: 0) + 1
            }
            val busCapPerColor = mutableMapOf<Byte, Int>()
            for (b in cfg.buses) {
                busCapPerColor[b.colorId] = (busCapPerColor[b.colorId] ?: 0) + b.capacity
                when (b.size) {
                    BusSize.SMALL -> sawSmall = true
                    BusSize.MEDIUM -> sawMedium = true
                    BusSize.LARGE -> sawLarge = true
                }
            }

            for ((colorId, grains) in sandPerColor) {
                val cap = busCapPerColor[colorId] ?: 0
                assertTrue(
                    "Stage $stage color $colorId has $grains sand but only $cap bus capacity",
                    cap >= grains
                )
            }

            // Verify 100% of buses in the dense lot can be peeled cleanly to 0 without deadlock!
            val remaining = cfg.buses.toMutableList()
            while (remaining.isNotEmpty()) {
                val grid = Array(cfg.parkingRows) { IntArray(cfg.parkingCols) }
                for (b in remaining) {
                    for ((r, c) in b.occupiedCells()) grid[r][c] = b.id
                }
                val exitable = remaining.firstOrNull {
                    SandBusStages.canExitGrid(it, grid, cfg.parkingRows, cfg.parkingCols)
                }
                assertTrue("Stage $stage deadlocked with ${remaining.size} buses left", exitable != null)
                remaining.remove(exitable)
            }
        }

        assertTrue("Should generate Small, Medium, and Large buses", sawSmall && sawMedium && sawLarge)
        assertTrue("Higher stages should pack 30+ buses (max=$maxBusCount)", maxBusCount >= 30)
    }

    @Test
    fun initialSolidBlock_neverCollapsesBeforeSuction() {
        val engine = SandBusEngine(1)
        val snapshotBefore = engine.sandGrid.copyOf()
        repeat(30) { engine.stepSimulation(0.016f) }
        assertArrayEquals("Solid starting sand block must not collapse on its own", snapshotBefore, engine.sandGrid)
    }

    @Test
    fun roadLoop_sucksAll14BottomRowsFreely_andAutoTurboWhenParkingEmpty() {
        val engine = SandBusEngine(1)
        assertFalse(engine.isTurboMode)
        assertEquals(5, engine.unlockedDockSlots)
        assertTrue(engine.unlockExtraDockSlot())
        assertEquals(6, engine.unlockedDockSlots)
        assertTrue(engine.usedExtraSlot)

        val exitable = engine.parkingBuses.first { engine.canBusExit(it) }
        val otherColor = SandBusColor.entries.first { it.id != exitable.colorId }.id

        // Coat ALL bottom 14 rows completely with otherColor -> dry lap (0 sucked from row 15+)
        for (y in engine.totalH - SandBusEngine.SUCTION_ROWS until engine.totalH) {
            for (x in 0 until engine.gridW) {
                engine.sandGrid[y * engine.gridW + x] = otherColor
            }
        }
        val sandBefore = engine.remainingSandCount
        assertTrue(engine.tapBus(exitable.id) is SandBusTapOutcome.Launched)
        assertFalse("Turbo must remain off while other buses are still parked", engine.isTurboMode)

        var sawOnRightEdgeBeforeWrap = false
        repeat(240) {
            engine.stepSimulation(0.02f)
            val rb = engine.roadBuses.firstOrNull()
            if (rb != null && rb.centerX > 1.0f && rb.rearX < 1.0f) {
                sawOnRightEdgeBeforeWrap = true
            }
        }
        assertTrue(sawOnRightEdgeBeforeWrap)
        assertEquals(sandBefore, engine.remainingSandCount)

        // Now place matching sand at row 5 from bottom (even with otherColor on row 1-2!) -> MUST be sucked!
        val row5 = engine.totalH - 5
        for (x in 0 until engine.gridW) {
            engine.sandGrid[row5 * engine.gridW + x] = exitable.colorId
        }
        repeat(120) { engine.stepSimulation(0.02f) }
        assertTrue("Matching sand inside the 7-row bottom zone must be vacuumed freely", engine.remainingSandCount < sandBefore)

        // Simulate clearing remaining parked buses -> Turbo Mode MUST automatically engage!
        for (b in engine.parkingBuses) {
            if (!b.removed && !b.exiting) b.removed = true
        }
        assertTrue("Auto Turbo 3.5x must activate once parking lot is empty", engine.isTurboMode)

        assertTrue(engine.useMagnetBooster())
        assertTrue(engine.usedBooster)
    }

    @Test
    fun specialStages_myGirlAndMaomao_have12x12MegaJam_6Plus1Slots_and100PercentSolvable() {
        for (specialId in SandBusStages.SPECIAL_STAGE_IDS) {
            val engine = SandBusEngine(specialId)
            val cfg = engine.config
            assertTrue(cfg.isSpecialStage)
            assertEquals(256, cfg.gridWidth)
            assertEquals(256, cfg.visibleHeight)
            assertEquals(768, cfg.totalHeight)
            assertEquals(12, cfg.parkingRows)
            assertEquals(12, cfg.parkingCols)
            assertEquals(7, engine.maxDockCapacity)
            assertEquals(6, engine.unlockedDockSlots)
            assertTrue("All 196,608 grains must be solid > 0", cfg.sandGrid.all { it > 0 })
            assertTrue("12x12 mega-jam should pack 45+ buses (got ${cfg.buses.size})", cfg.buses.size >= 45)

            // Verify 6 + 1 extra slot unlocks 6 -> 7 -> false
            assertTrue(engine.unlockExtraDockSlot())
            assertEquals(7, engine.unlockedDockSlots)
            assertFalse(engine.unlockExtraDockSlot())

            // Verify every portrait color has 100% sufficient bus capacity
            val sandPerColor = mutableMapOf<Byte, Int>()
            for (c in cfg.sandGrid) sandPerColor[c] = (sandPerColor[c] ?: 0) + 1
            val capPerColor = mutableMapOf<Byte, Int>()
            for (b in cfg.buses) capPerColor[b.colorId] = (capPerColor[b.colorId] ?: 0) + b.capacity
            for ((cid, grains) in sandPerColor) {
                assertTrue("Special $specialId color $cid capacity mismatch", (capPerColor[cid] ?: 0) >= grains)
            }

            // Verify all 12x12 buses peel to 0 with zero deadlock
            val remaining = cfg.buses.toMutableList()
            while (remaining.isNotEmpty()) {
                val grid = Array(cfg.parkingRows) { IntArray(cfg.parkingCols) }
                for (b in remaining) for ((r, c) in b.occupiedCells()) grid[r][c] = b.id
                val exitable = remaining.firstOrNull { SandBusStages.canExitGrid(it, grid, cfg.parkingRows, cfg.parkingCols) }
                assertTrue("Special $specialId deadlocked with ${remaining.size} buses left", exitable != null)
                remaining.remove(exitable)
            }
        }
    }
}
