package com.ryan.minigames.ui.game24

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.game24.Game24Board
import com.ryan.minigames.game.game24.Game24
import com.ryan.minigames.game.game24.Operation
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class Game24Fragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.GAME_24
    override val icon = R.drawable.dashboard_game_game24
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Pilih angka pertama, operator, lalu angka kedua. Gunakan semua empat angka tepat satu kali untuk menghasilkan 24. Hasil antara boleh berupa pecahan."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = Game24(if (mode == 0) 9 else 13, saved = saved)
        val board = Game24Board(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / angka 1\u2013${game.maxNumber}",
            progress = { board.status },
            resultMessage = { "${game.finalTerm?.expression} = 24" },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = Operation.entries.map { operation ->
                Control(operation.symbol, isActive = { board.selectedOperation == operation }) { board.choose(operation) }
            } + Control("ULANG") { board.restart() },
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
