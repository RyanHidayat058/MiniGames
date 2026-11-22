package com.ryan.minigames.ui.shikaku

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.shikaku.ShikakuBoard
import com.ryan.minigames.game.shikaku.ShikakuGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class ShikakuFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.SHIKAKU
    override val icon = R.drawable.dashboard_game_shikaku
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Seret antara dua sudut, atau ketuk keduanya. Setiap persegi panjang harus memuat satu angka yang sama dengan luasnya. Ketuk area yang sudah dibuat untuk menghapusnya."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = ShikakuGame(5 + mode, saved = saved)
        val board = ShikakuBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${game.size} \u00d7 ${game.size}",
            progress = { "${game.rectangles.size}/${game.clueCount} area / ${game.moves} langkah" },
            resultMessage = { "Papan terisi tepat! ${game.moves} langkah." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
