package com.ryan.minigames.ui.marbleorbit

import android.content.Context
import org.json.JSONObject
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.marbleorbit.OrbitBoard
import com.ryan.minigames.game.marbleorbit.OrbitGame
import com.ryan.minigames.ui.common.ArcadeFragment
import com.ryan.minigames.ui.common.ArcadeResult

internal class MarbleOrbitFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.MARBLE_ORBIT
    override val icon = R.drawable.dashboard_game_marble_orbit
    override val modes = listOf("Satu lubang masuk", "Dua lubang masuk")
    override val hasStages = true
    override val instructions = "Sentuh atau bidik lalu lepas. Cocokkan minimal tiga bola sewarna sebelum rantai mencapai portal jingga."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = if (saved == null) OrbitGame(stage, mode + 1)
            else OrbitGame(stage, mode + 1, mapSeed = saved.getLong("seed")).also { it.restore(saved) }
        val board = OrbitBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = modes[mode],
            progress = { "${game.ballsLeft} bola tersisa  /  ${game.score} poin" },
            resultMessage = { result ->
                if (result == ArcadeResult.WON) "Lintasan bersih! ${game.score} poin"
                else "Anda kalah. ${game.score} poin"
            },
            metrics = { mapOf(
                RoundMetric.SCORE to game.score.toLong(),
                RoundMetric.COMBO to game.bestCombo.toLong(),
                RoundMetric.MARBLES to game.popped.toLong()
            ) },
            controls = listOf(Control("TUKAR BOLA") { board.swap() }),
            snapshot = game::snapshot,
            menuTitle = "MENU ORBIT"
        )
    }
}
