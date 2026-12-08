package com.ryan.minigames.game.beadsort

import com.ryan.minigames.game.beadsort.BeadMoveResult
import com.ryan.minigames.game.beadsort.BeadSortEngine
import com.ryan.minigames.game.beadsort.BeadSortStages
import com.ryan.minigames.game.beadsort.BeadTray
import org.junit.Assert.*
import org.junit.Test
import java.util.Random

class BeadSortEngineTest {

    @Test
    fun all100StagesExistAndAreSubstantial() {
        val titles = HashSet<String>()
        for (stageNum in 1..BeadSortStages.TOTAL_STAGES) {
            val stage = BeadSortStages.getStage(stageNum)
            assertEquals(stageNum, stage.stageNumber)
            assertTrue("Stage $stageNum title empty", stage.title.isNotBlank())
            assertTrue("Stage $stageNum should have >= 40 cells", stage.cells.size >= 40)
            titles.add(stage.title)

            // Exact multiset conservation: count(bead == c) == count(target == c)
            val targetCounts = stage.cells.groupingBy { it.targetColor }.eachCount()
            val startCounts = stage.cells.mapNotNull { it.beadColor }.groupingBy { it }.eachCount()
            assertEquals("Color multiset mismatch at stage $stageNum", targetCounts, startCounts)
        }
        assertEquals(100, titles.size)
    }

    @Test
    fun stageSelectionLoadsExactStage() {
        val engine = BeadSortEngine(2)
        assertEquals(2, engine.stageNumber)
        assertEquals("Kupu-Kupu Indah", engine.stage.title)

        engine.loadStage(32)
        assertEquals(32, engine.stageNumber)

        engine.loadStage(100)
        assertEquals(100, engine.stageNumber)
    }

    @Test
    fun tapWrongBeadLiftsClusterThenPlacesIntoTray() {
        val engine = BeadSortEngine(1)
        val wrongCell = engine.cells.first { it.hasWrongBead }
        val expectedColor = wrongCell.beadColor!!

        val liftRes = engine.onCellTapped(wrongCell.row, wrongCell.col)
        assertTrue(liftRes is BeadMoveResult.SelectionChanged)
        assertTrue(engine.selectedBoardCells.isNotEmpty())
        assertEquals(expectedColor, engine.selectedBoardColor)

        val placeRes = engine.onTrayTapped(0)
        assertTrue(placeRes is BeadMoveResult.BoardToTray)
        val btt = placeRes as BeadMoveResult.BoardToTray
        assertTrue(btt.fromCells.size <= BeadTray.CAPACITY)
        assertEquals(expectedColor, engine.trays[btt.trayIndex].color)
        assertEquals(btt.fromCells.size, engine.trays[btt.trayIndex].count)
        assertTrue(wrongCell.isEmpty)
    }

    @Test
    fun emptySocketDoesNotAutoFillWithoutSelectedTrayAndLeftoverStaysSelected() {
        val engine = BeadSortEngine(1)
        val wrongCell = engine.cells.first { it.hasWrongBead }
        val color = wrongCell.beadColor!!

        engine.onCellTapped(wrongCell.row, wrongCell.col)
        val liftedCount = engine.selectedBoardCells.size
        assertTrue(liftedCount > 0)

        val placeRes = engine.onTrayTapped(0)
        assertTrue(placeRes is BeadMoveResult.BoardToTray)
        if (liftedCount > BeadTray.CAPACITY) {
            assertEquals(liftedCount - BeadTray.CAPACITY, engine.selectedBoardCells.size)
            assertEquals(color, engine.selectedBoardColor)
        } else {
            assertTrue(engine.selectedBoardCells.isEmpty())
        }

        // Deselect any leftover board selection
        if (engine.selectedBoardCells.isNotEmpty()) {
            val (lr, lc) = engine.selectedBoardCells.first()
            engine.onCellTapped(lr, lc)
            assertTrue(engine.selectedBoardCells.isEmpty())
        }

        // Now tray 0 has `color`, but NO tray is selected: tapping an empty socket of `color` must be Invalid
        val openSocket = engine.cells.firstOrNull { it.isEmpty && it.targetColor == color }
        if (openSocket != null) {
            assertEquals(-1, engine.selectedTrayIndex)
            val autoRes = engine.onCellTapped(openSocket.row, openSocket.col)
            assertTrue(autoRes is BeadMoveResult.Invalid)
        }
    }

    @Test
    fun jsonPersistenceRoundTripAndRejectsVersion1() {
        val engine = BeadSortEngine(5)
        val wrongCell = engine.cells.first { it.hasWrongBead }
        engine.onCellTapped(wrongCell.row, wrongCell.col)
        engine.onTrayTapped(0)
        engine.elapsedSeconds = 42L

        val json = engine.toJson()
        val restored = BeadSortEngine(1)
        assertTrue(restored.restoreFromJson(json))
        assertEquals(5, restored.stageNumber)
        assertEquals(1, restored.movesCount)
        assertEquals(42L, restored.elapsedSeconds)
        assertEquals(engine.trays[0].color, restored.trays[0].color)
        assertEquals(engine.trays[0].count, restored.trays[0].count)

        // Old v1 format must be rejected cleanly
        val oldV1 = "{\"version\":1,\"stageNumber\":1,\"movesCount\":3,\"blocks\":[]}"
        assertFalse(restored.restoreFromJson(oldV1))
    }

    @Test
    fun completedShowcaseAndRandomRetryPreserveDerangementAndChangeLayout() {
        val engine = BeadSortEngine(2)
        engine.loadCompletedShowcase(2)
        assertTrue(engine.isShowcaseMode)
        assertEquals(100, engine.progressPercent)
        assertTrue(engine.cells.all { it.isSolved })
        // Showcase ignores board taps
        val firstCell = engine.cells.first()
        assertTrue(engine.onCellTapped(firstCell.row, firstCell.col) is BeadMoveResult.Invalid)

        // First random retry
        engine.startRandomRetry()
        assertFalse(engine.isShowcaseMode)
        val seed1 = engine.currentSeed
        val layout1 = engine.cells.map { it.beadColor }
        assertTrue("No bead should start on its own target color", engine.cells.all { it.beadColor != it.targetColor })

        // Second random retry produces a different seed & layout with zero fixed points
        engine.startRandomRetry()
        val seed2 = engine.currentSeed
        val layout2 = engine.cells.map { it.beadColor }
        assertNotEquals(seed1, seed2)
        assertNotEquals(layout1, layout2)
        assertTrue("No bead should start on its own target color on 2nd retry", engine.cells.all { it.beadColor != it.targetColor })
    }

    @Test
    fun all100StagesAreSolvableWithTwoTrays() {
        val failed = mutableListOf<Int>()
        for (stageNum in 1..BeadSortStages.TOTAL_STAGES) {
            var solved = false
            for (attempt in 0 until 80) {
                val engine = BeadSortEngine(stageNum)
                if (solveEngineRollout(engine, attempt)) {
                    solved = true
                    break
                }
            }
            if (!solved) failed.add(stageNum)
        }
        assertTrue("Unsolvable stages: $failed", failed.isEmpty())
    }

    private fun solveEngineRollout(engine: BeadSortEngine, rseed: Int): Boolean {
        val rng = Random(rseed.toLong())
        var steps = 0
        while (steps < 2000) {
            steps++
            if (engine.isWon) return true

            // 1. Pour tray into open matching sockets (clear any leftover board selection first)
            var poured = false
            for (t in 0..1) {
                val tray = engine.trays[t]
                if (!tray.isEmpty) {
                    val openCell = engine.cells.firstOrNull { it.isEmpty && it.targetColor == tray.color }
                    if (openCell != null) {
                        if (engine.selectedBoardCells.isNotEmpty()) {
                            val (lr, lc) = engine.selectedBoardCells.first()
                            engine.onCellTapped(lr, lc)
                        }
                        if (engine.selectedTrayIndex != t) {
                            engine.onTrayTapped(t)
                        }
                        val res = engine.onCellTapped(openCell.row, openCell.col)
                        assertTrue(res is BeadMoveResult.TrayToBoard)
                        poured = true
                        break
                    }
                }
            }
            if (poured) continue

            // 2. Merge trays if both hold same color and fit in 1 tray
            if (!engine.trays[0].isEmpty && !engine.trays[1].isEmpty &&
                engine.trays[0].color == engine.trays[1].color &&
                engine.trays[0].count + engine.trays[1].count <= BeadTray.CAPACITY
            ) {
                if (engine.selectedBoardCells.isNotEmpty()) {
                    val (lr, lc) = engine.selectedBoardCells.first()
                    engine.onCellTapped(lr, lc)
                }
                if (engine.selectedTrayIndex != 0) {
                    engine.onTrayTapped(0)
                }
                engine.onTrayTapped(1)
                continue
            }

            // 3. Pick wrong cluster: lift it, then place directly onto open socket or into a tray
            val trayColors = engine.trays.filter { !it.isEmpty }.map { it.color }.toSet()
            val emptyCounts = engine.cells.filter { it.isEmpty }.groupingBy { it.targetColor }.eachCount()

            val scored = engine.cells.mapNotNull { cell ->
                if (!cell.hasWrongBead) null
                else {
                    val bc = cell.beadColor!!
                    val openCnt = emptyCounts[bc] ?: 0
                    val targetTray = engine.trays.firstOrNull { !it.isEmpty && it.color == bc && !it.isFull }
                        ?: engine.trays.firstOrNull { it.isEmpty }
                    if (openCnt == 0 && targetTray == null) null
                    else {
                        val directBonus = if (openCnt > 0) 60 else 0
                        val fullPourBonus = if (targetTray != null && openCnt >= targetTray.remainingSpace) 40 else if (openCnt > 0) 15 else 0
                        val unlockBonus = if (cell.targetColor in trayColors) 35 else 0
                        val sameBonus = if (targetTray != null && !targetTray.isEmpty && targetTray.color == bc) 25 else 0
                        val noise = if (rseed > 0) rng.nextInt(40) else 0
                        (directBonus + fullPourBonus + unlockBonus + sameBonus + noise) to cell
                    }
                }
            }.sortedByDescending { it.first }

            if (scored.isEmpty()) return false
            val chosen = scored[0].second
            if ((chosen.row to chosen.col) !in engine.selectedBoardCells) {
                val liftRes = engine.onCellTapped(chosen.row, chosen.col)
                if (liftRes !is BeadMoveResult.SelectionChanged || engine.selectedBoardCells.isEmpty()) return false
            }

            val bc = engine.selectedBoardColor
            val openCell = engine.cells.firstOrNull { it.isEmpty && it.targetColor == bc }
            if (openCell != null) {
                val res = engine.onCellTapped(openCell.row, openCell.col)
                if (res is BeadMoveResult.Invalid) return false
            } else {
                val targetTray = engine.trays.firstOrNull { !it.isEmpty && it.color == bc && !it.isFull }
                    ?: engine.trays.firstOrNull { it.isEmpty }
                    ?: return false
                val res = engine.onTrayTapped(targetTray.index)
                if (res is BeadMoveResult.Invalid) return false
            }
        }
        return engine.isWon
    }
}
