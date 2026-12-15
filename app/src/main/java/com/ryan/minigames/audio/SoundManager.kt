package com.ryan.minigames.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import androidx.annotation.RawRes
import com.ryan.minigames.R

class SoundManager(private val context: Context) {

    private data class PendingPlay(val rate: Float, val gain: Float)

    private var soundPool: SoundPool? = null
    private var sfxUiClickId: Int = 0
    private val loadedSampleIds = HashSet<Int>()

    // Lazy LRU cache for in-game SFX: RawRes -> sampleId (keeps SoundPool memory well under 1 MB)
    private val resToSampleId = LinkedHashMap<Int, Int>(16, 0.75f, true)
    private val sampleIdToRes = HashMap<Int, Int>()
    private val pendingPlays = HashMap<Int, PendingPlay>()

    private var bgmPlayer: MediaPlayer? = null
    private var isInForeground = false

    @Volatile
    var sfxVolume: Float = 0.85f
        private set

    @Volatile
    var bgmVolume: Float = 0.55f
        private set

    @Volatile
    var sfxMuted: Boolean = false
        private set

    @Volatile
    var bgmMuted: Boolean = false
        private set

    companion object {
        private const val MAX_CACHED_GAME_SFX = 12
    }

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build().apply {
                setOnLoadCompleteListener { pool, sampleId, status ->
                    if (status == 0) {
                        val pending: PendingPlay?
                        synchronized(this@SoundManager) {
                            loadedSampleIds.add(sampleId)
                            pending = pendingPlays.remove(sampleId)
                        }
                        if (pending != null && !sfxMuted && sfxVolume > 0.001f) {
                            val vol = (sfxVolume * pending.gain).coerceIn(0f, 1f)
                            pool.play(sampleId, vol, vol, 1, 0, pending.rate.coerceIn(0.6f, 1.8f))
                        }
                    } else {
                        synchronized(this@SoundManager) {
                            pendingPlays.remove(sampleId)
                            val resId = sampleIdToRes.remove(sampleId)
                            if (resId != null) resToSampleId.remove(resId)
                        }
                    }
                }
                // Preload only the tiny global UI click (~5 KB); all game SFX load lazily on demand
                sfxUiClickId = load(context, R.raw.sfx_ui_click, 1)
            }
    }

    fun updateSettings(
        sfxVol: Float = sfxVolume,
        bgmVol: Float = bgmVolume,
        isSfxMuted: Boolean = sfxMuted,
        isBgmMuted: Boolean = bgmMuted
    ) {
        sfxVolume = sfxVol.coerceIn(0f, 1f)
        bgmVolume = bgmVol.coerceIn(0f, 1f)
        sfxMuted = isSfxMuted
        bgmMuted = isBgmMuted
        applyBgmState()
    }

    fun onAppForeground() {
        isInForeground = true
        applyBgmState()
    }

    fun onAppBackground() {
        isInForeground = false
        try {
            if (bgmPlayer?.isPlaying == true) {
                bgmPlayer?.pause()
            }
        } catch (_: Exception) {
        }
    }

    /**
     * Unloads all cached in-game SFX from SoundPool memory (e.g. when returning to Dashboard),
     * keeping only the lightweight global UI click sound loaded.
     */
    fun unloadGameSfx() {
        val pool = soundPool ?: return
        val toUnload: List<Int>
        synchronized(this) {
            if (resToSampleId.isEmpty()) return
            toUnload = resToSampleId.values.toList()
            resToSampleId.clear()
            sampleIdToRes.clear()
            pendingPlays.clear()
            loadedSampleIds.removeAll(toUnload.toSet())
        }
        for (sampleId in toUnload) {
            try {
                pool.unload(sampleId)
            } catch (_: Exception) {
            }
        }
    }

    private fun applyBgmState() {
        val effectiveVol = if (bgmMuted) 0f else bgmVolume
        if (!isInForeground || effectiveVol <= 0.001f) {
            try {
                if (bgmPlayer?.isPlaying == true) {
                    bgmPlayer?.pause()
                }
            } catch (_: Exception) {
            }
            return
        }

        try {
            if (bgmPlayer == null) {
                bgmPlayer = MediaPlayer.create(context, R.raw.bgm_usagiflap)?.apply {
                    isLooping = true
                    setVolume(effectiveVol, effectiveVol)
                }
            } else {
                bgmPlayer?.setVolume(effectiveVol, effectiveVol)
            }
            if (bgmPlayer?.isPlaying == false) {
                bgmPlayer?.start()
            }
        } catch (_: Exception) {
        }
    }

    private fun playRes(@RawRes resId: Int, rate: Float = 1.0f, gain: Float = 1.0f) {
        if (sfxMuted || sfxVolume <= 0.001f) return
        val pool = soundPool ?: return

        val readySampleId: Int?
        var evictedSampleId: Int? = null
        synchronized(this) {
            val existing = resToSampleId[resId]
            if (existing != null) {
                if (existing in loadedSampleIds) {
                    readySampleId = existing
                } else {
                    pendingPlays[existing] = PendingPlay(rate, gain)
                    readySampleId = null
                }
            } else {
                if (resToSampleId.size >= MAX_CACHED_GAME_SFX) {
                    val oldestEntry = resToSampleId.entries.iterator().next()
                    evictedSampleId = oldestEntry.value
                    resToSampleId.remove(oldestEntry.key)
                    sampleIdToRes.remove(oldestEntry.value)
                    loadedSampleIds.remove(oldestEntry.value)
                    pendingPlays.remove(oldestEntry.value)
                }
                val newId = pool.load(context, resId, 1)
                if (newId != 0) {
                    resToSampleId[resId] = newId
                    sampleIdToRes[newId] = resId
                    pendingPlays[newId] = PendingPlay(rate, gain)
                }
                readySampleId = null
            }
        }

        evictedSampleId?.let { id ->
            try {
                pool.unload(id)
            } catch (_: Exception) {
            }
        }

        if (readySampleId != null) {
            val vol = (sfxVolume * gain).coerceIn(0f, 1f)
            pool.play(readySampleId, vol, vol, 1, 0, rate.coerceIn(0.6f, 1.8f))
        }
    }

    fun playUiClick() {
        if (sfxMuted || sfxVolume <= 0.001f) return
        val pool = soundPool ?: return
        val isReady = synchronized(this) { sfxUiClickId != 0 && sfxUiClickId in loadedSampleIds }
        if (!isReady) return
        val vol = (sfxVolume * 0.72f).coerceIn(0f, 1f)
        pool.play(sfxUiClickId, vol, vol, 1, 0, 1.0f)
    }

    fun playBeadSelect() = playRes(R.raw.sfx_bead_select, rate = 1.0f, gain = 0.85f)
    fun playBeadTray() = playRes(R.raw.sfx_bead_tray, rate = 1.0f, gain = 0.85f)
    fun playBeadPlace(streakStep: Int = 0) {
        val rate = 1.0f + (streakStep.coerceIn(0, 10) * 0.025f)
        playRes(R.raw.sfx_bead_place, rate = rate, gain = 0.95f)
    }
    fun playColorComplete() = playRes(R.raw.sfx_color_complete, rate = 1.0f, gain = 1.0f)
    fun playStageClean() = playRes(R.raw.sfx_stage_clean, rate = 1.0f, gain = 1.0f)

    fun playBlockPickup() = playRes(R.raw.sfx_bb_pickup, rate = 1.0f, gain = 0.85f)
    fun playBlockPlace() = playRes(R.raw.sfx_bb_place, rate = 1.0f, gain = 0.92f)
    fun playBlockClear(comboCount: Int = 1) {
        val rate = 1.0f + (comboCount - 1).coerceIn(0, 6) * 0.06f
        playRes(R.raw.sfx_bb_clear, rate = rate, gain = 1.0f)
    }

    fun playBpMove() = playRes(R.raw.sfx_bp_move, rate = 1.0f, gain = 0.78f)
    fun playBpRotate() = playRes(R.raw.sfx_bp_rotate, rate = 1.0f, gain = 0.85f)
    fun playBpLock() = playRes(R.raw.sfx_bp_lock, rate = 1.0f, gain = 0.92f)
    fun playBpClear(linesCount: Int = 1, chainCount: Int = 1) {
        val boost = ((linesCount - 1).coerceIn(0, 3) + (chainCount - 1).coerceIn(0, 3)) * 0.05f
        playRes(R.raw.sfx_bp_clear, rate = 1.0f + boost, gain = 1.0f)
    }
    fun playBpRise() = playRes(R.raw.sfx_bp_rise, rate = 1.0f, gain = 0.90f)

    fun playCrRotate(terminalLit: Boolean = false) =
        playRes(R.raw.sfx_cr_rotate, rate = if (terminalLit) 1.25f else 1.0f, gain = 0.85f)
    fun playCrWin() = playRes(R.raw.sfx_cr_win, rate = 1.0f, gain = 1.0f)

    fun playCmFlip() = playRes(R.raw.sfx_cm_flip, rate = 1.0f, gain = 0.85f)
    fun playCmMatch() = playRes(R.raw.sfx_cm_match, rate = 1.0f, gain = 0.95f)
    fun playCmMismatch() = playRes(R.raw.sfx_cm_mismatch, rate = 1.0f, gain = 0.85f)
    fun playCmWin() = playRes(R.raw.sfx_cm_win, rate = 1.0f, gain = 1.0f)

    fun playDinoJump() = playRes(R.raw.sfx_dino_jump, rate = 1.0f, gain = 0.88f)
    fun playDinoDuck() = playRes(R.raw.sfx_dino_duck, rate = 1.0f, gain = 0.80f)
    fun playDinoCrash() = playRes(R.raw.sfx_dino_crash, rate = 1.0f, gain = 1.0f)

    fun playFlappyWind() = playRes(R.raw.sfx_flappy_wind, rate = 1.0f, gain = 0.62f)
    fun playFlappyScore() = playRes(R.raw.sfx_flappy_score, rate = 1.0f, gain = 0.72f)
    fun playFlappyCrash() = playRes(R.raw.sfx_flappy_crash, rate = 1.0f, gain = 0.95f)

    fun playFlowStep(pathLength: Int = 1) {
        val rate = 0.96f + (pathLength.coerceIn(1, 16) - 1) * 0.032f
        playRes(R.raw.sfx_ff_step, rate = rate, gain = 0.60f)
    }
    fun playFlowConnect() = playRes(R.raw.sfx_ff_connect, rate = 1.0f, gain = 0.92f)
    fun playFlowWin() = playRes(R.raw.sfx_ff_win, rate = 1.0f, gain = 1.0f)

    fun playFruitSlice(combo: Int = 1) {
        val rate = 0.98f + (combo - 1).coerceIn(0, 6) * 0.045f
        playRes(R.raw.sfx_fs_slice, rate = rate, gain = 0.88f)
    }
    fun playFruitBomb() = playRes(R.raw.sfx_fs_bomb, rate = 1.0f, gain = 1.0f)

    fun playG24Pickup(isOperator: Boolean = false) =
        playRes(R.raw.sfx_g24_pickup, rate = if (isOperator) 1.12f else 1.0f, gain = 0.82f)
    fun playG24Place(isOperator: Boolean = false) =
        playRes(R.raw.sfx_g24_place, rate = if (isOperator) 1.08f else 0.98f, gain = 0.90f)
    fun playG24Wrong() = playRes(R.raw.sfx_g24_wrong, rate = 1.0f, gain = 0.92f)
    fun playG24Win() = playRes(R.raw.sfx_g24_win, rate = 1.0f, gain = 1.0f)

    fun playHashiBridge(bridgeCount: Int = 1, islandSatisfied: Boolean = false) {
        val rate = when {
            bridgeCount <= 0 -> 0.84f
            islandSatisfied -> 1.24f
            bridgeCount >= 2 -> 1.12f
            else -> 1.0f
        }
        val gain = if (bridgeCount <= 0) 0.72f else 0.90f
        playRes(R.raw.sfx_hashi_bridge, rate = rate, gain = gain)
    }
    fun playHashiWin() = playRes(R.raw.sfx_hashi_win, rate = 1.0f, gain = 1.0f)

    fun playKsTap(isNote: Boolean = false) =
        playRes(R.raw.sfx_ks_tap, rate = if (isNote) 1.18f else 1.0f, gain = 0.72f)
    fun playKsCorrect() = playRes(R.raw.sfx_ks_correct, rate = 1.0f, gain = 0.88f)
    fun playKsWrong() = playRes(R.raw.sfx_ks_wrong, rate = 1.0f, gain = 0.90f)
    fun playKsUnitComplete(unitsCompletedSimultaneously: Int = 1) {
        if (unitsCompletedSimultaneously >= 2) {
            val rate = if (unitsCompletedSimultaneously >= 3) 1.12f else 1.0f
            playRes(R.raw.sfx_ks_combo, rate = rate, gain = 0.98f)
        } else {
            playRes(R.raw.sfx_ks_complete, rate = 1.0f, gain = 0.92f)
        }
    }
    fun playKsWin() = playRes(R.raw.sfx_ks_win, rate = 1.0f, gain = 1.0f)

    fun playLightsToggle(turnedOn: Boolean) =
        playRes(R.raw.sfx_lo_toggle, rate = if (turnedOn) 1.08f else 0.94f, gain = 0.85f)
    fun playLightsWin() = playRes(R.raw.sfx_lo_win, rate = 1.0f, gain = 1.0f)

    fun playMjTap() = playRes(R.raw.sfx_mj_tap, rate = 1.0f, gain = 0.86f)
    fun playMjBlocked() = playRes(R.raw.sfx_mj_blocked, rate = 1.0f, gain = 0.80f)
    fun playMjWrong() = playRes(R.raw.sfx_mj_wrong, rate = 1.0f, gain = 0.95f)
    fun playMjMatch() = playRes(R.raw.sfx_mj_match, rate = 1.0f, gain = 1.0f)

    // Monopoli Nusantara SFX
    fun playMonopolyDice() = playRes(R.raw.sfx_mono_dice, rate = 1.0f, gain = 0.92f)
    fun playMonopolyStep(stepIndex: Int = 0) {
        val rate = 0.95f + (stepIndex % 6) * 0.03f
        playRes(R.raw.sfx_mono_step, rate = rate, gain = 0.72f)
    }
    fun playMonopolyBuy() = playRes(R.raw.sfx_mono_buy, rate = 1.0f, gain = 0.95f)
    fun playMonopolyRent() = playRes(R.raw.sfx_mono_rent, rate = 1.0f, gain = 0.90f)
    fun playMonopolyBuild() = playRes(R.raw.sfx_mono_build, rate = 1.0f, gain = 0.92f)
    fun playMonopolyCard() = playRes(R.raw.sfx_mono_card, rate = 1.0f, gain = 0.90f)
    fun playMonopolyJail() = playRes(R.raw.sfx_mono_jail, rate = 1.0f, gain = 0.95f)
    fun playMonopolyBankrupt() = playRes(R.raw.sfx_mono_bankrupt, rate = 1.0f, gain = 0.98f)
    fun playMonopolyWin() = playRes(R.raw.sfx_mono_win, rate = 1.0f, gain = 1.0f)

    // Tower of Hanoi SFX
    fun playHanoiMove(discIndex: Int = 2) {
        val rate = (1.22f - discIndex.coerceIn(0, 5) * 0.08f).coerceIn(0.82f, 1.25f)
        playRes(R.raw.sfx_hanoi_move, rate = rate, gain = 0.90f)
    }
    fun playHanoiInvalid() = playRes(R.raw.sfx_hanoi_invalid, rate = 1.0f, gain = 0.85f)
    fun playHanoiWin() = playRes(R.raw.sfx_hanoi_win, rate = 1.0f, gain = 1.0f)

    // Unblock Me SFX
    fun playUnblockSlide(isTargetBlock: Boolean = false) =
        playRes(R.raw.sfx_unblock_slide, rate = if (isTargetBlock) 1.12f else 1.0f, gain = 0.88f)
    fun playUnblockWin() = playRes(R.raw.sfx_unblock_win, rate = 1.0f, gain = 1.0f)

    // Wordle SFX
    fun playWordleKey(isDelete: Boolean = false) =
        playRes(R.raw.sfx_wordle_key, rate = if (isDelete) 0.84f else 1.06f, gain = 0.78f)
    fun playWordleError() = playRes(R.raw.sfx_wordle_error, rate = 1.0f, gain = 0.90f)
    fun playWordleFlip(matchType: Int) {
        // 0 = absent, 1 = present, 2 = correct
        val rate = when (matchType) {
            2 -> 1.24f
            1 -> 1.02f
            else -> 0.80f
        }
        playRes(R.raw.sfx_wordle_flip, rate = rate, gain = 0.86f)
    }
    fun playWordleWin() = playRes(R.raw.sfx_wordle_win, rate = 1.0f, gain = 1.0f)
    fun playWordleLose() = playRes(R.raw.sfx_wordle_lose, rate = 1.0f, gain = 0.92f)

    // Sand Bus SFX
    fun playSandBusTap() = playRes(R.raw.sfx_sb_tap, rate = 1.0f, gain = 0.88f)
    fun playSandBusBump() = playRes(R.raw.sfx_sb_bump, rate = 1.0f, gain = 0.90f)
    fun playSandBusSuction() = playRes(R.raw.sfx_sb_suction, rate = 1.0f, gain = 0.55f)
    fun playSandBusFull() = playRes(R.raw.sfx_sb_full, rate = 1.0f, gain = 0.95f)
    fun playSandBusLose() = playRes(R.raw.sfx_sb_lose, rate = 1.0f, gain = 0.92f)
    fun playSandBusWin() = playRes(R.raw.sfx_sb_win, rate = 1.0f, gain = 1.0f)
    fun playMjWin() = playRes(R.raw.sfx_mj_win, rate = 1.0f, gain = 1.0f)

    fun playMoShoot() = playRes(R.raw.sfx_mo_shoot, rate = 1.0f, gain = 0.84f)
    fun playMoInsert() = playRes(R.raw.sfx_mo_insert, rate = 1.0f, gain = 0.86f)
    fun playMoExplode(combo: Int = 1) {
        val rate = 0.96f + (combo - 1).coerceIn(0, 6) * 0.08f
        playRes(R.raw.sfx_mo_explode, rate = rate, gain = 0.96f)
    }
    fun playMoBlackHole() = playRes(R.raw.sfx_mo_blackhole, rate = 1.0f, gain = 1.0f)
    fun playMoWin() = playRes(R.raw.sfx_mo_win, rate = 1.0f, gain = 1.0f)

    fun playMgCorrect(step: Int = 1) {
        val rate = 0.96f + (step - 1).coerceIn(0, 11) * 0.045f
        playRes(R.raw.sfx_mg_correct, rate = rate, gain = 0.88f)
    }
    fun playMgWrong() = playRes(R.raw.sfx_mg_wrong, rate = 1.0f, gain = 0.92f)
    fun playMgWin() = playRes(R.raw.sfx_mg_win, rate = 1.0f, gain = 1.0f)

    fun playMsReveal() = playRes(R.raw.sfx_ms_reveal, rate = 1.0f, gain = 0.84f)
    fun playMsCascade() = playRes(R.raw.sfx_ms_cascade, rate = 1.0f, gain = 0.92f)
    fun playMsFlag(placed: Boolean = true) =
        playRes(R.raw.sfx_ms_flag, rate = if (placed) 1.08f else 0.86f, gain = 0.86f)
    fun playMsBomb() = playRes(R.raw.sfx_ms_bomb, rate = 1.0f, gain = 1.0f)
    fun playMsWin() = playRes(R.raw.sfx_ms_win, rate = 1.0f, gain = 1.0f)

    fun playNgFill(erased: Boolean = false) =
        playRes(R.raw.sfx_ng_fill, rate = if (erased) 0.85f else 1.04f, gain = 0.82f)
    fun playNgCross() = playRes(R.raw.sfx_ng_cross, rate = 1.0f, gain = 0.72f)
    fun playNgWin() = playRes(R.raw.sfx_ng_win, rate = 1.0f, gain = 1.0f)

    fun playQnPlace(placedCount: Int = 1) {
        val rate = 0.96f + (placedCount - 1).coerceIn(0, 10) * 0.035f
        playRes(R.raw.sfx_qn_place, rate = rate, gain = 0.90f)
    }
    fun playQnRemove() = playRes(R.raw.sfx_qn_remove, rate = 1.0f, gain = 0.78f)
    fun playQnBlocked() = playRes(R.raw.sfx_qn_blocked, rate = 1.0f, gain = 0.86f)
    fun playQnWin() = playRes(R.raw.sfx_qn_win, rate = 1.0f, gain = 1.0f)

    fun playSsSelect(selected: Boolean = true) =
        playRes(R.raw.sfx_ss_select, rate = if (selected) 1.08f else 0.86f, gain = 0.82f)
    fun playSsPour(amount: Int = 1) {
        val rate = 0.92f + (amount - 1).coerceIn(0, 3) * 0.06f
        playRes(R.raw.sfx_ss_pour, rate = rate, gain = 0.94f)
    }
    fun playSsWrong() = playRes(R.raw.sfx_ss_wrong, rate = 1.0f, gain = 0.88f)
    fun playSsBottleComplete() = playRes(R.raw.sfx_ss_bottle_done, rate = 1.0f, gain = 0.96f)
    fun playSsWin() = playRes(R.raw.sfx_ss_win, rate = 1.0f, gain = 1.0f)

    fun playSkDrag(area: Int = 1) {
        val rate = 0.92f + (area - 1).coerceIn(0, 14) * 0.03f
        playRes(R.raw.sfx_sk_drag, rate = rate, gain = 0.72f)
    }
    fun playSkRelease() = playRes(R.raw.sfx_sk_release, rate = 1.0f, gain = 0.88f)
    fun playSkWin() = playRes(R.raw.sfx_sk_win, rate = 1.0f, gain = 1.0f)

    fun playSnEat(combo: Int = 0) {
        val rate = 0.96f + (combo % 6) * 0.03f
        playRes(R.raw.sfx_sn_eat, rate = rate, gain = 0.90f)
    }
    fun playSnBiteSelf() = playRes(R.raw.sfx_sn_bite_self, rate = 1.0f, gain = 0.96f)
    fun playSnHitWall() = playRes(R.raw.sfx_sn_hit_wall, rate = 1.0f, gain = 0.98f)
    fun playSnHiss(longHiss: Boolean, pitchJitter: Float = 1.0f) {
        val res = if (longHiss) R.raw.sfx_sn_hiss_long else R.raw.sfx_sn_hiss_short
        playRes(res, rate = pitchJitter.coerceIn(0.84f, 1.18f), gain = if (longHiss) 0.62f else 0.56f)
    }
    fun playSnWin() = playRes(R.raw.sfx_sn_win, rate = 1.0f, gain = 1.0f)

    fun playSbStep(stepCount: Int = 0) {
        val rate = if (stepCount % 2 == 0) 0.96f else 1.06f
        playRes(R.raw.sfx_sb_step, rate = rate, gain = 0.78f)
    }
    fun playSbPush() = playRes(R.raw.sfx_sb_push, rate = 1.0f, gain = 0.94f)
    fun playSbGoal() = playRes(R.raw.sfx_sb_goal, rate = 1.0f, gain = 0.95f)
    fun playSbWin() = playRes(R.raw.sfx_sb_win, rate = 1.0f, gain = 1.0f)

    fun playTttMove(symbol: String) {
        val res = if (symbol == "X") R.raw.sfx_ttt_x else R.raw.sfx_ttt_o
        playRes(res, rate = 1.0f, gain = 0.90f)
    }
    fun playTttWin() = playRes(R.raw.sfx_ttt_win, rate = 1.0f, gain = 1.0f)
    fun playTttLose() = playRes(R.raw.sfx_ttt_lose, rate = 1.0f, gain = 0.92f)
    fun playTttDraw() = playRes(R.raw.sfx_ttt_draw, rate = 1.0f, gain = 0.90f)

    fun release() {
        try {
            bgmPlayer?.stop()
            bgmPlayer?.release()
        } catch (_: Exception) {
        }
        bgmPlayer = null
        try {
            soundPool?.release()
        } catch (_: Exception) {
        }
        soundPool = null
        synchronized(this) {
            loadedSampleIds.clear()
            resToSampleId.clear()
            sampleIdToRes.clear()
            pendingPlays.clear()
        }
    }
}
