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
        val recorded = local[game].orEmpty().toMutableMap()
        for (difficulty in difficulties) {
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
            recorded[difficulty] = fresh.copy(
                outcomes = fresh.outcomes + (RoundOutcome.WON to maxOf(wins, fresh.count(RoundOutcome.WON))),
                metrics = if (best == null) fresh.metrics else fresh.metrics +
                    (RoundMetric.SECONDS to time.copy(fastestWin = minOf(best, time.fastestWin ?: best)))
            )
        }
        // Preserve any extra modes recorded (e.g., EXTREME / Boss stages in Hashi)
        local[game] = recorded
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
            TrackedGame.BEAD_SORT -> listOf(StatRow("Stage selesai", "${prefs.beadSortCompletedStages.first().size} / 100"))
            TrackedGame.SAND -> listOf(StatRow("Stage selesai", "${prefs.sandSortCompletedStages.first().size} / 100"))
            TrackedGame.FLOW -> listOf(StatRow("Stage selesai", "${prefs.flowFreeCompletedStages.first().size} / 100"))
            TrackedGame.HASHI -> listOf(StatRow("Stage selesai", "${prefs.hashiCompletedStages.first().size} / 100"))
            TrackedGame.MAHJONG -> listOf(StatRow("Stage selesai", "${prefs.mahjongCompletedStages.first().size} / 100"))
            TrackedGame.MARBLE_ORBIT -> listOf(StatRow("Stage selesai", "${prefs.marbleCompletedStages.first().size} / 100"))
            TrackedGame.NONOGRAM -> listOf(StatRow("Stage selesai", "${prefs.nonogramCompletedStages.first().size} / 100"))
            TrackedGame.CIRCUIT_ROTATE -> listOf(StatRow("Stage selesai", "${prefs.circuitCompletedStages.first().size} / 100"))
            TrackedGame.QUEENS -> listOf(StatRow("Stage selesai", "${prefs.queensCompletedStages.first().size} / 100"))
            TrackedGame.SHIKAKU -> listOf(StatRow("Stage selesai", "${prefs.shikakuCompletedStages.first().size} / 100"))
            TrackedGame.SOKOBAN -> listOf(StatRow("Stage selesai", "${prefs.sokobanCompletedStages.first().size} / 100"))
            TrackedGame.GAME_24 -> listOf(StatRow("Stage selesai", "${prefs.game24CompletedStages.first().size} / 100"))
            TrackedGame.SNAKE -> listOf(
                StatRow("Stage Tembus selesai", "${prefs.snakeCompletedStages(wraps = true).first().size} / 100"),
                StatRow("Stage Nabrak selesai", "${prefs.snakeCompletedStages(wraps = false).first().size} / 100")
            )
            TrackedGame.UNBLOCK -> listOf(StatRow("Stage selesai", "${prefs.unblockMeCompletedStages.first().size} / 100"))
            TrackedGame.SAND_BUS -> {
                val allCompleted = prefs.sandBusCompletedStages.first()
                val regularDone = allCompleted.count { it in 1..100 }
                val specialDone = com.ryan.minigames.game.sandbus.SandBusStages.SPECIAL_STAGE_IDS.count { it in allCompleted }
                listOf(
                    StatRow("Stage selesai", "$regularDone / 100"),
                    StatRow("Special Stage selesai", "$specialDone / ${com.ryan.minigames.game.sandbus.SandBusStages.SPECIAL_STAGE_IDS.size}"),
                    StatRow("Pemakaian slot tambahan", "${prefs.sandBusExtraSlotStages.first().size} stage"),
                    StatRow("Pemakaian booster", "${prefs.sandBusBoosterStages.first().size} stage")
                )
            }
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
    "EASY" to "Mudah", "Mudah" to "Mudah",
    "MEDIUM" to "Sedang", "Sedang" to "Sedang",
    "HARD" to "Sulit", "Sulit" to "Sulit",
    "EXPERT" to "Pakar", "MASTER" to "Master",
    "EXTREME" to "Ekstrem", "Ekstrem" to "Ekstrem",
    "BOSS" to "Boss", "Boss" to "Boss"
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
                TrackedGame.TIC_TAC_TOE, TrackedGame.MONOPOLY, TrackedGame.SNAKE, TrackedGame.MARBLE_ORBIT, TrackedGame.MEMORY_GRID,
                TrackedGame.SAND_BUS)) {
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

fun serializeFullStatsReport(report: FullGameStatsReport): String {
    val root = org.json.JSONObject()
    val sectionsArr = org.json.JSONArray()
    for (sec in report.sections) {
        val secObj = org.json.JSONObject()
        secObj.put("g", sec.game.name)
        secObj.put("c", sec.completed)
        val rowsArr = org.json.JSONArray()
        for (r in sec.rows) {
            rowsArr.put(org.json.JSONObject().put("l", r.label).put("v", r.value))
        }
        secObj.put("r", rowsArr)
        if (sec.groups.isNotEmpty()) {
            val groupsArr = org.json.JSONArray()
            for (gr in sec.groups) {
                val gObj = org.json.JSONObject().put("n", gr.name)
                val gRows = org.json.JSONArray()
                for (r in gr.rows) {
                    gRows.put(org.json.JSONObject().put("l", r.label).put("v", r.value))
                }
                gObj.put("r", gRows)
                groupsArr.put(gObj)
            }
            secObj.put("gr", groupsArr)
        }
        sectionsArr.put(secObj)
    }
    root.put("sections", sectionsArr)
    return root.toString()
}

fun deserializeFullStatsReport(
    json: String,
    username: String,
    displayName: String,
    streakDays: Int,
    isStreakActiveToday: Boolean
): FullGameStatsReport? {
    if (json.isBlank()) return null
    return try {
        val root = org.json.JSONObject(json)
        val sectionsArr = root.optJSONArray("sections") ?: return null
        val sections = mutableListOf<GameStatsSection>()
        for (i in 0 until sectionsArr.length()) {
            val secObj = sectionsArr.getJSONObject(i)
            val gameName = secObj.optString("g")
            val game = runCatching { TrackedGame.valueOf(gameName) }.getOrNull() ?: continue
            val completed = secObj.optInt("c", 0)
            val rows = mutableListOf<StatRow>()
            val rowsArr = secObj.optJSONArray("r")
            if (rowsArr != null) {
                for (j in 0 until rowsArr.length()) {
                    val rObj = rowsArr.getJSONObject(j)
                    rows.add(StatRow(rObj.optString("l"), rObj.optString("v")))
                }
            }
            val groups = mutableListOf<GameStatsGroup>()
            val groupsArr = secObj.optJSONArray("gr")
            if (groupsArr != null) {
                for (k in 0 until groupsArr.length()) {
                    val gObj = groupsArr.getJSONObject(k)
                    val gRows = mutableListOf<StatRow>()
                    val grArr = gObj.optJSONArray("r")
                    if (grArr != null) {
                        for (m in 0 until grArr.length()) {
                            val rObj = grArr.getJSONObject(m)
                            gRows.add(StatRow(rObj.optString("l"), rObj.optString("v")))
                        }
                    }
                    groups.add(GameStatsGroup(gObj.optString("n"), gRows))
                }
            }
            sections.add(GameStatsSection(game, completed, rows, groups))
        }
        FullGameStatsReport(username, displayName, streakDays, isStreakActiveToday, sections)
    } catch (_: Exception) {
        null
    }
}
