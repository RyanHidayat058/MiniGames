package com.ryan.minigames

import android.app.Activity
import android.app.Application
import android.os.Bundle
import com.ryan.minigames.audio.SoundManager
import com.ryan.minigames.audio.UiClickSoundHelper
import com.ryan.minigames.data.database.MiniGamesDatabase
import com.ryan.minigames.data.preferences.GamePreferences
import com.ryan.minigames.data.repository.AuthAndSocialRepository
import com.ryan.minigames.data.repository.BlockPuzzleRepository
import com.ryan.minigames.data.repository.MonopolyLobbyRepository
import com.ryan.minigames.data.repository.SudokuRepository
import com.ryan.minigames.data.repository.WordleRepository
import com.ryan.minigames.game.wordle.DictionaryManager
import com.ryan.minigames.notification.NotificationHelper
import com.ryan.minigames.notification.ChatNotifications
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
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
    val monopolyLobbyRepository by lazy { MonopolyLobbyRepository(preferences) }
    val soundManager by lazy { SoundManager(this) }

    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var startedActivityCount = 0

    override fun onCreate() {
        super.onCreate()
        instance = this

        NotificationHelper.createNotificationChannels(this)
        NotificationHelper.scheduleDailyStreakReminder(this)
        NotificationHelper.ensureChatPollAlarm(this)

        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO)

        // Instant zero-lag background sync to Firestore whenever any game round finishes
        preferences.gameResults.onRoundRecorded = {
            applicationScope.launch(kotlinx.coroutines.Dispatchers.IO) {
                authAndSocialRepository.syncFullStatsToCloud()
            }
        }
        // Initial background sync once on startup so existing local stats appear on friends' profiles
        applicationScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            authAndSocialRepository.syncFullStatsToCloud()
        }

        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(activity: Activity) {
                startedActivityCount++
                if (startedActivityCount == 1) {
                    soundManager.onAppForeground()
                }
            }

            override fun onActivityStopped(activity: Activity) {
                startedActivityCount = (startedActivityCount - 1).coerceAtLeast(0)
                if (startedActivityCount == 0) {
                    soundManager.onAppBackground()
                }
            }

            override fun onActivityCreated(activity: Activity, savedInstanceState: Bundle?) {
                UiClickSoundHelper.attachToWindow(activity.window) {
                    soundManager.playUiClick()
                }
            }
            override fun onActivityResumed(activity: Activity) {}
            override fun onActivityPaused(activity: Activity) {}
            override fun onActivitySaveInstanceState(activity: Activity, outState: Bundle) {}
            override fun onActivityDestroyed(activity: Activity) {}
        })

        applicationScope.launch(Dispatchers.Main) {
            combine(
                preferences.sfxVolume,
                preferences.bgmVolume,
                preferences.sfxMuted,
                preferences.bgmMuted
            ) { sfxVol, bgmVol, sfxMute, bgmMute ->
                AudioSettingsTuple(sfxVol, bgmVol, sfxMute, bgmMute)
            }.distinctUntilChanged().collectLatest { cfg ->
                soundManager.updateSettings(
                    sfxVol = cfg.sfxVol,
                    bgmVol = cfg.bgmVol,
                    isSfxMuted = cfg.sfxMute,
                    isBgmMuted = cfg.bgmMute
                )
            }
        }

        applicationScope.launch {
            preferences.resetBeadSortProgressToStageOneOnce()
            preferences.userSession.map { it?.userId }.distinctUntilChanged().collectLatest { userId ->
                if (userId != null) ChatNotifications.listen(this@MiniGamesApplication, userId)
            }
        }
    }

    private data class AudioSettingsTuple(
        val sfxVol: Float,
        val bgmVol: Float,
        val sfxMute: Boolean,
        val bgmMute: Boolean
    )

    companion object {
        lateinit var instance: MiniGamesApplication
            private set
    }
}
