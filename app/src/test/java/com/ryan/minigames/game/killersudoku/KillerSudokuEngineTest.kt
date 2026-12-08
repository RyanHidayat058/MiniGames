package com.ryan.minigames.game.killersudoku

import com.ryan.minigames.game.killersudoku.KillerSudokuDifficulty
import com.ryan.minigames.game.killersudoku.KillerSudokuEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KillerSudokuEngineTest {

    @Test
    fun wrongDigitStaysInSelectedCellAndLeavesOtherNotesAlone() {
        val engine = KillerSudokuEngine(KillerSudokuDifficulty.HARD)
        val target = engine.cells[0]
        val peer = engine.cells[1]
        val wrongDigit = engine.solution[1]
        peer.pencilNotes.add(wrongDigit)
        engine.selectCell(target.row, target.col)

        assertTrue(engine.inputDigit(wrongDigit))
        assertEquals(wrongDigit, target.value)
        assertTrue(target.isError)
        assertEquals(1, engine.mistakes)
        assertTrue(engine.cells.drop(1).all { it.value == 0 })
        assertEquals(setOf(wrongDigit), peer.pencilNotes)

        assertTrue(engine.inputDigit(engine.solution[0]))
        assertFalse(target.isError)
        assertEquals(1, engine.mistakes)
    }

    @Test
    fun thirdWrongDigitEndsRoundUntilRestart() {
        val engine = KillerSudokuEngine(KillerSudokuDifficulty.HARD)
        assertFalse(engine.inputDigit(1))
        engine.selectCell(0, 0)

        engine.isPencilMode = true
        assertTrue(engine.inputDigit(1))
        assertEquals(0, engine.mistakes)
        engine.isPencilMode = false

        val wrongDigits = (1..9).filter { it != engine.solution[0] }
        for (digit in wrongDigits.take(2)) {
            assertTrue(engine.inputDigit(digit))
            assertFalse(engine.isFinished)
        }
        assertTrue(engine.clearCell())
        assertEquals(2, engine.mistakes)
        assertTrue(engine.inputDigit(wrongDigits[2]))
        assertTrue(engine.isLost)
        assertFalse(engine.isWon)
        assertEquals(3, engine.mistakes)

        engine.selectCell(0, 1)
        assertEquals(0, engine.selectedCol)
        assertFalse(engine.inputDigit(engine.solution[0]))
        assertFalse(engine.clearCell())
        assertFalse(engine.useHint())

        engine.startNewGame(KillerSudokuDifficulty.HARD)
        assertEquals(0, engine.mistakes)
        assertFalse(engine.isFinished)
    }

    @Test
    fun oneMoveReportsTheRowColumnBoxAndDigitThatFinishTogether() {
        val engine = KillerSudokuEngine(KillerSudokuDifficulty.HARD)
        val digit = engine.solution[0]
        val completedCells = engine.cells.filter { cell ->
            val inFirstBox = cell.row < 3 && cell.col < 3
            cell.row == 0 || cell.col == 0 || inFirstBox || engine.solution[cell.row * 9 + cell.col] == digit
        }
        for (cell in completedCells.drop(1)) {
            engine.selectCell(cell.row, cell.col)
            assertTrue(engine.inputDigit(engine.solution[cell.row * 9 + cell.col]))
        }

        val expectedPositions = completedCells.map { it.row to it.col }.toSet()
        val events = mutableListOf<Set<Pair<Int, Int>>>()
        engine.onStructureCompletedListener = { events.add(it) }
        engine.selectCell(0, 0)
        assertTrue(engine.inputDigit(digit))
        assertTrue(events.single().containsAll(expectedPositions))

        assertTrue(engine.inputDigit(digit))
        assertEquals(1, events.size)

        assertTrue(engine.clearCell())
        assertTrue(engine.inputDigit(digit))
        assertEquals(2, events.size)
        assertTrue(events.last().containsAll(expectedPositions))
    }
}
