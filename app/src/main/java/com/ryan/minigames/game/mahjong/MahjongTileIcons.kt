package com.ryan.minigames.game.mahjong

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface

internal class MahjongTileIcons {
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val cornerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.LEFT
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val textBounds = Rect()
    private val rectTmp = RectF()

    private val green = Color.rgb(22, 128, 72)
    private val darkGreen = Color.rgb(15, 86, 48)
    private val red = Color.rgb(198, 36, 46)
    private val blue = Color.rgb(28, 78, 168)
    private val gold = Color.rgb(214, 152, 24)

    fun drawTileFaceArt(canvas: Canvas, symbol: MahjongSymbol, face: RectF) {
        val w = face.width()
        val h = face.height()
        val padX = w * 0.11f
        val padTop = h * 0.10f
        val padBottom = h * 0.09f

        // Corner index label (clear at a glance for all suits)
        val cornerText = when (symbol.suit) {
            MahjongSuit.DRAGON -> when (symbol.valueStr) {
                "R" -> "中"
                "G" -> "發"
                else -> "白"
            }
            else -> symbol.valueStr
        }
        cornerPaint.color = symbol.ink
        cornerPaint.textSize = (w * 0.24f).coerceAtLeast(8f)
        canvas.drawText(cornerText, face.left + w * 0.11f, face.top + h * 0.22f, cornerPaint)

        // Main art box
        val artLeft = face.left + padX
        val artRight = face.right - padX
        val artTop = face.top + h * 0.22f
        val artBottom = face.bottom - padBottom
        val artW = artRight - artLeft
        val artH = artBottom - artTop
        val cx = (artLeft + artRight) / 2f
        val cy = (artTop + artBottom) / 2f

        when (symbol.suit) {
            MahjongSuit.BAMBOO -> drawBamboo(canvas, symbol.valueStr.toIntOrNull() ?: 1, artLeft, artTop, artW, artH)
            MahjongSuit.CIRCLE -> drawCircles(canvas, symbol.valueStr.toIntOrNull() ?: 1, artLeft, artTop, artW, artH)
            MahjongSuit.CHAR -> drawChar(canvas, symbol.valueStr.toIntOrNull() ?: 1, cx, cy, artW, artH)
            MahjongSuit.WIND -> drawWind(canvas, symbol.valueStr, cx, cy, artW, artH)
            MahjongSuit.DRAGON -> drawDragon(canvas, symbol.valueStr, artLeft, artTop, artW, artH)
        }
    }

    private fun drawBamboo(canvas: Canvas, num: Int, left: Float, top: Float, w: Float, h: Float) {
        if (num == 1) {
            // Classic Bamboo-1 stylized emerald & crimson bird/medallion
            val cx = left + w / 2f
            val cy = top + h / 2f
            val r = minOf(w, h) * 0.42f
            fillPaint.color = Color.argb(38, 22, 128, 72)
            canvas.drawCircle(cx, cy, r, fillPaint)
            strokePaint.color = green
            strokePaint.strokeWidth = (w * 0.06f).coerceAtLeast(1.5f)
            canvas.drawCircle(cx, cy, r * 0.86f, strokePaint)
            // Bird body + wing + crest
            fillPaint.color = green
            canvas.drawOval(cx - r * 0.45f, cy - r * 0.18f, cx + r * 0.48f, cy + r * 0.44f, fillPaint)
            fillPaint.color = red
            canvas.drawCircle(cx - r * 0.18f, cy - r * 0.34f, r * 0.22f, fillPaint)
            fillPaint.color = gold
            canvas.drawCircle(cx - r * 0.42f, cy - r * 0.34f, r * 0.09f, fillPaint)
            // Tail feathers
            strokePaint.color = blue
            strokePaint.strokeWidth = (w * 0.07f).coerceAtLeast(1.6f)
            canvas.drawLine(cx + r * 0.32f, cy + r * 0.12f, cx + r * 0.65f, cy - r * 0.28f, strokePaint)
            canvas.drawLine(cx + r * 0.36f, cy + r * 0.24f, cx + r * 0.68f, cy + r * 0.04f, strokePaint)
            return
        }

        // Authentic bamboo stick coordinates (normalized 0..1) + colors
        val sticks: List<Triple<Float, Float, Int>> = when (num) {
            2 -> listOf(Triple(0.5f, 0.26f, blue), Triple(0.5f, 0.74f, green))
            3 -> listOf(Triple(0.5f, 0.24f, blue), Triple(0.28f, 0.74f, green), Triple(0.72f, 0.74f, green))
            4 -> listOf(Triple(0.28f, 0.26f, blue), Triple(0.72f, 0.26f, green), Triple(0.28f, 0.74f, green), Triple(0.72f, 0.74f, blue))
            5 -> listOf(Triple(0.24f, 0.24f, green), Triple(0.76f, 0.24f, blue), Triple(0.50f, 0.50f, red), Triple(0.24f, 0.76f, blue), Triple(0.76f, 0.76f, green))
            6 -> listOf(
                Triple(0.24f, 0.26f, green), Triple(0.50f, 0.26f, green), Triple(0.76f, 0.26f, green),
                Triple(0.24f, 0.74f, blue), Triple(0.50f, 0.74f, blue), Triple(0.76f, 0.74f, blue)
            )
            7 -> listOf(
                Triple(0.50f, 0.17f, red),
                Triple(0.24f, 0.50f, green), Triple(0.50f, 0.50f, blue), Triple(0.76f, 0.50f, green),
                Triple(0.24f, 0.82f, green), Triple(0.50f, 0.82f, blue), Triple(0.76f, 0.82f, green)
            )
            8 -> listOf(
                Triple(0.22f, 0.22f, green), Triple(0.50f, 0.22f, green), Triple(0.78f, 0.22f, green),
                Triple(0.35f, 0.50f, blue), Triple(0.65f, 0.50f, blue),
                Triple(0.22f, 0.78f, green), Triple(0.50f, 0.78f, green), Triple(0.78f, 0.78f, green)
            )
            else -> listOf( // 9
                Triple(0.22f, 0.18f, red), Triple(0.50f, 0.18f, blue), Triple(0.78f, 0.18f, green),
                Triple(0.22f, 0.50f, red), Triple(0.50f, 0.50f, blue), Triple(0.78f, 0.50f, green),
                Triple(0.22f, 0.82f, red), Triple(0.50f, 0.82f, blue), Triple(0.78f, 0.82f, green)
            )
        }

        val stickH = if (num >= 7) h * 0.24f else h * 0.34f
        val stickW = if (num >= 6) w * 0.13f else w * 0.16f
        for ((nx, ny, col) in sticks) {
            val sx = left + nx * w
            val sy = top + ny * h
            drawSingleBambooStick(canvas, sx, sy, stickW, stickH, col)
        }
    }

    private fun drawSingleBambooStick(canvas: Canvas, cx: Float, cy: Float, w: Float, h: Float, color: Int) {
        val halfW = w / 2f
        val halfH = h / 2f
        fillPaint.color = color
        rectTmp.set(cx - halfW, cy - halfH, cx + halfW, cy + halfH)
        canvas.drawRoundRect(rectTmp, halfW, halfW, fillPaint)
        // Center bamboo joint notch
        strokePaint.color = Color.rgb(255, 250, 236)
        strokePaint.strokeWidth = (w * 0.26f).coerceAtLeast(1f)
        canvas.drawLine(cx - halfW * 0.9f, cy, cx + halfW * 0.9f, cy, strokePaint)
    }

    private fun drawCircles(canvas: Canvas, num: Int, left: Float, top: Float, w: Float, h: Float) {
        if (num == 1) {
            // Ornate large 1-Circle flower coin
            val cx = left + w / 2f
            val cy = top + h / 2f
            val r = minOf(w, h) * 0.44f
            fillPaint.color = green
            canvas.drawCircle(cx, cy, r, fillPaint)
            fillPaint.color = Color.rgb(255, 251, 240)
            canvas.drawCircle(cx, cy, r * 0.72f, fillPaint)
            fillPaint.color = red
            canvas.drawCircle(cx, cy, r * 0.46f, fillPaint)
            fillPaint.color = 0xFFF9F4EA.toInt()
            canvas.drawCircle(cx, cy, r * 0.18f, fillPaint)
            return
        }

        val coins: List<Triple<Float, Float, Int>> = when (num) {
            2 -> listOf(Triple(0.5f, 0.27f, green), Triple(0.5f, 0.73f, blue))
            3 -> listOf(Triple(0.26f, 0.22f, blue), Triple(0.50f, 0.50f, red), Triple(0.74f, 0.78f, green))
            4 -> listOf(Triple(0.28f, 0.26f, blue), Triple(0.72f, 0.26f, green), Triple(0.28f, 0.74f, green), Triple(0.72f, 0.74f, blue))
            5 -> listOf(Triple(0.25f, 0.24f, blue), Triple(0.75f, 0.24f, green), Triple(0.50f, 0.50f, red), Triple(0.25f, 0.76f, green), Triple(0.75f, 0.76f, blue))
            6 -> listOf(
                Triple(0.30f, 0.20f, green), Triple(0.70f, 0.20f, green),
                Triple(0.30f, 0.52f, red), Triple(0.70f, 0.52f, red),
                Triple(0.30f, 0.82f, red), Triple(0.70f, 0.82f, red)
            )
            7 -> listOf(
                Triple(0.24f, 0.16f, green), Triple(0.50f, 0.25f, green), Triple(0.76f, 0.34f, green),
                Triple(0.30f, 0.62f, red), Triple(0.70f, 0.62f, red),
                Triple(0.30f, 0.86f, red), Triple(0.70f, 0.86f, red)
            )
            8 -> listOf(
                Triple(0.30f, 0.15f, blue), Triple(0.70f, 0.15f, blue),
                Triple(0.30f, 0.38f, blue), Triple(0.70f, 0.38f, blue),
                Triple(0.30f, 0.62f, blue), Triple(0.70f, 0.62f, blue),
                Triple(0.30f, 0.85f, blue), Triple(0.70f, 0.85f, blue)
            )
            else -> listOf( // 9
                Triple(0.22f, 0.20f, green), Triple(0.50f, 0.20f, green), Triple(0.78f, 0.20f, green),
                Triple(0.22f, 0.50f, red), Triple(0.50f, 0.50f, red), Triple(0.78f, 0.50f, red),
                Triple(0.22f, 0.80f, blue), Triple(0.50f, 0.80f, blue), Triple(0.78f, 0.80f, blue)
            )
        }

        val r = when {
            num <= 3 -> minOf(w, h) * 0.21f
            num <= 5 -> minOf(w, h) * 0.18f
            num <= 7 -> minOf(w, h) * 0.145f
            else -> minOf(w, h) * 0.13f
        }
        for ((nx, ny, col) in coins) {
            val cx = left + nx * w
            val cy = top + ny * h
            fillPaint.color = col
            canvas.drawCircle(cx, cy, r, fillPaint)
            fillPaint.color = Color.rgb(255, 251, 240)
            canvas.drawCircle(cx, cy, r * 0.44f, fillPaint)
            fillPaint.color = col
            canvas.drawCircle(cx, cy, r * 0.20f, fillPaint)
        }
    }

    private fun drawChar(canvas: Canvas, num: Int, cx: Float, cy: Float, w: Float, h: Float) {
        val kanji = arrayOf("一", "二", "三", "四", "五", "六", "七", "八", "九")[(num - 1).coerceIn(0, 8)]
        textPaint.color = Color.rgb(22, 46, 98)
        textPaint.textSize = minOf(w * 0.62f, h * 0.46f)
        drawCentered(canvas, kanji, cx, cy - h * 0.20f)

        textPaint.color = red
        textPaint.textSize = minOf(w * 0.68f, h * 0.50f)
        drawCentered(canvas, "萬", cx, cy + h * 0.26f)
    }

    private fun drawWind(canvas: Canvas, dir: String, cx: Float, cy: Float, w: Float, h: Float) {
        val kanji = when (dir) {
            "E" -> "東"
            "S" -> "南"
            "W" -> "西"
            else -> "北"
        }
        val r = minOf(w, h) * 0.44f
        fillPaint.color = Color.argb(24, 29, 53, 87)
        canvas.drawCircle(cx, cy, r, fillPaint)
        strokePaint.color = Color.argb(120, 29, 53, 87)
        strokePaint.strokeWidth = (w * 0.045f).coerceAtLeast(1.2f)
        canvas.drawCircle(cx, cy, r, strokePaint)

        textPaint.color = Color.rgb(25, 42, 74)
        textPaint.textSize = minOf(w * 0.72f, h * 0.66f)
        drawCentered(canvas, kanji, cx, cy)
    }

    private fun drawDragon(canvas: Canvas, type: String, left: Float, top: Float, w: Float, h: Float) {
        val cx = left + w / 2f
        val cy = top + h / 2f
        when (type) {
            "R" -> {
                textPaint.color = red
                textPaint.textSize = minOf(w * 0.80f, h * 0.74f)
                drawCentered(canvas, "中", cx, cy)
            }
            "G" -> {
                textPaint.color = darkGreen
                textPaint.textSize = minOf(w * 0.78f, h * 0.72f)
                drawCentered(canvas, "發", cx, cy)
            }
            else -> {
                // Classic White Dragon ornate blue double frame
                val padX = w * 0.14f
                val padY = h * 0.12f
                strokePaint.color = blue
                strokePaint.strokeWidth = (w * 0.075f).coerceAtLeast(2f)
                rectTmp.set(left + padX, top + padY, left + w - padX, top + h - padY)
                canvas.drawRoundRect(rectTmp, w * 0.10f, w * 0.10f, strokePaint)
                strokePaint.strokeWidth = (w * 0.035f).coerceAtLeast(1f)
                rectTmp.inset(w * 0.10f, h * 0.09f)
                canvas.drawRoundRect(rectTmp, w * 0.06f, w * 0.06f, strokePaint)
            }
        }
    }

    private fun drawCentered(canvas: Canvas, text: String, cx: Float, cy: Float) {
        textPaint.getTextBounds(text, 0, text.length, textBounds)
        canvas.drawText(text, cx, cy - textBounds.exactCenterY(), textPaint)
    }
}
