package com.ryan.minigames.ui.dinorunner

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.dinorunner.DinoBoard
import com.ryan.minigames.game.dinorunner.DinoGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class DinoRunnerFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.DINO_RUNNER
    override val icon = R.drawable.dashboard_game_dino_runner
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Dino berlari otomatis. Lompat untuk melewati batu dan tahan tombol Tunduk saat penghalang terbang mendekat."
    override val startsPaused = true
    override val isEndless = true

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = DinoGame(hard = mode == 1, saved = saved)
        val board = DinoBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = modes[mode],
            progress = { "${game.score} m / ${game.passed} rintangan dilewati" },
            resultMessage = { "Ronde selesai. Jarak ${game.score} m." },
            metrics = { mapOf(RoundMetric.SCORE to game.score.toLong(), RoundMetric.OBSTACLES to game.passed.toLong()) },
            controls = listOf(
                Control("LOMPAT", whilePressed = { if (it) board.jump() }, action = board::jump),
                Control("TUNDUK", "Tahan untuk menunduk", whilePressed = board::duck, action = board::tapDuck)
            ),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}

