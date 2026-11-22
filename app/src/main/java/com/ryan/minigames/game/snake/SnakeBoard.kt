package com.ryan.minigames.game.snake

import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.ArcadeBoard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Picture
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin

internal class SnakeBoard(context: Context, val game: SnakeGame, restored: Boolean) : ArcadeBoard(context) {
    override val result get() = game.result
    override val boardRatio = game.columns.toFloat() / game.rows
    override val drawSparks get() = result != ArcadeResult.WON

    private val cell = 1000f / game.columns
    private val boardBottom = cell * game.rows
    private val shape = Path().apply {
        addRoundRect(RectF(7f, 7f, 993f, boardBottom - 7f), 25f, 25f, Path.Direction.CW)
    }
    private val floorGrid = Picture().apply {
        val canvas = beginRecording(1000, ceil(boardBottom).toInt())
        val floorPaint = Paint(Paint.ANTI_ALIAS_FLAG)
        for (y in 0 until game.rows) for (x in 0 until game.columns) {
            floorPaint.color = if ((x + y) % 2 == 0) 0xFF204638.toInt() else 0xFF244D3C.toInt()
            canvas.drawRect(x * cell, y * cell, (x + 1) * cell, (y + 1) * cell, floorPaint)
            floorPaint.color = 0xFF527564.toInt()
            canvas.drawCircle(center(x), center(y), 2.8f, floorPaint)
        }
        endRecording()
    }
    private val fruitColors = intArrayOf(0xFFF96B72.toInt(), 0xFFFFAA45.toInt(), 0xFFB78AFC.toInt())
    private var previous = game.segments.toList()
    private var tick = game.tickSeconds
    private var step = if (restored) 0f else tick
    private var swipeX = 0f
    private var swipeY = 0f
    private var lastMeal: SnakeFruit? = null
    private var mealTime = -1f
    private var faceAngle = atan2(game.direction.dy.toFloat(), game.direction.dx.toFloat())

    init {
        isFocusable = true
        contentDescription = "Papan Snake. Usap untuk mengarahkan ular."
    }

    fun steer(direction: SnakeDirection) {
        if (!acceptsInput) return
        game.turn(direction)
    }

    override fun advance(dt: Float) {
        step += dt
        if (step >= tick) {
            step -= tick
            tick = game.tickSeconds
            previous = game.segments.toList()
            val fruit = game.advance()
            if (fruit != null) {
                lastMeal = fruit
                mealTime = elapsed
                burst(center(fruit.cell.x), center(fruit.cell.y), fruitColors[fruit.kind], 18)
                onProgress?.invoke()
            }
            if (result == ArcadeResult.LOST) {
                val head = game.segments.first()
                burst(center(head.x), center(head.y), 0xFFFF746D.toInt(), 24)
            }
        }
        val heading = game.nextDirection
        val target = atan2(heading.dy.toFloat(), heading.dx.toFloat())
        val difference = target - faceAngle
        faceAngle += atan2(sin(difference), cos(difference)) * (1f - exp(-20f * dt))
    }

    override fun drawArena(canvas: Canvas) {
        val background = if (result == ArcadeResult.WON) 0xFF173D35.toInt() else 0xFF18392E.toInt()
        rect(canvas, 0f, 0f, 1000f, boardBottom, 31f, Color.BLACK)
        canvas.save()
        canvas.clipPath(shape)
        rect(canvas, 7f, 7f, 993f, boardBottom - 7f, 25f, background)
        if (result != ArcadeResult.WON) {
            canvas.drawPicture(floorGrid)
            for (fruit in game.fruits) drawFruit(canvas, fruit)
        }
        if (result == ArcadeResult.PLAYING) lastMeal?.let { fruit ->
            val phase = ((elapsed - mealTime) / .34f).coerceIn(0f, 1f)
            if (phase < 1f) {
                paint.color = fruitColors[fruit.kind]
                paint.alpha = ((1f - phase) * 220).toInt()
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = (1f - phase) * 7f + 1f
                canvas.drawCircle(center(fruit.cell.x), center(fruit.cell.y), 16f + phase * cell, paint)
                paint.style = Paint.Style.FILL
                paint.alpha = 255
            }
        }

        val amount = if (result == ArcadeResult.PLAYING) (step / tick).coerceIn(0f, 1f) else 1f
        val positions = game.segments.mapIndexed { index, tile ->
            val before = previous.getOrElse(index) { tile }
            snakePosition(before, tile, previous.getOrNull(index + 1), amount, game.columns, game.rows)
        }
        for (index in positions.lastIndex downTo 0) drawSegment(canvas, positions, index)
        canvas.restore()
    }

    private fun center(index: Int) = (index + .5f) * cell

    private fun drawFruit(canvas: Canvas, fruit: SnakeFruit) {
        val x = center(fruit.cell.x)
        val y = center(fruit.cell.y) + sin(elapsed * 5f + fruit.cell.x) * 3f
        val radius = cell * .32f
        paint.color = 0xAA0D2117.toInt()
        canvas.drawOval(x-radius, y+radius*.53f, x+radius, y+radius*1.04f, paint)
        paint.color = fruitColors[fruit.kind]
        when (fruit.kind) {
            0 -> {
                canvas.drawCircle(x-radius*.36f, y+2f, radius*.72f, paint)
                canvas.drawCircle(x+radius*.36f, y+2f, radius*.72f, paint)
                canvas.drawOval(x-radius*.72f,y,x+radius*.72f,y+radius*.94f,paint)
            }
            1 -> canvas.drawCircle(x, y, radius, paint)
            else -> {
                canvas.drawCircle(x-radius*.42f, y-radius*.16f, radius*.56f, paint)
                canvas.drawCircle(x+radius*.42f, y-radius*.16f, radius*.56f, paint)
                canvas.drawCircle(x, y+radius*.39f, radius*.58f, paint)
            }
        }
        paint.color = 0xFFADEA6E.toInt()
        canvas.drawOval(x, y-radius*1.15f, x+radius*.69f, y-radius*.78f, paint)
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(x-radius*.48f, y-radius*.3f, radius*.17f, paint)
    }

    private fun drawSegment(canvas: Canvas, positions: List<SnakePosition>, index: Int) {
        val point = positions[index]
        val next = positions.getOrNull(index + 1)
        val wave = if (result == ArcadeResult.WON) {
            val phase = ((endTime - index * .034f) / .43f).coerceIn(0f, 1f)
            sin(phase * Math.PI.toFloat()) * 13f
        } else 0f
        val eatPulse = if (index == 0 && mealTime >= 0f && result == ArcadeResult.PLAYING) {
            sin(((elapsed - mealTime) / .27f).coerceIn(0f, 1f) * Math.PI.toFloat()) * 10f
        } else 0f
        val fading = if (result == ArcadeResult.LOST) {
            ((endTime - index * .027f) / .51f).coerceIn(0f, 1f)
        } else 0f
        val half = (cell * .40f + wave + eatPulse) * (1f - fading * .27f)
        val tint = when {
            result == ArcadeResult.LOST && fading > 0f -> blend(0xFFFF7770.toInt(), 0xFF577563.toInt(), fading)
            wave > 6f -> blend(0xFFBFF66B.toInt(), 0xFFFFE38F.toInt(), wave / 13f)
            index == 0 -> 0xFFCCFA72.toInt()
            index % 3 == 0 -> 0xFF82D44E.toInt()
            else -> 0xFF9AE65D.toInt()
        }
        for (shiftY in -1..1) for (shiftX in -1..1) {
            val x = point.x * cell + shiftX * 1000f
            val y = point.y * cell + shiftY * boardBottom
            if (x < -cell || y < -cell || x > 1000f + cell || y > boardBottom + cell) continue
            if (next != null) {
                var dx = (next.x - point.x) * cell
                var dy = (next.y - point.y) * cell
                if (abs(dx) > 500f) dx -= 1000f * kotlin.math.sign(dx)
                if (abs(dy) > boardBottom / 2f) dy -= boardBottom * kotlin.math.sign(dy)
                paint.color = tint
                paint.strokeWidth = half * 1.82f
                paint.strokeCap = Paint.Cap.ROUND
                canvas.drawLine(x, y, x + dx, y + dy, paint)
            }
            paint.color = tint
            canvas.drawCircle(x, y, half, paint)
            if (index == 0) {
                val faceX = cos(faceAngle)
                val faceY = sin(faceAngle)
                for (side in -1..1 step 2) {
                    val ex = x + faceX * half*.37f + faceY * side * half*.38f
                    val ey = y + faceY * half*.37f - faceX * side * half*.38f
                    paint.color = 0xFF122B20.toInt()
                    canvas.drawCircle(ex, ey, half*.15f, paint)
                }
            } else {
                paint.color = 0x50F1FFAA
                canvas.drawCircle(x, y, half*.15f, paint)
            }
        }
    }

    private fun blend(from: Int, to: Int, t: Float): Int {
        fun channel(a: Int, b: Int) = (a + (b - a) * t).toInt()
        return Color.rgb(
            channel(Color.red(from), Color.red(to)),
            channel(Color.green(from), Color.green(to)),
            channel(Color.blue(from), Color.blue(to))
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (!arena.contains(event.x,event.y)) return false
                swipeX = event.x
                swipeY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                val dx = event.x - swipeX
                val dy = event.y - swipeY
                if (maxOf(abs(dx), abs(dy)) > 16f * resources.displayMetrics.density) {
                    steer(if (abs(dx) > abs(dy)) {
                        if (dx > 0) SnakeDirection.RIGHT else SnakeDirection.LEFT
                    } else if (dy > 0) SnakeDirection.DOWN else SnakeDirection.UP)
                    swipeX = event.x
                    swipeY = event.y
                } else if (event.actionMasked == MotionEvent.ACTION_UP) performClick()
                return true
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val direction = when (keyCode) {
            KeyEvent.KEYCODE_DPAD_UP -> SnakeDirection.UP
            KeyEvent.KEYCODE_DPAD_RIGHT -> SnakeDirection.RIGHT
            KeyEvent.KEYCODE_DPAD_DOWN -> SnakeDirection.DOWN
            KeyEvent.KEYCODE_DPAD_LEFT -> SnakeDirection.LEFT
            else -> return super.onKeyDown(keyCode, event)
        }
        steer(direction)
        return true
    }

}
