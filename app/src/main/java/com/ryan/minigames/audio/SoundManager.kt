package com.ryan.minigames.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.SoundPool
import com.ryan.minigames.R

class SoundManager(private val context: Context) {

    private var soundPool: SoundPool? = null
    private var sfxUiClickId: Int = 0
    private var sfxSelectId: Int = 0
    private var sfxTrayId: Int = 0
    private var sfxPlaceId: Int = 0
    private var sfxColorCompleteId: Int = 0
    private var sfxStageCleanId: Int = 0
    private var sfxBbPickupId: Int = 0
    private var sfxBbPlaceId: Int = 0
    private var sfxBbClearId: Int = 0
    private var sfxBpMoveId: Int = 0
    private var sfxBpRotateId: Int = 0
    private var sfxBpLockId: Int = 0
    private var sfxBpClearId: Int = 0
    private var sfxBpRiseId: Int = 0
    private var sfxCrRotateId: Int = 0
    private var sfxCrWinId: Int = 0
    private var sfxCmFlipId: Int = 0
    private var sfxCmMatchId: Int = 0
    private var sfxCmMismatchId: Int = 0
    private var sfxCmWinId: Int = 0
    private var sfxDinoJumpId: Int = 0
    private var sfxDinoDuckId: Int = 0
    private var sfxDinoCrashId: Int = 0
    private var sfxFlappyWindId: Int = 0
    private var sfxFlappyScoreId: Int = 0
    private var sfxFlappyCrashId: Int = 0
    private var sfxFfStepId: Int = 0
    private var sfxFfConnectId: Int = 0
    private var sfxFfWinId: Int = 0
    private var sfxFsSliceId: Int = 0
    private var sfxFsBombId: Int = 0
    private var sfxG24PickupId: Int = 0
    private var sfxG24PlaceId: Int = 0
    private var sfxG24WrongId: Int = 0
    private var sfxG24WinId: Int = 0
    private var sfxHashiBridgeId: Int = 0
    private var sfxHashiWinId: Int = 0
    private val loadedIds = HashSet<Int>()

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

    init {
        val attrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_GAME)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

        soundPool = SoundPool.Builder()
            .setMaxStreams(6)
            .setAudioAttributes(attrs)
            .build().apply {
                setOnLoadCompleteListener { _, sampleId, status ->
                    if (status == 0) {
                        loadedIds.add(sampleId)
                    }
                }
                sfxUiClickId = load(context, R.raw.sfx_ui_click, 1)
                sfxSelectId = load(context, R.raw.sfx_bead_select, 1)
                sfxTrayId = load(context, R.raw.sfx_bead_tray, 1)
                sfxPlaceId = load(context, R.raw.sfx_bead_place, 1)
                sfxColorCompleteId = load(context, R.raw.sfx_color_complete, 1)
                sfxStageCleanId = load(context, R.raw.sfx_stage_clean, 1)
                sfxBbPickupId = load(context, R.raw.sfx_bb_pickup, 1)
                sfxBbPlaceId = load(context, R.raw.sfx_bb_place, 1)
                sfxBbClearId = load(context, R.raw.sfx_bb_clear, 1)
                sfxBpMoveId = load(context, R.raw.sfx_bp_move, 1)
                sfxBpRotateId = load(context, R.raw.sfx_bp_rotate, 1)
                sfxBpLockId = load(context, R.raw.sfx_bp_lock, 1)
                sfxBpClearId = load(context, R.raw.sfx_bp_clear, 1)
                sfxBpRiseId = load(context, R.raw.sfx_bp_rise, 1)
                sfxCrRotateId = load(context, R.raw.sfx_cr_rotate, 1)
                sfxCrWinId = load(context, R.raw.sfx_cr_win, 1)
                sfxCmFlipId = load(context, R.raw.sfx_cm_flip, 1)
                sfxCmMatchId = load(context, R.raw.sfx_cm_match, 1)
                sfxCmMismatchId = load(context, R.raw.sfx_cm_mismatch, 1)
                sfxCmWinId = load(context, R.raw.sfx_cm_win, 1)
                sfxDinoJumpId = load(context, R.raw.sfx_dino_jump, 1)
                sfxDinoDuckId = load(context, R.raw.sfx_dino_duck, 1)
                sfxDinoCrashId = load(context, R.raw.sfx_dino_crash, 1)
                sfxFlappyWindId = load(context, R.raw.sfx_flappy_wind, 1)
                sfxFlappyScoreId = load(context, R.raw.sfx_flappy_score, 1)
                sfxFlappyCrashId = load(context, R.raw.sfx_flappy_crash, 1)
                sfxFfStepId = load(context, R.raw.sfx_ff_step, 1)
                sfxFfConnectId = load(context, R.raw.sfx_ff_connect, 1)
                sfxFfWinId = load(context, R.raw.sfx_ff_win, 1)
                sfxFsSliceId = load(context, R.raw.sfx_fs_slice, 1)
                sfxFsBombId = load(context, R.raw.sfx_fs_bomb, 1)
                sfxG24PickupId = load(context, R.raw.sfx_g24_pickup, 1)
                sfxG24PlaceId = load(context, R.raw.sfx_g24_place, 1)
                sfxG24WrongId = load(context, R.raw.sfx_g24_wrong, 1)
                sfxG24WinId = load(context, R.raw.sfx_g24_win, 1)
                sfxHashiBridgeId = load(context, R.raw.sfx_hashi_bridge, 1)
                sfxHashiWinId = load(context, R.raw.sfx_hashi_win, 1)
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
                bgmPlayer = MediaPlayer.create(context, R.raw.bgm_classy_lounge)?.apply {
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

    private fun playSfx(soundId: Int, rate: Float = 1.0f, gain: Float = 1.0f) {
        if (sfxMuted || sfxVolume <= 0.001f) return
        if (soundId == 0 || soundId !in loadedIds) return
        val vol = (sfxVolume * gain).coerceIn(0f, 1f)
        soundPool?.play(soundId, vol, vol, 1, 0, rate.coerceIn(0.6f, 1.8f))
    }

    fun playUiClick() {
        playSfx(sfxUiClickId, rate = 1.0f, gain = 0.72f)
    }

    fun playBeadSelect() {
        playSfx(sfxSelectId, rate = 1.0f, gain = 0.85f)
    }

    fun playBeadTray() {
        playSfx(sfxTrayId, rate = 1.0f, gain = 0.85f)
    }

    fun playBeadPlace(streakStep: Int = 0) {
        val rate = 1.0f + (streakStep.coerceIn(0, 10) * 0.025f)
        playSfx(sfxPlaceId, rate = rate, gain = 0.95f)
    }

    fun playColorComplete() {
        playSfx(sfxColorCompleteId, rate = 1.0f, gain = 1.0f)
    }

    fun playStageClean() {
        playSfx(sfxStageCleanId, rate = 1.0f, gain = 1.0f)
    }

    fun playBlockPickup() {
        playSfx(sfxBbPickupId, rate = 1.0f, gain = 0.85f)
    }

    fun playBlockPlace() {
        playSfx(sfxBbPlaceId, rate = 1.0f, gain = 0.92f)
    }

    fun playBlockClear(comboCount: Int = 1) {
        val rate = (1.0f + (comboCount - 1).coerceIn(0, 6) * 0.06f)
        playSfx(sfxBbClearId, rate = rate, gain = 1.0f)
    }

    fun playBpMove() {
        playSfx(sfxBpMoveId, rate = 1.0f, gain = 0.78f)
    }

    fun playBpRotate() {
        playSfx(sfxBpRotateId, rate = 1.0f, gain = 0.85f)
    }

    fun playBpLock() {
        playSfx(sfxBpLockId, rate = 1.0f, gain = 0.92f)
    }

    fun playBpClear(linesCount: Int = 1, chainCount: Int = 1) {
        val boost = ((linesCount - 1).coerceIn(0, 3) + (chainCount - 1).coerceIn(0, 3)) * 0.05f
        playSfx(sfxBpClearId, rate = 1.0f + boost, gain = 1.0f)
    }

    fun playBpRise() {
        playSfx(sfxBpRiseId, rate = 1.0f, gain = 0.90f)
    }

    fun playCrRotate(terminalLit: Boolean = false) {
        playSfx(sfxCrRotateId, rate = if (terminalLit) 1.25f else 1.0f, gain = 0.85f)
    }

    fun playCrWin() {
        playSfx(sfxCrWinId, rate = 1.0f, gain = 1.0f)
    }

    fun playCmFlip() {
        playSfx(sfxCmFlipId, rate = 1.0f, gain = 0.85f)
    }

    fun playCmMatch() {
        playSfx(sfxCmMatchId, rate = 1.0f, gain = 0.95f)
    }

    fun playCmMismatch() {
        playSfx(sfxCmMismatchId, rate = 1.0f, gain = 0.85f)
    }

    fun playCmWin() {
        playSfx(sfxCmWinId, rate = 1.0f, gain = 1.0f)
    }

    fun playDinoJump() {
        playSfx(sfxDinoJumpId, rate = 1.0f, gain = 0.88f)
    }

    fun playDinoDuck() {
        playSfx(sfxDinoDuckId, rate = 1.0f, gain = 0.80f)
    }

    fun playDinoCrash() {
        playSfx(sfxDinoCrashId, rate = 1.0f, gain = 1.0f)
    }

    fun playFlappyWind() {
        playSfx(sfxFlappyWindId, rate = 1.0f, gain = 0.62f)
    }

    fun playFlappyScore() {
        playSfx(sfxFlappyScoreId, rate = 1.0f, gain = 0.72f)
    }

    fun playFlappyCrash() {
        playSfx(sfxFlappyCrashId, rate = 1.0f, gain = 0.95f)
    }

    fun playFlowStep(pathLength: Int = 1) {
        val rate = 0.96f + (pathLength.coerceIn(1, 16) - 1) * 0.032f
        playSfx(sfxFfStepId, rate = rate, gain = 0.60f)
    }

    fun playFlowConnect() {
        playSfx(sfxFfConnectId, rate = 1.0f, gain = 0.92f)
    }

    fun playFlowWin() {
        playSfx(sfxFfWinId, rate = 1.0f, gain = 1.0f)
    }

    fun playFruitSlice(combo: Int = 1) {
        val rate = 0.98f + (combo - 1).coerceIn(0, 6) * 0.045f
        playSfx(sfxFsSliceId, rate = rate, gain = 0.88f)
    }

    fun playFruitBomb() {
        playSfx(sfxFsBombId, rate = 1.0f, gain = 1.0f)
    }

    fun playG24Pickup(isOperator: Boolean = false) {
        playSfx(sfxG24PickupId, rate = if (isOperator) 1.12f else 1.0f, gain = 0.82f)
    }

    fun playG24Place(isOperator: Boolean = false) {
        playSfx(sfxG24PlaceId, rate = if (isOperator) 1.08f else 0.98f, gain = 0.90f)
    }

    fun playG24Wrong() {
        playSfx(sfxG24WrongId, rate = 1.0f, gain = 0.92f)
    }

    fun playG24Win() {
        playSfx(sfxG24WinId, rate = 1.0f, gain = 1.0f)
    }

    fun playHashiBridge(bridgeCount: Int = 1, islandSatisfied: Boolean = false) {
        val rate = when {
            bridgeCount <= 0 -> 0.84f
            islandSatisfied -> 1.24f
            bridgeCount >= 2 -> 1.12f
            else -> 1.0f
        }
        val gain = if (bridgeCount <= 0) 0.72f else 0.90f
        playSfx(sfxHashiBridgeId, rate = rate, gain = gain)
    }

    fun playHashiWin() {
        playSfx(sfxHashiWinId, rate = 1.0f, gain = 1.0f)
    }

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
        loadedIds.clear()
    }
}
