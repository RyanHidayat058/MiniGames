package com.ryan.minigames.data.preferences

import com.ryan.minigames.data.preferences.StreakState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class StreakStateTest {
    private val lastPlay = LocalDate.of(2026, 11, 18)

    @Test
    fun flameDimsUntilPlayingAndGoesOutAfterTwoFullMissedDays() {
        val state = StreakState(count = 12, lastCompleted = lastPlay)

        assertTrue(state.info(lastPlay).isActiveToday)
        assertEquals(state, state.completeDay(lastPlay))
        for (day in 1L..2L) {
            assertEquals(12, state.info(lastPlay.plusDays(day)).count)
            assertFalse(state.info(lastPlay.plusDays(day)).isActiveToday)
        }
        assertEquals(13, state.completeDay(lastPlay.plusDays(2)).count)
        val expired = state.info(lastPlay.plusDays(3))
        assertEquals(0, expired.count)
        assertEquals(12, expired.recoveryCount)
        assertEquals(0, state.info(lastPlay.plusDays(5)).recoveryCount)
    }

    @Test
    fun restoreKeepsEarnedDaysAndConsumesOneUse() {
        val state = StreakState(count = 18, lastCompleted = lastPlay)
        val today = lastPlay.plusDays(3)
        val restored = state.restore(today)

        assertEquals(18, restored.info(today).count)
        assertFalse(restored.info(today).isActiveToday)
        assertEquals(2, restored.info(today).restoresRemaining)
        assertEquals(restored, restored.restore(today))
        assertEquals(19, restored.completeDay(today).count)
        assertEquals(19, state.completeDay(today).restore(today).count)
    }

    @Test
    fun quotaUsesLostStreakLengthAndResetsAtMonthBoundary() {
        val last = LocalDate.of(2026, 11, 27)
        val november = YearMonth.from(last)
        val small = StreakState(count = 29, lastCompleted = last, restoreMonth = november, restoresUsed = 3)
        val large = small.copy(count = 30)
        val nov30 = last.plusDays(3)
        val dec1 = nov30.plusDays(1)

        assertEquals(small, small.restore(nov30))
        assertEquals(2, large.info(nov30).restoresRemaining)
        assertEquals(4, large.restore(nov30).restoresUsed)
        assertEquals(3, small.info(dec1).restoresRemaining)
        assertEquals(5, large.info(dec1).restoresRemaining)
        assertEquals(1, small.restore(dec1).restoresUsed)
    }
}
