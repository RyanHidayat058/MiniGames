package com.ryan.minigames.ui.flappydodger

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.flappydodger.FlappyBoard
import com.ryan.minigames.game.flappydodger.FlappyGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class FlappyDodgerFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.FLAPPY_DODGER
    override val icon = R.drawable.dashboard_game_flappy_dodger
    override val modeMenuTitle = "Endless"
    override val modes = trackedGame.modes
    override val instructions = "Ketuk arena untuk menaikkan pesawat kertas. Lewati celah zig-zag tanpa menyentuh rintangan atau tepi arena."
    override val startsPaused = true
    override val isEndless = true
    override val skipModeMenu = true

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = FlappyGame(hard = false, saved = saved)
        val board = FlappyBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "Endless",
            progress = { "${game.score} celah dilewati" },
            resultMessage = { "Ronde selesai. ${game.score} celah dilewati." },
            metrics = { mapOf(RoundMetric.SCORE to game.score.toLong(), RoundMetric.OBSTACLES to game.score.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = null
        )
    }
}
