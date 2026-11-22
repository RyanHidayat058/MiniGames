package com.ryan.minigames.ui.lightsout

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.lightsout.LightsBoard
import com.ryan.minigames.game.lightsout.LightsGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class LightsOutFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.LIGHTS_OUT
    override val icon = R.drawable.dashboard_game_lights_out
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Ketuk lampu untuk membalik lampu itu dan tetangga atas, bawah, kiri, kanan. Padamkan semuanya."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = LightsGame(intArrayOf(5, 9, 14)[mode], saved = saved)
        val board = LightsBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / 5 \u00d7 5",
            progress = { "${game.lit} lampu menyala / ${game.moves} langkah" },
            resultMessage = { "Semua lampu padam! ${game.moves} langkah." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
