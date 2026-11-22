package com.ryan.minigames.ui.memorygrid

import android.content.Context
import com.ryan.minigames.R
import com.ryan.minigames.data.preferences.RoundMetric
import com.ryan.minigames.data.preferences.TrackedGame
import com.ryan.minigames.game.memorygrid.MemoryDifficulty
import com.ryan.minigames.game.memorygrid.MemoryGridBoard
import com.ryan.minigames.game.memorygrid.MemoryGridGame
import com.ryan.minigames.ui.common.ArcadeFragment
import com.ryan.minigames.ui.common.ArcadeResult
import org.json.JSONObject

internal class MemoryGridFragment : ArcadeFragment() {
    override val trackedGame = TrackedGame.MEMORY_GRID
    override val icon = R.drawable.dashboard_game_memory_grid
    override val modeMenuTitle = "Pilih tingkat"
    override val modes = trackedGame.modes
    override val startsPaused = true
    override val instructions = "Hafalkan posisi angka saat muncul. Setelah tertutup, ketuk lokasinya berurutan mulai dari 1. Makin sulit, makin banyak angka dan waktu intip makin singkat."

    override fun createRound(context: Context, mode: Int, stage: Int, saved: JSONObject?): ArcadeRound {
        val game = MemoryGridGame(MemoryDifficulty.entries[mode], saved = saved)
        val board = MemoryGridBoard(context, game)
        return ArcadeRound(
            board = board,
            caption = "${modes[mode]} / ${game.count} angka",
            progress = { if (game.preview > 0f) "Hafalkan posisi angka" else "${game.next}/${game.count} tepat / Cari angka ${minOf(game.next + 1, game.count)}" },
            resultMessage = { result ->
                if (result == ArcadeResult.WON) "Urutan tepat! ${game.count}/${game.count} angka."
                else "Urutan salah. ${game.next}/${game.count} angka tepat."
            },
            metrics = { mapOf(RoundMetric.SCORE to game.next.toLong(), RoundMetric.MISTAKES to if (game.result == ArcadeResult.LOST) 1L else 0L) },
            controls = emptyList(),
            snapshot = game::snapshot,
            menuTitle = "PILIH TINGKAT"
        )
    }
}
