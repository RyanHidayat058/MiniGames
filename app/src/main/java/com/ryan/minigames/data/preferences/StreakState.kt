package com.ryan.minigames.data.preferences

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

data class StreakInfo(
    val count: Int,
    val isActiveToday: Boolean,
    val recoveryCount: Int,
    val restoresRemaining: Int,
    val restoreLimit: Int
)

data class StreakRecovery(val count: Int, val endedOn: LocalDate) {
    fun isAvailable(today: LocalDate): Boolean =
        count > 0 && !today.isBefore(endedOn) && today.isBefore(endedOn.plusDays(2))
}

data class StreakState(
    val count: Int = 0,
    val lastCompleted: LocalDate? = null,
    val coveredThrough: LocalDate? = lastCompleted,
    val recovery: StreakRecovery? = null,
    val restoreMonth: YearMonth? = null,
    val restoresUsed: Int = 0
) {
    fun info(today: LocalDate): StreakInfo {
        val current = if (isContinuing(today)) count else 0
        val recoverable = recoveryOn(today)?.count ?: 0
        val limit = restoreLimit(if (recoverable > 0) recoverable else current)
        return StreakInfo(
            count = current,
            isActiveToday = current > 0 && lastCompleted == today,
            recoveryCount = recoverable,
            restoresRemaining = (limit - usedThisMonth(today)).coerceAtLeast(0),
            restoreLimit = limit
        )
    }

    fun completeDay(today: LocalDate): StreakState {
        if (lastCompleted?.let { !today.isAfter(it) } == true) return this
        return copy(
            count = if (isContinuing(today)) count + 1 else 1,
            lastCompleted = today,
            coveredThrough = today,
            recovery = recoveryOn(today)
        )
    }

    fun restore(today: LocalDate): StreakState {
        val lost = recoveryOn(today) ?: return this
        val used = usedThisMonth(today)
        val limit = restoreLimit(lost.count)
        if (used >= limit) return this
        return copy(
            count = lost.count + if (isContinuing(today)) count else 0,
            coveredThrough = today,
            recovery = null,
            restoreMonth = YearMonth.from(today),
            restoresUsed = used + 1
        )
    }

    private fun isContinuing(today: LocalDate): Boolean {
        val covered = coveredThrough ?: return false
        return count > 0 && ChronoUnit.DAYS.between(covered, today) in 0..2
    }

    private fun recoveryOn(today: LocalDate): StreakRecovery? {
        val currentEnd = coveredThrough?.plusDays(3)
        if (currentEnd != null) {
            val expired = StreakRecovery(count, currentEnd)
            if (expired.isAvailable(today)) return expired
        }
        return recovery?.takeIf { it.isAvailable(today) }
    }

    private fun usedThisMonth(today: LocalDate): Int =
        if (restoreMonth == YearMonth.from(today)) restoresUsed.coerceAtLeast(0) else 0

    private fun restoreLimit(streakCount: Int): Int = if (streakCount >= 30) 5 else 3

    companion object {
        fun decode(
            count: Int,
            lastCompleted: String?,
            coveredThrough: String? = null,
            recoveryCount: Int = 0,
            recoveryEnded: String? = null,
            restoreMonth: String? = null,
            restoresUsed: Int = 0
        ): StreakState {
            val completedDate = parseDate(lastCompleted)
            val lost = parseDate(recoveryEnded)?.let { StreakRecovery(recoveryCount, it) }
            val month = try {
                restoreMonth?.let { YearMonth.parse(it) }
            } catch (_: DateTimeParseException) {
                null
            }
            return StreakState(
                count = count.coerceAtLeast(0),
                lastCompleted = completedDate,
                coveredThrough = parseDate(coveredThrough) ?: completedDate,
                recovery = lost,
                restoreMonth = month,
                restoresUsed = restoresUsed.coerceAtLeast(0)
            )
        }

        private fun parseDate(value: String?): LocalDate? = try {
            value?.let { LocalDate.parse(it) }
        } catch (_: DateTimeParseException) {
            null
        }
    }
}
