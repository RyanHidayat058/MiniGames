package com.ryan.minigames

import android.app.Application
import com.ryan.minigames.data.database.MiniGamesDatabase
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.repository.AuthAndSocialRepository
import com.ryan.minigames.data.repository.BlockPuzzleRepository
import com.ryan.minigames.data.repository.SudokuRepository
import com.ryan.minigames.data.repository.WordleRepository
import com.ryan.minigames.game.wordle.DictionaryManager
import com.ryan.minigames.notification.NotificationHelper
import com.ryan.minigames.notification.ChatNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MiniGamesApplication : Application() {
    val database by lazy { MiniGamesDatabase.getDatabase(this) }
    val wordleRepository by lazy { WordleRepository(database.wordleDao()) }
    val sudokuRepository by lazy { SudokuRepository(database.sudokuDao()) }
    val blockPuzzleRepository by lazy { BlockPuzzleRepository(database.blockPuzzleDao()) }
    val preferences by lazy { GamePreferences(this) }
    val dictionaryManager by lazy { DictionaryManager(this) }
    val authAndSocialRepository by lazy { AuthAndSocialRepository(this, preferences, database) }

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        instance = this

        NotificationHelper.createNotificationChannels(this)
        NotificationHelper.scheduleDailyStreakReminder(this)
        NotificationHelper.ensureChatPollAlarm(this)

        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)

        applicationScope.launch {
            preferences.userSession.map { it?.userId }.distinctUntilChanged().collectLatest { userId ->
                if (userId != null) ChatNotifications.listen(this@MiniGamesApplication, userId)
            }
        }
    }

    companion object {
        lateinit var instance: MiniGamesApplication
            private set
    }
}
