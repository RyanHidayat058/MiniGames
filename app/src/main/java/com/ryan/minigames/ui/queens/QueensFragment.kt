package com.ryan.minigames.ui.queens

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.queens.QueensBoard
import com.ryan.minigames.game.queens.QueensGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class QueensFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.QUEENS
    override val icon = R.drawable.dashboard_game_queens
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Taruh satu mahkota di tiap baris, kolom, dan wilayah warna. Dua mahkota tidak boleh bersentuhan, termasuk di sudut. Pakai X untuk menandai kotak yang sudah pasti kosong."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = QueensGame(6 + mode, saved = saved)
        val board = QueensBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${game.size} \u00d7 ${game.size}",
            progress = { "${game.placed}/${game.size} mahkota / ${board.marking}" },
            resultMessage = { "Semua mahkota tepat! ${game.moves} langkah." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = listOf(
                Control("MAHKOTA", isActive = { !game.cross }) { board.selectCross(false) },
                Control("TANDA X", isActive = { game.cross }) { board.selectCross(true) }
            ),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
