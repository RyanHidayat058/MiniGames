package com.ryan.minigames.ui.common

import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.data.preferences.MetricTotals
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.RoundOutcome
import com.ryan.minigames.data.preferences.RoundTotals
import com.ryan.minigames.data.preferences.TrackedGame
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

data class StatRow(val label: String, val value: String)
data class GameStatsGroup(val name: String, val rows: List<StatRow>)
data class GameStatsSection(
    val game: TrackedGame,
    val completed: Int,
    val rows: List<StatRow>,
    val groups: List<GameStatsGroup> = emptyList()
)

data class FullGameStatsReport(
    val username: String,
    val displayName: String,
    val streakDays: Int,
    val isStreakActiveToday: Boolean,
    val sections: List<GameStatsSection>,
    val printDate: String = LocalDateTime.now().format(DateTimeFormatter.ofPattern("dd MMMM yyyy, HH:mm", Locale("id", "ID")))
) {
    fun activitySlices() = sections.filter { it.completed > 0 }.map {
        ChartSlice(it.game.title, it.completed.toFloat(), it.game.color)
    }
}

suspend fun loadGameStatsReport(app: MiniGamesApplication): FullGameStatsReport {
    val prefs = app.preferences
    val account = prefs.userSession.first()
    val streak = prefs.streakInfo.first()
    val local = prefs.gameResults.totals.first().toMutableMap()

    val wordle = app.wordleRepository.completedGames.first()
    local[TrackedGame.WORDLE] = wordle.groupBy {
        val language = if (it.language.equals("id", true)) "Indonesia" else "Inggris"
        "$language, ${it.wordLength} huruf"
    }.mapValues { (_, games) ->
        games.fold(RoundTotals()) { result, game ->
            result.add(outcome(game.status), mapOf(RoundMetric.SECONDS to game.elapsedTimeSeconds,
                RoundMetric.MOVES to game.currentAttempt.toLong()))
        }
    }

    local[TrackedGame.SUDOKU] = app.sudokuRepository.completedGames.first().groupBy { it.difficulty }
        .mapValues { (_, games) ->
            games.fold(RoundTotals()) { result, game ->
                result.add(outcome(game.status), mapOf(RoundMetric.SECONDS to game.elapsedTimeSeconds,
                    RoundMetric.MISTAKES to game.mistakes.toLong(), RoundMetric.HINTS to game.hintsUsed.toLong()))
            }
        }

    val blockPuzzle = app.blockPuzzleRepository.completedGames.first()
    local[TrackedGame.BLOCK_PUZZLE] = mapOf("" to blockPuzzle.fold(RoundTotals()) { result, game ->
        result.add(RoundOutcome.FINISHED, mapOf(RoundMetric.SCORE to game.score.toLong(),
            RoundMetric.LINES to game.linesCleared.toLong(), RoundMetric.SECONDS to game.elapsedTimeSeconds))
    })

    val difficulties = listOf("EASY", "MEDIUM", "HARD")
    for (game in listOf(TrackedGame.KILLER, TrackedGame.MINES, TrackedGame.HASHI)) {
        val recorded = local[game].orEmpty()
        local[game] = difficulties.associateWith { difficulty ->
            val fresh = recorded[difficulty] ?: RoundTotals()
            val wins = when (game) {
                TrackedGame.KILLER -> prefs.getKillerSudokuWins(difficulty).first()
                TrackedGame.MINES -> prefs.getMinesweeperWins(difficulty).first()
                else -> prefs.getHashiWins(difficulty).first()
            }
            val best = when (game) {
                TrackedGame.KILLER -> prefs.getKillerSudokuBestTime(difficulty).first()
                TrackedGame.MINES -> prefs.getMinesweeperBestTime(difficulty).first()
                else -> null
            }
            val time = fresh.metrics[RoundMetric.SECONDS] ?: MetricTotals(0, 0, null)
            fresh.copy(
                outcomes = fresh.outcomes + (RoundOutcome.WON to maxOf(wins, fresh.count(RoundOutcome.WON))),
                metrics = if (best == null) fresh.metrics else fresh.metrics +
                    (RoundMetric.SECONDS to time.copy(fastestWin = minOf(best, time.fastestWin ?: best)))
            )
        }
    }

    val sections = TrackedGame.entries.map { game ->
        val modes = local[game].orEmpty()
        val aggregate = modes.values.fold(RoundTotals()) { result, mode -> result.combine(mode) }
        val extra = when (game) {
            TrackedGame.BLOCK_PUZZLE -> listOf(
                StatRow("Level tertinggi tercatat", blockPuzzle.maxOfOrNull { it.level }?.toString() ?: "-"),
                StatRow("Skor tertinggi", (app.blockPuzzleRepository.bestScore.first() ?: 0).toString()),
                StatRow("Baris dibersihkan", (app.blockPuzzleRepository.totalLinesCleared.first() ?: 0).toString())
            )
            TrackedGame.BLOCK_BLAST -> listOf(StatRow("Skor tertinggi",
                maxOf(prefs.blockBlastBestScore.first(), aggregate.metrics[RoundMetric.SCORE]?.maximum?.toInt() ?: 0).toString()))
            TrackedGame.SAND -> listOf(StatRow("Level tersimpan", prefs.sandSortLevel.first().toString()))
            TrackedGame.FLOW -> listOf(StatRow("Level tersimpan", prefs.flowFreeLevel.first().toString()))
            TrackedGame.UNBLOCK -> listOf(StatRow("Level tersimpan", prefs.unblockMeLevel.first().toString()))
            else -> emptyList()
        }
        val rows = listOf(StatRow("Ronde tercatat", aggregate.played.toString())) +
            statRows(game, aggregate).filterNot { row -> extra.any { it.label == row.label } } + extra
        GameStatsSection(game, aggregate.played, rows, gameStatsGroups(game, modes))
    }
    val username = account?.username ?: "Pemain"
    return FullGameStatsReport(username, account?.displayName ?: username, streak.count, streak.isActiveToday, sections)
}

private fun outcome(status: String) = when (status) {
    "WON" -> RoundOutcome.WON
    "LOST" -> RoundOutcome.LOST
    else -> RoundOutcome.FINISHED
}

private val difficultyNames = linkedMapOf(
    "EASY" to "Mudah", "MEDIUM" to "Sedang", "HARD" to "Sulit",
    "EXPERT" to "Pakar", "MASTER" to "Master", "EXTREME" to "Ekstrem"
)

private fun difficultyLabel(mode: String) = difficultyNames[mode] ?: mode
private fun difficultyOrder(mode: String) = difficultyNames.keys.indexOf(mode).let { if (it < 0) Int.MAX_VALUE else it }

internal fun gameStatsGroups(game: TrackedGame, recorded: Map<String, RoundTotals>): List<GameStatsGroup> {
    val byMode = game.modes.associateWith { RoundTotals() }.toMutableMap()
    for ((mode, stats) in recorded) {
        val label = if (game == TrackedGame.CARD_MEMORY) {
            when (mode.substringBefore(" / ")) {
                "Sedang" -> game.modes[0]
                "Sulit" -> game.modes[1]
                else -> mode
            }
        } else mode
        byMode[label] = byMode[label]?.combine(stats) ?: stats
    }
    return byMode.entries
        .filter { it.key.isNotEmpty() }
        .sortedBy { difficultyOrder(it.key) }
        .map { (mode, stats) ->
            GameStatsGroup(difficultyLabel(mode),
                listOf(StatRow("Ronde tercatat", stats.played.toString())) + statRows(game, stats))
        }
}

private fun statRows(game: TrackedGame, stats: RoundTotals): List<StatRow> = buildList {
    if (game !in setOf(TrackedGame.BLOCK_BLAST, TrackedGame.BLOCK_PUZZLE, TrackedGame.FLAPPY_DODGER,
            TrackedGame.DINO_RUNNER, TrackedGame.FRUIT_SLICER)) {
        val wins = stats.count(RoundOutcome.WON)
        add(StatRow("Menang", wins.toString()))
        if (game in setOf(TrackedGame.WORDLE, TrackedGame.SUDOKU, TrackedGame.KILLER, TrackedGame.MINES,
                TrackedGame.TIC_TAC_TOE, TrackedGame.SNAKE, TrackedGame.MARBLE_ORBIT, TrackedGame.MEMORY_GRID)) {
            add(StatRow("Kalah", stats.count(RoundOutcome.LOST).toString()))
        }
        if (game == TrackedGame.TIC_TAC_TOE) add(StatRow("Seri", stats.count(RoundOutcome.DRAW).toString()))
        if (game == TrackedGame.WORDLE || game == TrackedGame.TIC_TAC_TOE) {
            val rate = if (stats.played > 0) "${wins * 100L / stats.played}%" else "-"
            add(StatRow("Persentase menang", rate))
        }
    }

    for (kind in RoundMetric.entries) {
        val metric = stats.metrics[kind] ?: continue
        when (kind) {
            RoundMetric.SECONDS -> {
                metric.fastestWin?.let { add(StatRow("Waktu menang tercepat", formatDuration(it))) }
                if (metric.total > 0) add(StatRow("Total waktu tercatat", formatDuration(metric.total)))
            }
            RoundMetric.MOVES -> {
                val label = when (game) {
                    TrackedGame.WORDLE -> "Tebakan"
                    TrackedGame.NONOGRAM -> "Sentuhan"
                    TrackedGame.CIRCUIT_ROTATE -> "Putaran"
                    TrackedGame.CARD_MEMORY -> "Percobaan"
                    TrackedGame.GAME_24 -> "Operasi"
                    else -> "Langkah"
                }
                metric.fastestWin?.let { add(StatRow("$label paling sedikit saat menang", it.toString())) }
                add(StatRow("Total ${label.lowercase()}", metric.total.toString()))
            }
            RoundMetric.SCORE -> {
                val label = when (game) {
                    TrackedGame.MEMORY_GRID -> "Rekor angka tepat"
                    TrackedGame.FLAPPY_DODGER -> "Rekor celah dilewati"
                    TrackedGame.DINO_RUNNER -> "Jarak terjauh"
                    else -> "Skor tertinggi"
                }
                val value = if (game == TrackedGame.DINO_RUNNER) "${metric.maximum} m" else metric.maximum.toString()
                add(StatRow(label, value))
            }
            RoundMetric.LINES -> add(StatRow("Baris dibersihkan", metric.total.toString()))
            RoundMetric.COMBO -> add(StatRow("Kombo tertinggi", metric.maximum.toString()))
            RoundMetric.MISTAKES -> add(StatRow(
                if (game == TrackedGame.FRUIT_SLICER) "Buah terlewat" else "Kesalahan tercatat", metric.total.toString()))
            RoundMetric.HINTS -> add(StatRow("Hint terpakai", metric.total.toString()))
            RoundMetric.COVERAGE -> add(StatRow("Cakupan papan terbaik", "${metric.maximum}%"))
            RoundMetric.PAIRS -> add(StatRow(
                if (game == TrackedGame.CARD_MEMORY) "Pasangan kartu dicocokkan" else "Pasangan ubin dicocokkan",
                metric.total.toString()))
            RoundMetric.PLACED -> add(StatRow("Jembatan dibangun", metric.total.toString()))
            RoundMetric.FRUIT -> {
                add(StatRow(if (game == TrackedGame.FRUIT_SLICER) "Total buah dipotong" else "Total buah dimakan",
                    metric.total.toString()))
                add(StatRow("Rekor buah per ronde", metric.maximum.toString()))
            }
            RoundMetric.MARBLES -> add(StatRow("Total bola dibersihkan", metric.total.toString()))
            RoundMetric.OBSTACLES -> add(StatRow(
                if (game == TrackedGame.FLAPPY_DODGER) "Total celah dilewati" else "Total rintangan dilewati",
                metric.total.toString()))
            RoundMetric.BOMBS -> add(StatRow("Bom yang terkena", metric.total.toString()))
        }
    }
}

private fun formatDuration(seconds: Long): String =
    if (seconds < 3600) "%02d:%02d".format(seconds / 60, seconds % 60)
    else "%d:%02d:%02d".format(seconds / 3600, (seconds / 60) % 60, seconds % 60)
