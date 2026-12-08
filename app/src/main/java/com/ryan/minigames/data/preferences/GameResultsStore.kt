package com.ryan.minigames.data.preferences

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.map
import org.json.JSONObject

enum class TrackedGame(val title: String, val color: Int, val modes: List<String> = emptyList()) {
    WORDLE("Wordle", 0xFFF1BA62.toInt()),
    SUDOKU("Sudoku Klasik", 0xFF82B1F1.toInt()),
    KILLER("Killer Sudoku", 0xFFC894E9.toInt()),
    MINES("Minesweeper", 0xFF99BF70.toInt()),
    BLOCK_PUZZLE("Block Puzzle", 0xFF9A9DF7.toInt()),
    BLOCK_BLAST("Block Blast", 0xFFEE93C5.toInt()),
    SAND("Sand Sorting", 0xFFECB083.toInt()),
    FLOW("Flow Free", 0xFFAA92EB.toInt()),
    HASHI("Hashi Bridges", 0xFF70C6C7.toInt()),
    UNBLOCK("Unblock Me", 0xFFCB9B63.toInt()),
    MAHJONG("Mahjong", 0xFF82C4A1.toInt()),
    TIC_TAC_TOE("Tic-Tac-Toe", 0xFFED8996.toInt()),
    BEAD_SORT("Bead Sort", 0xFFB9E4E8.toInt()),
    SNAKE("Snake", 0xFFAFDB83.toInt()),
    MARBLE_ORBIT("Marble Orbit", 0xFFC5B5EE.toInt()),
    NONOGRAM("Nonogram", 0xFF92D3C4.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    CIRCUIT_ROTATE("Circuit Rotate", 0xFF83DCD9.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    MEMORY_GRID("Memory Grid", 0xFFCCB2F2.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    CARD_MEMORY("Cocokkan Kartu", 0xFFF6BCAD.toInt(), listOf("Sedang (20 kartu)", "Sulit (28 kartu)")),
    LIGHTS_OUT("Lights Out", 0xFFF2CC76.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    QUEENS("Queens", 0xFFD2B9EE.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    SHIKAKU("Shikaku", 0xFFB7DDF1.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    SOKOBAN("Sokoban", 0xFFE0AB7D.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    HANOI("Tower of Hanoi", 0xFFF4AF9B.toInt(), listOf("Mudah (3 cakram)", "Sedang (4 cakram)", "Sulit (5 cakram)")),
    GAME_24("Game 24", 0xFFB9C7F3.toInt(), listOf("Mudah", "Sedang", "Sulit")),
    FLAPPY_DODGER("Flappy Dodger", 0xFF9CDDD3.toInt(), listOf("Endless")),
    DINO_RUNNER("Dino Endless Runner", 0xFFC7A8E1.toInt(), listOf("Endless")),
    FRUIT_SLICER("Fruit Slicer", 0xFFF5BD82.toInt(), listOf("Mudah", "Sulit"))
}

enum class RoundOutcome { WON, LOST, DRAW, FINISHED }

enum class RoundMetric { SECONDS, MOVES, SCORE, LINES, COMBO, MISTAKES, HINTS, COVERAGE, PAIRS, PLACED, FRUIT, MARBLES, OBSTACLES, BOMBS }

data class MetricTotals(val total: Long, val maximum: Long, val fastestWin: Long?) {
    fun add(value: Long, won: Boolean) = MetricTotals(
        total + value, maxOf(maximum, value),
        if (won) minOf(fastestWin ?: value, value) else fastestWin
    )
}

data class RoundTotals(
    val outcomes: Map<RoundOutcome, Int> = emptyMap(),
    val metrics: Map<RoundMetric, MetricTotals> = emptyMap()
) {
    val played get() = outcomes.values.sum()
    fun count(outcome: RoundOutcome) = outcomes[outcome] ?: 0

    fun add(outcome: RoundOutcome, values: Map<RoundMetric, Long>): RoundTotals = RoundTotals(
        outcomes + (outcome to count(outcome) + 1),
        metrics + values.mapValues { (metric, value) ->
            (metrics[metric] ?: MetricTotals(0, 0, null)).add(value, outcome == RoundOutcome.WON)
        }
    )

    fun combine(other: RoundTotals): RoundTotals = RoundTotals(
        RoundOutcome.entries.associateWith { count(it) + other.count(it) },
        (metrics.keys + other.metrics.keys).associateWith { metric ->
            val first = metrics[metric] ?: MetricTotals(0, 0, null)
            val second = other.metrics[metric] ?: MetricTotals(0, 0, null)
            MetricTotals(first.total + second.total, maxOf(first.maximum, second.maximum),
                listOfNotNull(first.fastestWin, second.fastestWin).minOrNull())
        }
    )
}

class GameResultsStore(private val preferences: DataStore<Preferences>) {
    val totals = preferences.data.map { prefs ->
        TrackedGame.entries.associateWith { game ->
            val stored = read(prefs[resultKey(game)])
            stored.keys().asSequence().associateWith { readTotals(stored.getJSONObject(it)) }
        }
    }

    suspend fun record(
        game: TrackedGame,
        outcome: RoundOutcome,
        mode: String = "",
        metrics: Map<RoundMetric, Long> = emptyMap(),
        resultId: String? = null
    ) {
        preferences.edit { update(it, game, outcome, mode, metrics, resultId) }
    }

    internal fun update(
        prefs: androidx.datastore.preferences.core.MutablePreferences,
        game: TrackedGame,
        outcome: RoundOutcome,
        mode: String = "",
        metrics: Map<RoundMetric, Long> = emptyMap(),
        resultId: String? = null
    ) {
        if (resultId != null) {
            val seenKey = stringSetPreferencesKey("round_result_ids_${game.name}")
            val seen = prefs[seenKey].orEmpty()
            if (resultId in seen) return
            prefs[seenKey] = seen + resultId
        }

        val key = resultKey(game)
        val allModes = read(prefs[key])
        val totals = readTotals(allModes.optJSONObject(mode) ?: JSONObject()).add(outcome, metrics)
        val modeJson = JSONObject()
        totals.outcomes.forEach { (result, count) -> modeJson.put(result.name, count) }
        val metricsJson = JSONObject()
        for ((metric, value) in totals.metrics) {
            metricsJson.put(metric.name, JSONObject()
                .put("total", value.total).put("max", value.maximum)
                .put("winMin", value.fastestWin ?: JSONObject.NULL))
        }
        allModes.put(mode, modeJson.put("metrics", metricsJson))
        prefs[key] = allModes.toString()
    }

    private fun resultKey(game: TrackedGame) = stringPreferencesKey("round_totals_${game.name}")

    private fun read(raw: String?): JSONObject = try {
        if (raw == null) JSONObject() else JSONObject(raw)
    } catch (_: org.json.JSONException) {
        JSONObject()
    }

    private fun readTotals(mode: JSONObject): RoundTotals {
        val metrics = mode.optJSONObject("metrics")
        return RoundTotals(
            outcomes = RoundOutcome.entries.associateWith { mode.optInt(it.name) },
            metrics = RoundMetric.entries.mapNotNull { key ->
                val item = metrics?.optJSONObject(key.name) ?: return@mapNotNull null
                val best = if (item.isNull("winMin")) null else item.optLong("winMin")
                key to MetricTotals(item.optLong("total"), item.optLong("max"), best)
            }.toMap()
        )
    }
}
