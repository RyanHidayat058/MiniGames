package com.ryan.minigames.game.lightsout

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard

internal class LightsBoard(context: Context, private val game: LightsGame) : PuzzleGridBoard(context, LightsGame.SIZE), HasCustomTouchSound {
    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }
    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = .90f
    private val changed = FloatArray(25) { Float.NEGATIVE_INFINITY }

    init { contentDescription = "Papan Lights Out, 25 lampu" }

    override fun advance(dt: Float) = Unit

    override fun tapCell(index: Int) {
        val mask = LightsGame.toggleMask(index)
        game.press(index)
        for (i in changed.indices) if (mask and (1 shl i) != 0) changed[i] = elapsed
        if (game.won) {
            sound.playLightsWin()
            for (i in listOf(6, 12, 18)) {
                val center = tileRect(i)
                burst(center.centerX(), center.centerY(), 0xFFFFDD7C.toInt(), 10)
            }
        } else {
            val turnedOn = game.bits and (1 shl index) != 0
            sound.playLightsToggle(turnedOn)
        }
        onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f, 0f, 1000f, 1000f, 34f, 0xFF0E172C.toInt())
        rect(canvas, 9f, 9f, 991f, 991f, 26f, 0xFF1D2B47.toInt())
        for (i in changed.indices) {
            val bounds = tileRect(i, 8f)
            val age = elapsed + endTime - changed[i]
            val level = ((age / .19f).coerceIn(0f, 1f))
            val lit = game.bits and (1 shl i) != 0
            val strength = if (lit) level else 1f - level
            val wave = if (game.won) pulse(endTime - (i / 5 + i % 5) * .051f, .40f) else 0f
            val light = maxOf(strength, wave * .68f)
            val fill = ColorUtils.blendARGB(0xFF354968.toInt(), 0xFFF7D47D.toInt(), light)
            rect(canvas, bounds.left, bounds.top, bounds.right, bounds.bottom, 24f, fill)
            val x = bounds.centerX()
            val y = bounds.centerY()
            paint.color = ColorUtils.blendARGB(0xFF7A8EAB.toInt(), 0xFFFFF2B9.toInt(), light)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 8f + light * 9f
            canvas.drawCircle(x, y, tile * (.18f + light * .052f), paint)
            paint.style = Paint.Style.FILL
            canvas.drawCircle(x, y, tile * .042f, paint)
        }
    }
}
