package com.ryan.minigames.ui.sudoku

import androidx.arch.core.executor.ArchTaskExecutor
import androidx.arch.core.executor.TaskExecutor
import com.ryan.minigames.data.dao.SudokuDao
import com.ryan.minigames.data.entity.SudokuGameEntity
import com.ryan.minigames.data.repository.SudokuRepository
import com.ryan.minigames.game.sudoku.SudokuDifficulty
import com.ryan.minigames.game.sudoku.SudokuEngine
import com.ryan.minigames.game.sudoku.SudokuGameStatus
import com.ryan.minigames.ui.sudoku.SudokuViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SudokuViewModelTest {
    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        ArchTaskExecutor.getInstance().setDelegate(object : TaskExecutor() {
            override fun executeOnDiskIO(runnable: Runnable) = runnable.run()
            override fun postToMainThread(runnable: Runnable) = runnable.run()
            override fun isMainThread() = true
        })
    }

    @After
    fun tearDown() {
        ArchTaskExecutor.getInstance().setDelegate(null)
        Dispatchers.resetMain()
    }

    @Test
    fun returningToTheScreenRestoresInputInTheSelectedCell() {
        val dao = SavedSudokuDao()
        val model = modelWithSavedGame(dao)
        val engine = requireNotNull(model.engine)
        val index = engine.initial.indexOf(0)
        val solution = engine.solution[index]
        model.selectCell(index / 9, index % 9)

        model.onScreenPaused()
        model.inputNumber(solution)
        assertEquals(0, engine.cells[index].value)

        model.onScreenResumed(pauseDialogShowing = false)
        assertTrue(engine.canEnterNumber)
        model.inputNumber(solution)
        model.onScreenPaused()

        assertEquals(solution, engine.cells[index].value)
        assertEquals(0, engine.mistakes)
        assertEquals(dao.game.initialBoard.replaceRange(index, index + 1, solution.toString()), dao.game.currentBoard)
        assertEquals(42L, dao.game.id)
    }

    @Test
    fun returningWithPauseDialogKeepsInputPausedUntilResumeIsPressed() {
        val model = modelWithSavedGame(SavedSudokuDao())
        val engine = requireNotNull(model.engine)
        val index = engine.initial.indexOf(0)
        model.selectCell(index / 9, index % 9)
        model.pauseGame()
        model.onScreenPaused()
        model.onScreenResumed(pauseDialogShowing = true)

        assertEquals(SudokuGameStatus.PAUSED, engine.status)
        assertFalse(engine.canEnterNumber)
        model.resumeGame()
        model.togglePencilMode()
        model.inputNumber(engine.solution[index])
        assertEquals(setOf(engine.solution[index]), engine.cells[index].pencilNotes)
        model.onScreenPaused()
    }

    private fun modelWithSavedGame(dao: SavedSudokuDao): SudokuViewModel {
        val model = SudokuViewModel(SudokuRepository(dao), CoroutineScope(Dispatchers.Unconfined))
        model.onScreenResumed(pauseDialogShowing = false)
        model.initGame(SudokuDifficulty.EASY)
        return model
    }

    private class SavedSudokuDao : SudokuDao {
        var game = SudokuEngine(SudokuDifficulty.EASY).toEntity(id = 42L, startedAt = 1L)
            .copy(status = SudokuGameStatus.PAUSED.name)

        override suspend fun insertOrUpdate(game: SudokuGameEntity): Long {
            this.game = game
            return game.id
        }

        override fun getActiveGame() = flowOf(game)
        override suspend fun getActiveGameSync() = game
        override fun getCompletedGames() = flowOf(emptyList<SudokuGameEntity>())
        override fun getTotalCompletedCount() = flowOf(0)
        override fun getWinsCount() = flowOf(0)
        override fun getWinsCountForDifficulty(difficulty: String) = flowOf(0)
        override fun getTotalGamesForDifficulty(difficulty: String) = flowOf(0)
        override fun getBestTimeForDifficulty(difficulty: String) = flowOf<Long?>(null)
        override suspend fun clearActiveGames() = Unit
    }
}
