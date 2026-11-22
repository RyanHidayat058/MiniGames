package com.ryan.minigames.ui.sokoban

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.sokoban.SokobanBoard
import com.ryan.minigames.game.sokoban.SokobanGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class SokobanFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.SOKOBAN
    override val icon = R.drawable.dashboard_game_sokoban
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Pakai D-pad atau usap papan untuk berjalan. Dorong peti ke semua target hijau. Tekan Ulang kalau peti terjebak."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = SokobanGame(2 + mode, saved = saved)
        val board = SokobanBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${mode + 2} peti",
            progress = { "${game.covered}/${game.boxes.size} peti tepat / ${game.moves} langkah" },
            resultMessage = { "Semua peti di target! ${game.moves} langkah." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = listOf(Control("ULANG") { board.restart() }),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT",
            directionControls = listOf(
                arrow("\u2190", "Kiri", -1, board),
                arrow("\u2191", "Atas", -SokobanGame.SIZE, board),
                arrow("\u2193", "Bawah", SokobanGame.SIZE, board),
                arrow("\u2192", "Kanan", 1, board)
            )
        )
    }

    private fun arrow(label: String, description: String, delta: Int, board: SokobanBoard) =
        Control(label, description, whilePressed = { board.holdDirection(if (it) delta else null) }) {
            board.steer(delta)
        }
}
