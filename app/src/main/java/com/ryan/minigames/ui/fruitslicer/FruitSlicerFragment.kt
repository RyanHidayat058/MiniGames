package com.ryan.minigames.ui.fruitslicer

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.fruitslicer.FruitSlicerBoard
import com.ryan.minigames.game.fruitslicer.FruitSlicerGame
import com.ryan.minigames.ui.common.ArcadeFragment
import org.json.JSONObject

internal class FruitSlicerFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.FRUIT_SLICER
    override val icon = R.drawable.dashboard_game_fruit_slicer
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val instructions = "Gesek untuk memotong buah. Potong berturut-turut untuk pengali hingga x5. Mode Mudah memiliki 3 nyawa, sedangkan mode Sulit hanya 1 nyawa (sekali kena bom langsung kalah)."
    override val startsPaused = true
    override val isEndless = true

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = FruitSlicerGame(hard = mode == 1, saved = saved)
        val board = FruitSlicerBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = modes[mode],
            progress = { "${game.score} poin / ${game.lives} nyawa / Kombo ${game.combo} (x${game.multiplier})" },
            resultMessage = { "Nyawa habis. ${game.score} poin / Kombo terbaik ${game.bestCombo}." },
            metrics = { mapOf(RoundMetric.SCORE to game.score.toLong(), RoundMetric.FRUIT to game.sliced.toLong(),
                RoundMetric.COMBO to game.bestCombo.toLong(), RoundMetric.MISTAKES to game.missed.toLong(),
                RoundMetric.BOMBS to game.bombHits.toLong()) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
