package com.ryan.minigames.ui.nonogram

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.nonogram.NonogramBoard
import com.ryan.minigames.game.nonogram.NonogramGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class NonogramFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.NONOGRAM
    override val icon = R.drawable.dashboard_game_nonogram
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Angka menunjukkan panjang kelompok kotak terisi. Pisahkan tiap kelompok dengan minimal satu kotak kosong. Pakai X untuk menandai kotak kosong."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = NonogramGame(intArrayOf(5, 7, 8)[mode], saved = saved)
        val board = NonogramBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${game.size} \u00D7 ${game.size}",
            progress = { if (game.cross) "Tanda X / ${game.moves} sentuhan" else "Isi kotak / ${game.moves} sentuhan" },
            resultMessage = { "Nonogram selesai! ${game.moves} sentuhan." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = listOf(
                Control("ISI KOTAK", isActive = { !game.cross }) { board.chooseCross(false) },
                Control("TANDA X", isActive = { game.cross }) { board.chooseCross(true) }
            ),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
