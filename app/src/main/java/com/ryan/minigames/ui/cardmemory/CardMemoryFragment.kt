package com.ryan.minigames.ui.cardmemory

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.cardmemory.CardMemoryBoard
import com.ryan.minigames.game.cardmemory.CardMemoryGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class CardMemoryFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.CARD_MEMORY
    override val icon = R.drawable.dashboard_game_card_memory
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Semua kartu bersimbol hati dan mulai tertutup. Buka dua kartu dengan angka atau huruf yang sama."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = CardMemoryGame(if (mode == 0) 10 else 14, saved = saved)
        val board = CardMemoryBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = modes[mode],
            progress = { "${game.pairs}/${game.pairCount} pasangan / ${game.tries} percobaan" },
            resultMessage = { "Semua kartu cocok! ${game.tries} percobaan." },
            metrics = { mapOf(RoundMetric.MOVES to game.tries.toLong(), RoundMetric.PAIRS to game.pairs.toLong(),
                RoundMetric.MISTAKES to game.mistakes.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
