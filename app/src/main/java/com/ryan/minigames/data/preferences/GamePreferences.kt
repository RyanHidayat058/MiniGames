package com.ryan.minigames.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.firstOrNull
import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "game_preferences")

data class UserSession(
    val userId: String,
    val username: String,
    val displayName: String
)

class GamePreferences(private val context: Context) {
    val gameResults = GameResultsStore(context.dataStore)
    internal val chatNotifications = ChatNotificationStore(context.dataStore)

    internal fun arcadeSaves(game: TrackedGame, modes: IntRange): Flow<Map<Int, String>> =
        context.dataStore.data.map { prefs ->
            modes.mapNotNull { mode -> prefs[arcadeSaveKey(game, mode)]?.let { mode to it } }.toMap()
        }.distinctUntilChanged()

    internal suspend fun saveArcadeRound(game: TrackedGame, mode: Int, snapshot: String) {
        context.dataStore.edit { it[arcadeSaveKey(game, mode)] = snapshot }
    }

    internal suspend fun finishArcadeRound(
        game: TrackedGame, mode: Int, modeLabel: String, outcome: RoundOutcome, metrics: Map<RoundMetric, Long>
    ) {
        context.dataStore.edit { prefs ->
            prefs.remove(arcadeSaveKey(game, mode))
            gameResults.update(prefs, game, outcome, modeLabel, metrics)
        }
    }

    private fun arcadeSaveKey(game: TrackedGame, mode: Int): Preferences.Key<String> {
        // The classic card decks used slots 0 and 2 before the menu was simplified.
        val slot = if (game == TrackedGame.CARD_MEMORY) mode * 2 else mode
        return stringPreferencesKey("arcade_save_${game.name}_$slot")
    }

    companion object {
        val KEY_WORDLE_LANG = stringPreferencesKey("wordle_lang")
        val KEY_WORDLE_LENGTH = intPreferencesKey("wordle_length")
        val KEY_SUDOKU_DIFF = stringPreferencesKey("sudoku_diff")
        val KEY_STREAK_COUNT = intPreferencesKey("daily_streak_count")
        val KEY_LAST_COMPLETED_DATE = stringPreferencesKey("last_completed_date")
        private val KEY_STREAK_COVERED_DATE = stringPreferencesKey("streak_covered_date")
        private val KEY_STREAK_RECOVERY_COUNT = intPreferencesKey("streak_recovery_count")
        private val KEY_STREAK_RECOVERY_ENDED = stringPreferencesKey("streak_recovery_ended")
        private val KEY_STREAK_RESTORE_MONTH = stringPreferencesKey("streak_restore_month")
        private val KEY_STREAK_RESTORES_USED = intPreferencesKey("streak_restores_used")
        val KEY_USER_ID = stringPreferencesKey("user_id")
        val KEY_USERNAME = stringPreferencesKey("user_username")
        val KEY_DISPLAY_NAME = stringPreferencesKey("user_display_name")
        val KEY_BLOCK_BLAST_BEST_SCORE = intPreferencesKey("block_blast_best_score")
        val KEY_SAND_SORT_LEVEL = intPreferencesKey("sand_sort_level")
        val KEY_AVATAR_PATH = stringPreferencesKey("user_avatar_path")
        val KEY_BLOCK_BLAST_SAVED_STATE = stringPreferencesKey("block_blast_saved_state")
        val KEY_SAND_SORT_SAVED_STATE = stringPreferencesKey("sand_sort_saved_state")
        val KEY_MINESWEEPER_SAVED_STATE = stringPreferencesKey("minesweeper_saved_state")
        val KEY_MINESWEEPER_DIFF = stringPreferencesKey("minesweeper_diff")
        val KEY_MINESWEEPER_GAMES_WON = intPreferencesKey("minesweeper_games_won")

        // 6 New Games Keys
        val KEY_UNBLOCK_ME_SAVED_STATE = stringPreferencesKey("unblock_me_saved_state")
        val KEY_UNBLOCK_ME_LEVEL = intPreferencesKey("unblock_me_level")

        val KEY_FLOW_FREE_SAVED_STATE = stringPreferencesKey("flow_free_saved_state")
        val KEY_FLOW_FREE_LEVEL = intPreferencesKey("flow_free_level")

        val KEY_HASHI_SAVED_STATE = stringPreferencesKey("hashi_saved_state")
        val KEY_HASHI_LEVEL = intPreferencesKey("hashi_level")
        val KEY_HASHI_DIFF = stringPreferencesKey("hashi_diff")
        val KEY_HASHI_WINS_EASY = intPreferencesKey("hashi_wins_easy")
        val KEY_HASHI_WINS_MEDIUM = intPreferencesKey("hashi_wins_medium")
        val KEY_HASHI_WINS_HARD = intPreferencesKey("hashi_wins_hard")

        val KEY_SFX_VOLUME = floatPreferencesKey("audio_sfx_volume")
        val KEY_BGM_VOLUME = floatPreferencesKey("audio_bgm_volume")
        val KEY_SFX_MUTED = booleanPreferencesKey("audio_sfx_muted")
        val KEY_BGM_MUTED = booleanPreferencesKey("audio_bgm_muted")

        val KEY_CIRCUIT_HIGHEST_UNLOCKED = intPreferencesKey("circuit_highest_unlocked")
        val KEY_CIRCUIT_COMPLETED_STAGES = stringSetPreferencesKey("circuit_completed_stages")
        val KEY_CIRCUIT_SAVED_STATE = stringPreferencesKey("circuit_saved_state")

        val KEY_FLOW_FREE_HIGHEST_UNLOCKED = intPreferencesKey("flow_free_highest_unlocked")
        val KEY_FLOW_FREE_COMPLETED_STAGES = stringSetPreferencesKey("flow_free_completed_stages")

        val KEY_GAME24_HIGHEST_UNLOCKED = intPreferencesKey("game24_highest_unlocked")
        val KEY_GAME24_COMPLETED_STAGES = stringSetPreferencesKey("game24_completed_stages")
        val KEY_GAME24_SAVED_STATE = stringPreferencesKey("game24_saved_state")

        val KEY_HASHI_HIGHEST_UNLOCKED = intPreferencesKey("hashi_highest_unlocked")
        val KEY_HASHI_COMPLETED_STAGES = stringSetPreferencesKey("hashi_completed_stages")

        val KEY_MAHJONG_SAVED_STATE = stringPreferencesKey("mahjong_saved_state")
        val KEY_MAHJONG_LEVEL = intPreferencesKey("mahjong_level")

        val KEY_KILLER_SUDOKU_SAVED_STATE = stringPreferencesKey("killer_sudoku_saved_state")
        val KEY_BEAD_SORT_SAVED_STATE = stringPreferencesKey("bead_sort_saved_state")
        val KEY_BEAD_SORT_HIGHEST_UNLOCKED = intPreferencesKey("bead_sort_highest_unlocked")
        val KEY_BEAD_SORT_COMPLETED_STAGES = stringSetPreferencesKey("bead_sort_completed_stages")
        val KEY_BEAD_SORT_V2_RESET_DONE = booleanPreferencesKey("bead_sort_v2_reset_done")

        // Killer Sudoku Stats
        val KEY_KILLER_SUDOKU_WINS_EASY = intPreferencesKey("killer_sudoku_wins_easy")
        val KEY_KILLER_SUDOKU_WINS_MEDIUM = intPreferencesKey("killer_sudoku_wins_medium")
        val KEY_KILLER_SUDOKU_WINS_HARD = intPreferencesKey("killer_sudoku_wins_hard")
        val KEY_KILLER_SUDOKU_BEST_TIME_EASY = longPreferencesKey("killer_sudoku_best_time_easy")
        val KEY_KILLER_SUDOKU_BEST_TIME_MEDIUM = longPreferencesKey("killer_sudoku_best_time_medium")

        // Chat & Stickers
        val KEY_LAST_SEEN_CHAT_TIMESTAMP = longPreferencesKey("last_seen_chat_timestamp")
        val KEY_FAVORITE_STICKERS = stringSetPreferencesKey("favorite_stickers_set")
        val KEY_CUSTOM_STICKERS = stringSetPreferencesKey("my_custom_stickers_set")
        val KEY_KILLER_SUDOKU_BEST_TIME_HARD = longPreferencesKey("killer_sudoku_best_time_hard")

        // Minesweeper Detailed Stats
        val KEY_MINESWEEPER_WINS_EASY = intPreferencesKey("minesweeper_wins_easy")
        val KEY_MINESWEEPER_WINS_MEDIUM = intPreferencesKey("minesweeper_wins_medium")
        val KEY_MINESWEEPER_WINS_HARD = intPreferencesKey("minesweeper_wins_hard")
        val KEY_MINESWEEPER_BEST_TIME_EASY = longPreferencesKey("minesweeper_best_time_easy")
        val KEY_MINESWEEPER_BEST_TIME_MEDIUM = longPreferencesKey("minesweeper_best_time_medium")
        val KEY_MINESWEEPER_BEST_TIME_HARD = longPreferencesKey("minesweeper_best_time_hard")
    }

    val userAvatarPath: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_AVATAR_PATH]
    }

    suspend fun saveAvatarPath(path: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_AVATAR_PATH] = path
        }
    }

    val userSession: Flow<UserSession?> = context.dataStore.data.map { prefs ->
        val uid = prefs[KEY_USER_ID]
        val username = prefs[KEY_USERNAME]
        if (!uid.isNullOrEmpty() && !username.isNullOrEmpty()) {
            UserSession(
                userId = uid,
                username = username,
                displayName = prefs[KEY_DISPLAY_NAME] ?: username
            )
        } else {
            null
        }
    }

    suspend fun saveUserSession(userId: String, username: String, displayName: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_USER_ID] = userId
            prefs[KEY_USERNAME] = username
            prefs[KEY_DISPLAY_NAME] = displayName
        }
    }

    suspend fun clearUserSession() {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_USER_ID)
            prefs.remove(KEY_USERNAME)
            prefs.remove(KEY_DISPLAY_NAME)
            prefs.remove(KEY_AVATAR_PATH)
            prefs.remove(KEY_LAST_SEEN_CHAT_TIMESTAMP)
        }
    }

    suspend fun resetStreak() = saveStreakState(StreakState())

    suspend fun saveStreakState(state: StreakState) {
        context.dataStore.edit { it.writeStreak(state) }
    }

    private fun Preferences.readStreak(): StreakState = StreakState.decode(
        count = this[KEY_STREAK_COUNT] ?: 0,
        lastCompleted = this[KEY_LAST_COMPLETED_DATE],
        coveredThrough = this[KEY_STREAK_COVERED_DATE],
        recoveryCount = this[KEY_STREAK_RECOVERY_COUNT] ?: 0,
        recoveryEnded = this[KEY_STREAK_RECOVERY_ENDED],
        restoreMonth = this[KEY_STREAK_RESTORE_MONTH],
        restoresUsed = this[KEY_STREAK_RESTORES_USED] ?: 0
    )

    private fun MutablePreferences.writeStreak(state: StreakState) {
        this[KEY_STREAK_COUNT] = state.count
        this[KEY_LAST_COMPLETED_DATE] = state.lastCompleted?.toString().orEmpty()
        this[KEY_STREAK_COVERED_DATE] = state.coveredThrough?.toString().orEmpty()
        this[KEY_STREAK_RECOVERY_COUNT] = state.recovery?.count ?: 0
        this[KEY_STREAK_RECOVERY_ENDED] = state.recovery?.endedOn?.toString().orEmpty()
        this[KEY_STREAK_RESTORE_MONTH] = state.restoreMonth?.toString().orEmpty()
        this[KEY_STREAK_RESTORES_USED] = state.restoresUsed
    }

    val streakState: Flow<StreakState> = context.dataStore.data.map { it.readStreak() }

    private val localDates = flow {
        while (true) {
            val now = ZonedDateTime.now()
            val today = now.toLocalDate()
            emit(today)
            val tomorrow = today.plusDays(1).atStartOfDay(now.zone)
            delay(Duration.between(now, tomorrow).toMillis().coerceIn(1L, 60_000L))
        }
    }.distinctUntilChanged()

    val streakInfo: Flow<StreakInfo> = streakState.combine(localDates) { state, today -> state.info(today) }
        .distinctUntilChanged()

    suspend fun recordDailyCompletion() {
        context.dataStore.edit { prefs ->
            val state = prefs.readStreak()
            val completed = state.completeDay(LocalDate.now())
            if (completed != state) prefs.writeStreak(completed)
        }
    }

    suspend fun restoreStreak(): Boolean {
        var didRestore = false
        context.dataStore.edit { prefs ->
            val state = prefs.readStreak()
            val restored = state.restore(LocalDate.now())
            if (restored != state) {
                prefs.writeStreak(restored)
                didRestore = true
            }
        }
        return didRestore
    }

    val wordleLanguage: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_WORDLE_LANG] ?: "id"
    }

    val wordleWordLength: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_WORDLE_LENGTH] ?: 5
    }

    val sudokuDifficulty: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_SUDOKU_DIFF] ?: "MEDIUM"
    }

    suspend fun saveWordleConfig(language: String, length: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_WORDLE_LANG] = language
            prefs[KEY_WORDLE_LENGTH] = length
        }
    }

    suspend fun saveSudokuDifficulty(difficulty: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SUDOKU_DIFF] = difficulty
        }
    }

    val blockBlastBestScore: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_BLOCK_BLAST_BEST_SCORE] ?: 0
    }

    suspend fun saveBlockBlastBestScore(score: Int) {
        context.dataStore.edit { prefs ->
            val currentBest = prefs[KEY_BLOCK_BLAST_BEST_SCORE] ?: 0
            if (score > currentBest) {
                prefs[KEY_BLOCK_BLAST_BEST_SCORE] = score
            }
        }
    }

    val sandSortLevel: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_SAND_SORT_LEVEL] ?: 1
    }

    suspend fun saveSandSortLevel(level: Int) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SAND_SORT_LEVEL] = level
        }
    }

    val blockBlastSavedState: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_BLOCK_BLAST_SAVED_STATE]
    }

    suspend fun saveBlockBlastSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) {
                prefs[KEY_BLOCK_BLAST_SAVED_STATE] = stateJson
            } else {
                prefs.remove(KEY_BLOCK_BLAST_SAVED_STATE)
            }
        }
    }

    val sandSortSavedState: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_SAND_SORT_SAVED_STATE]
    }

    suspend fun saveSandSortSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) {
                prefs[KEY_SAND_SORT_SAVED_STATE] = stateJson
            } else {
                prefs.remove(KEY_SAND_SORT_SAVED_STATE)
            }
        }
    }

    val minesweeperDifficulty: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_MINESWEEPER_DIFF] ?: "MEDIUM"
    }

    suspend fun saveMinesweeperDifficulty(diff: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_MINESWEEPER_DIFF] = diff
        }
    }

    val minesweeperSavedState: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_MINESWEEPER_SAVED_STATE]
    }

    suspend fun saveMinesweeperSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) {
                prefs[KEY_MINESWEEPER_SAVED_STATE] = stateJson
            } else {
                prefs.remove(KEY_MINESWEEPER_SAVED_STATE)
            }
        }
    }

    val minesweeperGamesWon: Flow<Int> = context.dataStore.data.map { prefs ->
        prefs[KEY_MINESWEEPER_GAMES_WON] ?: 0
    }

    suspend fun incrementMinesweeperGamesWon() {
        context.dataStore.edit { prefs ->
            val count = prefs[KEY_MINESWEEPER_GAMES_WON] ?: 0
            prefs[KEY_MINESWEEPER_GAMES_WON] = count + 1
        }
    }

    // Unblock Me
    val unblockMeSavedState: Flow<String?> = context.dataStore.data.map { it[KEY_UNBLOCK_ME_SAVED_STATE] }
    suspend fun saveUnblockMeProgress(level: Int, stateJson: String?) {
        context.dataStore.edit { prefs ->
            prefs[KEY_UNBLOCK_ME_LEVEL] = level
            if (stateJson != null) prefs[KEY_UNBLOCK_ME_SAVED_STATE] = stateJson
            else prefs.remove(KEY_UNBLOCK_ME_SAVED_STATE)
        }
    }
    val unblockMeLevel: Flow<Int> = context.dataStore.data.map { it[KEY_UNBLOCK_ME_LEVEL] ?: 1 }

    // Flow Free
    val flowFreeSavedState: Flow<String?> = context.dataStore.data.map { it[KEY_FLOW_FREE_SAVED_STATE] }
    suspend fun saveFlowFreeSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) prefs[KEY_FLOW_FREE_SAVED_STATE] = stateJson
            else prefs.remove(KEY_FLOW_FREE_SAVED_STATE)
        }
    }
    val flowFreeLevel: Flow<Int> = context.dataStore.data.map { it[KEY_FLOW_FREE_LEVEL] ?: 1 }
    suspend fun saveFlowFreeLevel(level: Int) {
        context.dataStore.edit { it[KEY_FLOW_FREE_LEVEL] = level }
    }

    // Bead Sort
    val beadSortSavedState: Flow<String?> = context.dataStore.data.map { it[KEY_BEAD_SORT_SAVED_STATE] }
    val beadSortHighestUnlocked: Flow<Int> = context.dataStore.data.map { it[KEY_BEAD_SORT_HIGHEST_UNLOCKED] ?: 1 }
    val beadSortCompletedStages: Flow<Set<Int>> = context.dataStore.data.map { prefs ->
        prefs[KEY_BEAD_SORT_COMPLETED_STAGES]?.mapNotNull { it.toIntOrNull() }?.toSet() ?: emptySet()
    }

    suspend fun saveBeadSortSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) prefs[KEY_BEAD_SORT_SAVED_STATE] = stateJson
            else prefs.remove(KEY_BEAD_SORT_SAVED_STATE)
        }
    }

    suspend fun saveBeadSortCompletedStage(stage: Int) {
        context.dataStore.edit { prefs ->
            val currentCompleted = prefs[KEY_BEAD_SORT_COMPLETED_STAGES]?.toMutableSet() ?: mutableSetOf()
            currentCompleted.add(stage.toString())
            prefs[KEY_BEAD_SORT_COMPLETED_STAGES] = currentCompleted

            val currentHighest = prefs[KEY_BEAD_SORT_HIGHEST_UNLOCKED] ?: 1
            if (stage >= currentHighest) {
                prefs[KEY_BEAD_SORT_HIGHEST_UNLOCKED] = (stage + 1).coerceAtMost(100)
            }
        }
    }

    suspend fun resetBeadSortProgressToStageOneOnce() {
        context.dataStore.edit { prefs ->
            if (prefs[KEY_BEAD_SORT_V2_RESET_DONE] != true) {
                prefs.remove(KEY_BEAD_SORT_SAVED_STATE)
                prefs[KEY_BEAD_SORT_HIGHEST_UNLOCKED] = 1
                prefs[KEY_BEAD_SORT_COMPLETED_STAGES] = emptySet()
                prefs[KEY_BEAD_SORT_V2_RESET_DONE] = true
            }
        }
    }

    // Hashi (Bridges)
    val hashiSavedState: Flow<String?> = context.dataStore.data.map { it[KEY_HASHI_SAVED_STATE] }
    suspend fun saveHashiSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) prefs[KEY_HASHI_SAVED_STATE] = stateJson
            else prefs.remove(KEY_HASHI_SAVED_STATE)
        }
    }
    val hashiLevel: Flow<Int> = context.dataStore.data.map { it[KEY_HASHI_LEVEL] ?: 1 }
    suspend fun saveHashiLevel(level: Int) {
        context.dataStore.edit { it[KEY_HASHI_LEVEL] = level }
    }

    val hashiDifficulty: Flow<String> = context.dataStore.data.map { prefs ->
        prefs[KEY_HASHI_DIFF] ?: "MEDIUM"
    }

    suspend fun saveHashiDifficulty(diff: String) {
        context.dataStore.edit { prefs ->
            prefs[KEY_HASHI_DIFF] = diff
        }
    }

    suspend fun recordHashiWin(diff: String, bridges: Long) {
        val key = when (diff.uppercase()) {
            "EASY" -> KEY_HASHI_WINS_EASY
            "HARD" -> KEY_HASHI_WINS_HARD
            else -> KEY_HASHI_WINS_MEDIUM
        }
        context.dataStore.edit { prefs ->
            gameResults.update(prefs, TrackedGame.HASHI, RoundOutcome.WON, diff,
                mapOf(RoundMetric.PLACED to bridges))
            val cur = prefs[key] ?: 0
            prefs[key] = cur + 1
        }
    }

    fun getHashiWins(diff: String): Flow<Int> = context.dataStore.data.map { prefs ->
        val key = when (diff.uppercase()) {
            "EASY" -> KEY_HASHI_WINS_EASY
            "HARD" -> KEY_HASHI_WINS_HARD
            else -> KEY_HASHI_WINS_MEDIUM
        }
        prefs[key] ?: 0
    }

    // Mahjong Solitaire
    val mahjongSavedState: Flow<String?> = context.dataStore.data.map { it[KEY_MAHJONG_SAVED_STATE] }
    suspend fun saveMahjongSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) prefs[KEY_MAHJONG_SAVED_STATE] = stateJson
            else prefs.remove(KEY_MAHJONG_SAVED_STATE)
        }
    }
    val mahjongLevel: Flow<Int> = context.dataStore.data.map { it[KEY_MAHJONG_LEVEL] ?: 1 }
    suspend fun saveMahjongLevel(level: Int) {
        context.dataStore.edit { it[KEY_MAHJONG_LEVEL] = level }
    }

    suspend fun finishMahjongRound(nextLevel: Int, pairs: Int) {
        context.dataStore.edit { prefs ->
            prefs.remove(KEY_MAHJONG_SAVED_STATE)
            prefs[KEY_MAHJONG_LEVEL] = nextLevel
            prefs.writeStreak(prefs.readStreak().completeDay(LocalDate.now()))
            gameResults.update(prefs, TrackedGame.MAHJONG, RoundOutcome.WON,
                metrics = mapOf(RoundMetric.PAIRS to pairs.toLong()))
        }
    }

    // Killer Sudoku
    val killerSudokuSavedState: Flow<String?> = context.dataStore.data.map { it[KEY_KILLER_SUDOKU_SAVED_STATE] }
    suspend fun saveKillerSudokuSavedState(stateJson: String?) {
        context.dataStore.edit { prefs ->
            if (stateJson != null) prefs[KEY_KILLER_SUDOKU_SAVED_STATE] = stateJson
            else prefs.remove(KEY_KILLER_SUDOKU_SAVED_STATE)
        }
    }

    suspend fun recordKillerSudokuWin(difficulty: String, timeSeconds: Long, mistakes: Long, hints: Long) {
        val winKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_KILLER_SUDOKU_WINS_EASY
            "HARD" -> KEY_KILLER_SUDOKU_WINS_HARD
            else -> KEY_KILLER_SUDOKU_WINS_MEDIUM
        }
        val bestKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_KILLER_SUDOKU_BEST_TIME_EASY
            "HARD" -> KEY_KILLER_SUDOKU_BEST_TIME_HARD
            else -> KEY_KILLER_SUDOKU_BEST_TIME_MEDIUM
        }
        context.dataStore.edit { prefs ->
            gameResults.update(prefs, TrackedGame.KILLER, RoundOutcome.WON, difficulty,
                mapOf(RoundMetric.SECONDS to timeSeconds, RoundMetric.MISTAKES to mistakes, RoundMetric.HINTS to hints))
            val curWins = prefs[winKey] ?: 0
            prefs[winKey] = curWins + 1

            val curBest = prefs[bestKey]
            if (curBest == null || timeSeconds < curBest) {
                prefs[bestKey] = timeSeconds
            }
        }
    }

    fun getKillerSudokuWins(difficulty: String): Flow<Int> = context.dataStore.data.map { prefs ->
        val winKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_KILLER_SUDOKU_WINS_EASY
            "HARD" -> KEY_KILLER_SUDOKU_WINS_HARD
            else -> KEY_KILLER_SUDOKU_WINS_MEDIUM
        }
        prefs[winKey] ?: 0
    }

    fun getKillerSudokuBestTime(difficulty: String): Flow<Long?> = context.dataStore.data.map { prefs ->
        val bestKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_KILLER_SUDOKU_BEST_TIME_EASY
            "HARD" -> KEY_KILLER_SUDOKU_BEST_TIME_HARD
            else -> KEY_KILLER_SUDOKU_BEST_TIME_MEDIUM
        }
        prefs[bestKey]
    }

    // Minesweeper Detailed Stats
    suspend fun recordMinesweeperWin(difficulty: String, timeSeconds: Long) {
        val winKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_MINESWEEPER_WINS_EASY
            "HARD" -> KEY_MINESWEEPER_WINS_HARD
            else -> KEY_MINESWEEPER_WINS_MEDIUM
        }
        val bestKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_MINESWEEPER_BEST_TIME_EASY
            "HARD" -> KEY_MINESWEEPER_BEST_TIME_HARD
            else -> KEY_MINESWEEPER_BEST_TIME_MEDIUM
        }
        context.dataStore.edit { prefs ->
            gameResults.update(prefs, TrackedGame.MINES, RoundOutcome.WON, difficulty,
                mapOf(RoundMetric.SECONDS to timeSeconds))
            val curWins = prefs[winKey] ?: 0
            prefs[winKey] = curWins + 1

            val curBest = prefs[bestKey]
            if (curBest == null || timeSeconds < curBest) {
                prefs[bestKey] = timeSeconds
            }
        }
    }

    fun getMinesweeperWins(difficulty: String): Flow<Int> = context.dataStore.data.map { prefs ->
        val winKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_MINESWEEPER_WINS_EASY
            "HARD" -> KEY_MINESWEEPER_WINS_HARD
            else -> KEY_MINESWEEPER_WINS_MEDIUM
        }
        prefs[winKey] ?: 0
    }

    fun getMinesweeperBestTime(difficulty: String): Flow<Long?> = context.dataStore.data.map { prefs ->
        val bestKey = when (difficulty.uppercase()) {
            "EASY" -> KEY_MINESWEEPER_BEST_TIME_EASY
            "HARD" -> KEY_MINESWEEPER_BEST_TIME_HARD
            else -> KEY_MINESWEEPER_BEST_TIME_MEDIUM
        }
        prefs[bestKey]
    }

    // Chat Notification & Stickers
    val favoriteStickers: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_FAVORITE_STICKERS] ?: emptySet<String>()
    }

    suspend fun toggleFavoriteSticker(stickerCode: String): Boolean {
        var isFav = false
        context.dataStore.edit { prefs ->
            val set = (prefs[KEY_FAVORITE_STICKERS] ?: emptySet<String>()).toMutableSet()
            if (set.contains(stickerCode)) {
                set.remove(stickerCode)
                isFav = false
            } else {
                set.add(stickerCode)
                isFav = true
            }
            prefs[KEY_FAVORITE_STICKERS] = set
        }
        return isFav
    }

    suspend fun isStickerFavorited(stickerCode: String): Boolean {
        val set = context.dataStore.data.map { it[KEY_FAVORITE_STICKERS] ?: emptySet<String>() }.firstOrNull() ?: emptySet<String>()
        return set.contains(stickerCode)
    }

    val customStickers: Flow<Set<String>> = context.dataStore.data.map { prefs ->
        prefs[KEY_CUSTOM_STICKERS] ?: emptySet<String>()
    }

    suspend fun addCustomSticker(stickerCode: String) {
        context.dataStore.edit { prefs ->
            val set = (prefs[KEY_CUSTOM_STICKERS] ?: emptySet<String>()).toMutableSet()
            set.add(stickerCode)
            prefs[KEY_CUSTOM_STICKERS] = set
        }
    }

    // Audio Settings
    val sfxVolume: Flow<Float> = context.dataStore.data.map { prefs ->
        (prefs[KEY_SFX_VOLUME] ?: 0.85f).coerceIn(0f, 1f)
    }

    val bgmVolume: Flow<Float> = context.dataStore.data.map { prefs ->
        (prefs[KEY_BGM_VOLUME] ?: 0.55f).coerceIn(0f, 1f)
    }

    val sfxMuted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_SFX_MUTED] ?: false
    }

    val bgmMuted: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[KEY_BGM_MUTED] ?: false
    }

    suspend fun setSfxVolume(volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SFX_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setBgmVolume(volume: Float) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BGM_VOLUME] = volume.coerceIn(0f, 1f)
        }
    }

    suspend fun setSfxMuted(muted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_SFX_MUTED] = muted
        }
    }

    suspend fun setBgmMuted(muted: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[KEY_BGM_MUTED] = muted
        }
    }

    // Circuit Rotate 100-Stage Progress & Save
    val circuitHighestUnlocked: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_CIRCUIT_HIGHEST_UNLOCKED] ?: 1).coerceIn(1, 100)
    }

    val circuitCompletedStages: Flow<Set<Int>> = context.dataStore.data.map { prefs ->
        (prefs[KEY_CIRCUIT_COMPLETED_STAGES] ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    val circuitSavedState: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_CIRCUIT_SAVED_STATE]
    }

    suspend fun saveCircuitSavedState(json: String?) {
        context.dataStore.edit { prefs ->
            if (json.isNullOrEmpty()) {
                prefs.remove(KEY_CIRCUIT_SAVED_STATE)
            } else {
                prefs[KEY_CIRCUIT_SAVED_STATE] = json
            }
        }
    }

    suspend fun saveCircuitCompletedStage(stageNumber: Int) {
        val validStage = stageNumber.coerceIn(1, 100)
        context.dataStore.edit { prefs ->
            val currentCompleted = (prefs[KEY_CIRCUIT_COMPLETED_STAGES] ?: emptySet()).toMutableSet()
            currentCompleted.add(validStage.toString())
            prefs[KEY_CIRCUIT_COMPLETED_STAGES] = currentCompleted

            val currentHighest = prefs[KEY_CIRCUIT_HIGHEST_UNLOCKED] ?: 1
            val nextUnlocked = (validStage + 1).coerceAtMost(100)
            if (nextUnlocked > currentHighest) {
                prefs[KEY_CIRCUIT_HIGHEST_UNLOCKED] = nextUnlocked
            }
        }
    }

    // Flow Free 100-Stage Progress
    val flowFreeHighestUnlocked: Flow<Int> = context.dataStore.data.map { prefs ->
        val legacyLevel = prefs[KEY_FLOW_FREE_LEVEL] ?: 1
        maxOf(prefs[KEY_FLOW_FREE_HIGHEST_UNLOCKED] ?: 1, legacyLevel).coerceIn(1, 100)
    }

    val flowFreeCompletedStages: Flow<Set<Int>> = context.dataStore.data.map { prefs ->
        (prefs[KEY_FLOW_FREE_COMPLETED_STAGES] ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    suspend fun saveFlowFreeCompletedStage(stageNumber: Int) {
        val validStage = stageNumber.coerceIn(1, 100)
        context.dataStore.edit { prefs ->
            val currentCompleted = (prefs[KEY_FLOW_FREE_COMPLETED_STAGES] ?: emptySet()).toMutableSet()
            currentCompleted.add(validStage.toString())
            prefs[KEY_FLOW_FREE_COMPLETED_STAGES] = currentCompleted

            val currentHighest = prefs[KEY_FLOW_FREE_HIGHEST_UNLOCKED] ?: 1
            val nextUnlocked = (validStage + 1).coerceAtMost(100)
            if (nextUnlocked > currentHighest) {
                prefs[KEY_FLOW_FREE_HIGHEST_UNLOCKED] = nextUnlocked
                prefs[KEY_FLOW_FREE_LEVEL] = nextUnlocked
            }
        }
    }

    // Game 24 100-Stage Progress & Save
    val game24HighestUnlocked: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_GAME24_HIGHEST_UNLOCKED] ?: 1).coerceIn(1, 100)
    }

    val game24CompletedStages: Flow<Set<Int>> = context.dataStore.data.map { prefs ->
        (prefs[KEY_GAME24_COMPLETED_STAGES] ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    val game24SavedState: Flow<String?> = context.dataStore.data.map { prefs ->
        prefs[KEY_GAME24_SAVED_STATE]
    }

    suspend fun saveGame24SavedState(json: String?) {
        context.dataStore.edit { prefs ->
            if (json.isNullOrEmpty()) {
                prefs.remove(KEY_GAME24_SAVED_STATE)
            } else {
                prefs[KEY_GAME24_SAVED_STATE] = json
            }
        }
    }

    suspend fun saveGame24CompletedStage(stageNumber: Int) {
        val validStage = stageNumber.coerceIn(1, 100)
        context.dataStore.edit { prefs ->
            val currentCompleted = (prefs[KEY_GAME24_COMPLETED_STAGES] ?: emptySet()).toMutableSet()
            currentCompleted.add(validStage.toString())
            prefs[KEY_GAME24_COMPLETED_STAGES] = currentCompleted

            val currentHighest = prefs[KEY_GAME24_HIGHEST_UNLOCKED] ?: 1
            val nextUnlocked = (validStage + 1).coerceAtMost(100)
            if (nextUnlocked > currentHighest) {
                prefs[KEY_GAME24_HIGHEST_UNLOCKED] = nextUnlocked
            }
        }
    }

    // Hashi Bridges 100-Stage Progress
    val hashiHighestUnlocked: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[KEY_HASHI_HIGHEST_UNLOCKED] ?: 1).coerceIn(1, 100)
    }

    val hashiCompletedStages: Flow<Set<Int>> = context.dataStore.data.map { prefs ->
        (prefs[KEY_HASHI_COMPLETED_STAGES] ?: emptySet())
            .mapNotNull { it.toIntOrNull() }
            .toSet()
    }

    suspend fun saveHashiCompletedStage(stageNumber: Int) {
        val validStage = stageNumber.coerceIn(1, 100)
        context.dataStore.edit { prefs ->
            val currentCompleted = (prefs[KEY_HASHI_COMPLETED_STAGES] ?: emptySet()).toMutableSet()
            currentCompleted.add(validStage.toString())
            prefs[KEY_HASHI_COMPLETED_STAGES] = currentCompleted

            val currentHighest = prefs[KEY_HASHI_HIGHEST_UNLOCKED] ?: 1
            val nextUnlocked = (validStage + 1).coerceAtMost(100)
            if (nextUnlocked > currentHighest) {
                prefs[KEY_HASHI_HIGHEST_UNLOCKED] = nextUnlocked
            }
        }
    }
}
