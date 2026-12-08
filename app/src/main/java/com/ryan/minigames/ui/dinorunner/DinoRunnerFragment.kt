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
    override val modeMenuTitle = "Endless"
    override val modes = trackedGame.modes
    override val instructions = "T-Rex berlari otomatis dan semakin cepat perlahan. Lompat untuk melewati kaktus dan tahan tombol Tunduk saat Pterodactyl terbang mendekat."
    override val startsPaused = true
    override val isEndless = true
    override val skipModeMenu = true

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = DinoGame(hard = false, saved = saved)
        val board = DinoBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "Endless",
            progress = { "${game.score} m / ${game.passed} rintangan dilewati" },
            resultMessage = { "Ronde selesai. Jarak ${game.score} m." },
            metrics = { mapOf(RoundMetric.SCORE to game.score.toLong(), RoundMetric.OBSTACLES to game.passed.toLong()) },
            controls = listOf(
                Control("LOMPAT", whilePressed = { if (it) board.jump() }, customSound = true, action = board::jump),
                Control("TUNDUK", "Tahan untuk menunduk", whilePressed = board::duck, customSound = true, action = board::tapDuck)
            ),
            snapshot = game::snapshot,
            menuTitle = null
        )
    }
}
