package com.ryan.minigames.game.mahjong

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

internal class MahjongTileIcons {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.9f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val bamboo = Path().apply {
        moveTo(5f, 21f)
        quadTo(8f, 13f, 6f, 5f)
        moveTo(11f, 21f)
        quadTo(14f, 12f, 12f, 3f)
        moveTo(17f, 21f)
        quadTo(18f, 14f, 20f, 7f)
        moveTo(5f, 13f)
        lineTo(9f, 13f)
        moveTo(10f, 9f)
        lineTo(14f, 9f)
        moveTo(15f, 15f)
        lineTo(20f, 15f)
        moveTo(16f, 7f)
        quadTo(17f, 4f, 21f, 3f)
    }
    private val rings = Path().apply {
        addCircle(12f, 12f, 8.8f, Path.Direction.CW)
        addCircle(12f, 12f, 4f, Path.Direction.CW)
    }
    private val character = Path().apply {
        moveTo(10f, 3f)
        lineTo(13f, 6f)
        moveTo(3f, 8f)
        lineTo(21f, 8f)
        moveTo(17f, 8f)
        quadTo(14f, 17f, 4f, 21f)
        moveTo(7f, 10f)
        quadTo(10f, 17f, 21f, 21f)
    }
    private val compass = Path().apply {
        addCircle(12f, 12f, 9f, Path.Direction.CW)
        moveTo(12f, 5f)
        lineTo(16f, 15f)
        lineTo(12f, 13f)
        lineTo(8f, 15f)
        close()
    }
    private val dragon = Path().apply {
        moveTo(5f, 21f)
        lineTo(7f, 15f)
        lineTo(4f, 11f)
        lineTo(8f, 10f)
        lineTo(8f, 4f)
        lineTo(12f, 7f)
        lineTo(15f, 3f)
        lineTo(15f, 8f)
        lineTo(20f, 11f)
        lineTo(22f, 15f)
        lineTo(17f, 16f)
        lineTo(14f, 14f)
        quadTo(12f, 17f, 15f, 20f)
        lineTo(11f, 21f)
        moveTo(14f, 10.8f)
        lineTo(15f, 11.1f)
    }

    fun draw(canvas: Canvas, symbol: MahjongSymbol, color: Int, cx: Float, cy: Float, size: Float) {
        val path = when (symbol.suit) {
            MahjongSuit.BAMBOO -> bamboo
            MahjongSuit.CIRCLE -> rings
            MahjongSuit.CHAR -> character
            MahjongSuit.WIND -> compass
            MahjongSuit.DRAGON -> dragon
        }
        paint.color = color
        canvas.save()
        canvas.translate(cx - size / 2, cy - size / 2)
        canvas.scale(size / 24f, size / 24f)
        if (symbol.suit == MahjongSuit.WIND) {
            val direction = when (symbol.valueStr) {
                "E" -> 90f
                "S" -> 180f
                "W" -> 270f
                else -> 0f
            }
            canvas.rotate(direction, 12f, 12f)
        }
        canvas.drawPath(path, paint)
        canvas.restore()
    }
}
