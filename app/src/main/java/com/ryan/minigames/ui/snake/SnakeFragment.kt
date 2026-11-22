package com.ryan.minigames.ui.snake

import android.content.Context
import org.json.JSONObject
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.snake.SnakeBoard
import com.ryan.minigames.game.snake.SnakeDirection
import com.ryan.minigames.game.snake.SnakeGame
import com.ryan.minigames.ui.common.ArcadeFragment
import com.ryan.minigames.ui.common.ArcadeResult

internal class SnakeFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.SNAKE
    override val icon = R.drawable.dashboard_game_snake
    override val modes = listOf("Tembus tembok", "Kena tembok = kalah")
    override val startsPaused = true
    override val showResumeButton = true
    override val instructions = "Makan 18 buah untuk menang. Tekan Play, lalu belok dengan D-pad atau usap papan."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = SnakeGame(wraps = mode == 0)
        saved?.let(game::restore)
        val board = SnakeBoard(context, game, restored = saved != null)
        return ArcadeRound(
            board = board,
            caption = modes[mode],
            progress = { "${game.eaten}/${game.goal} buah" },
            resultMessage = { result ->
                if (result == ArcadeResult.WON) "Semua buah habis! ${game.eaten}/${game.goal}"
                else "Ronde selesai. ${game.eaten}/${game.goal} buah"
            },
            metrics = { mapOf(RoundMetric.FRUIT to game.eaten.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            directionControls = listOf(
                Control("\u2190", "Kiri") { board.steer(SnakeDirection.LEFT) },
                Control("\u2191", "Atas") { board.steer(SnakeDirection.UP) },
                Control("\u2193", "Bawah") { board.steer(SnakeDirection.DOWN) },
                Control("\u2192", "Kanan") { board.steer(SnakeDirection.RIGHT) }
            )
        )
    }
}
