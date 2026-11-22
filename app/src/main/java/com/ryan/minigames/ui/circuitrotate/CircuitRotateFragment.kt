package com.ryan.minigames.ui.circuitrotate

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.circuitrotate.CircuitBoard
import com.ryan.minigames.game.circuitrotate.CircuitGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class CircuitRotateFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.CIRCUIT_ROTATE
    override val icon = R.drawable.dashboard_game_circuit_rotate
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Ketuk keping untuk memutar kabel 90 derajat. Nyalakan semua terminal dari sumber kuning dan hilangkan titik bocor merah."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = CircuitGame(5 + mode, saved = saved)
        val board = CircuitBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${game.size} \u00D7 ${game.size}",
            progress = { "${game.activeTerminals}/${game.terminals.size} terminal / ${game.leakCount} keping bocor" },
            resultMessage = { "Semua terminal menyala! ${game.moves} putaran." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
