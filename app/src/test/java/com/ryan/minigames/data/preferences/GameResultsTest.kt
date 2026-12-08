package com.ryan.minigames.data.preferences

import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.RoundTotals
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.ui.common.gameStatsGroups
import org.junit.Assert.assertEquals
import org.junit.Test

class GameResultsTest {
    @Test
    fun newlyAddedGamesShowEveryDifficultyEvenBeforeTheFirstRound() {
        for (game in listOf(TrackedGame.NONOGRAM, TrackedGame.CIRCUIT_ROTATE, TrackedGame.MEMORY_GRID)) {
            val groups = gameStatsGroups(game, emptyMap())
            assertEquals(listOf("Mudah", "Sedang", "Sulit"), groups.map { it.name })
            assertEquals(listOf("0", "0", "0"), groups.map { it.rows.first().value })
        }
    }

    @Test
    fun cardStatisticsKeepOldRoundsGroupedByDeckSize() {
        val game = TrackedGame.CARD_MEMORY
        val flashWin = RoundTotals().add(RoundOutcome.WON, mapOf(RoundMetric.PAIRS to 15L))
        val classicWin = RoundTotals().add(RoundOutcome.WON, mapOf(RoundMetric.PAIRS to 15L))
        val groups = gameStatsGroups(game, mapOf("Sulit / Flash Preview" to flashWin, game.modes[1] to classicWin))
        assertEquals(game.modes, groups.map { it.name })
        assertEquals(listOf("0", "2"), groups.map { it.rows.first().value })
        assertEquals("30", groups.last().rows.single { it.label == "Pasangan kartu dicocokkan" }.value)
    }

    @Test
    fun roundTotalsMergeModesWithoutMixingOutcomesOrCountingLossAsBestWin() {
        val bot = RoundTotals()
            .add(RoundOutcome.LOST, mapOf(RoundMetric.MOVES to 4L))
            .add(RoundOutcome.WON, mapOf(RoundMetric.MOVES to 9L))
        val online = RoundTotals()
            .add(RoundOutcome.WON, mapOf(RoundMetric.MOVES to 5L))
            .add(RoundOutcome.DRAW, mapOf(RoundMetric.MOVES to 9L))
        val combined = bot.combine(online)

        assertEquals(4, combined.played)
        assertEquals(2, combined.count(RoundOutcome.WON))
        assertEquals(1, combined.count(RoundOutcome.LOST))
        assertEquals(1, combined.count(RoundOutcome.DRAW))
        assertEquals(27L, combined.metrics[RoundMetric.MOVES]?.total)
        assertEquals(5L, combined.metrics[RoundMetric.MOVES]?.fastestWin)
        assertEquals(2, bot.played)
        assertEquals(2, online.played)
    }
}
