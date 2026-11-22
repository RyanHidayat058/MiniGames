package com.ryan.minigames.ui.hanoi

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.hanoi.HanoiBoard
import com.ryan.minigames.game.hanoi.HanoiGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class HanoiFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.HANOI
    override val icon = R.drawable.dashboard_game_hanoi
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Pindahkan semua cakram dari A ke C. Ketuk tiang asal dan tujuan, atau seret. Pindahkan cakram teratas ke tiang kosong atau ke atas cakram yang lebih besar."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = HanoiGame(3 + mode, saved)
        val board = HanoiBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${game.count} cakram",
            progress = { "Pindahkan semua cakram ke C.\n${game.moves} langkah / minimum ${game.minimum}" },
            resultMessage = { "Menara selesai! ${game.moves} langkah." },
            metrics = { mapOf(RoundMetric.MOVES to game.moves.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
