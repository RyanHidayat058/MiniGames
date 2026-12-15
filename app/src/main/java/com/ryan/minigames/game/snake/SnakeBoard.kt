package com.ryan.minigames.game.snake

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Picture
import android.graphics.RectF
import android.view.KeyEvent
import android.view.MotionEvent
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeBoard
import com.ryan.minigames.ui.common.ArcadeResult
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

internal class SnakeBoard(
    context: Context,
    val game: SnakeGame,
    restored: Boolean
) : ArcadeBoard(context), HasCustomTouchSound {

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
            if (SnakeCell(x, y) !in game.obstacles) {
                floorPaint.color = 0xFF527564.toInt()
                canvas.drawCircle(center(x), center(y), 2.8f, floorPaint)
            }
        }
        // Pre-render static WALL and ROCK obstacles
        for ((pos, terrain) in game.obstacles) {
            when (terrain) {
                SnakeTerrain.WALL -> drawWallCell(canvas, floorPaint, pos.x, pos.y)
                SnakeTerrain.ROCK -> drawRockCell(canvas, floorPaint, pos.x, pos.y)
                SnakeTerrain.POND -> Unit // drawn dynamically with water ripples
            }
        }
        endRecording()
    }

    private val pondCells: List<SnakeCell> = game.obstacles
        .filterValues { it == SnakeTerrain.POND }
        .keys
        .toList()

    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
    }
    private val wrapDash = DashPathEffect(floatArrayOf(22f, 16f), 0f)

    private val fruitColors = intArrayOf(0xFFF96B72.toInt(), 0xFFFFAA45.toInt(), 0xFFB78AFC.toInt())
    private var previous = game.segments.toList()
    private var tick = game.tickSeconds
    private var step = if (restored) 0f else tick
    private var swipeX = 0f
    private var swipeY = 0f
    private var lastMeal: SnakeFruit? = null
    private var mealTime = -1f
    private var faceAngle = atan2(game.direction.dy.toFloat(), game.direction.dx.toFloat())

    // Ambient irregular snake hissing timer (short & long variations)
    private val hissRng = Random(System.nanoTime())
    private var nextHissIn = 3.6f + hissRng.nextFloat() * 4.2f

    var isPaused: Boolean = false
    var onAutoResume: (() -> Unit)? = null

    init {
        isFocusable = true
        contentDescription = "Papan Snake. Usap untuk mengarahkan ular."
    }

    fun steer(direction: SnakeDirection) {
        if (result != ArcadeResult.PLAYING) return
        if (isPaused) {
            onAutoResume?.invoke()
        }
        if (!acceptsInput) return
        game.turn(direction)
    }

    override fun advance(dt: Float) {
        if (isPaused) return
        // Random ambient hissing while actively playing
        if (result == ArcadeResult.PLAYING) {
            nextHissIn -= dt
            if (nextHissIn <= 0f) {
                val longHiss = hissRng.nextFloat() < 0.42f
                val pitch = 0.88f + hissRng.nextFloat() * 0.25f
                MiniGamesApplication.instance.soundManager.playSnHiss(longHiss, pitch)
                nextHissIn = 5.4f + hissRng.nextFloat() * 7.6f
            }
        }

        step += dt
        if (step >= tick) {
            step -= tick
            tick = game.tickSeconds
            previous = game.segments.toList()
            val fruit = game.advance()
            val sound = MiniGamesApplication.instance.soundManager
            if (fruit != null) {
                lastMeal = fruit
                mealTime = elapsed
                burst(center(fruit.cell.x), center(fruit.cell.y), fruitColors[fruit.kind], 18)
                if (result == ArcadeResult.WON) {
                    sound.playSnWin()
                } else {
                    sound.playSnEat(game.eaten)
                }
                onProgress?.invoke()
            }
            if (result == ArcadeResult.LOST) {
                val head = game.segments.first()
                burst(center(head.x), center(head.y), 0xFFFF746D.toInt(), 24)
                when (game.lossReason) {
                    SnakeLossReason.SELF_BITE -> sound.playSnBiteSelf()
                    SnakeLossReason.WALL_OR_OBSTACLE -> sound.playSnHitWall()
                    SnakeLossReason.NONE -> Unit
                }
            }
        }
        val heading = game.nextDirection
        val target = atan2(heading.dy.toFloat(), heading.dx.toFloat())
        val difference = target - faceAngle
        faceAngle += atan2(sin(difference), cos(difference)) * (1f - exp(-20f * dt))
    }

    override fun drawArena(canvas: Canvas) {
        val background = if (result == ArcadeResult.WON) 0xFF173D35.toInt() else 0xFF18392E.toInt()
        rect(canvas, 0f, 0f, 1000f, boardBottom, 31f, 0xFF231E1A.toInt())
        canvas.save()
        canvas.clipPath(shape)
        rect(canvas, 7f, 7f, 993f, boardBottom - 7f, 25f, background)
        if (result != ArcadeResult.WON) {
            canvas.drawPicture(floorGrid)
            drawPonds(canvas)
            for (fruit in game.fruits) drawFruit(canvas, fruit)
        }
        if (result == ArcadeResult.PLAYING) lastMeal?.let { fruit ->
            val phase = ((elapsed - mealTime) / 0.34f).coerceIn(0f, 1f)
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

        // Subtle arena edge cue: dashed emerald for Wrap, solid brick-amber for Solid Wall
        if (game.wraps) {
            borderPaint.color = 0x8864FFDA.toInt()
            borderPaint.pathEffect = wrapDash
        } else {
            borderPaint.color = 0xCCEF6C57.toInt()
            borderPaint.pathEffect = null
        }
        canvas.drawRoundRect(10f, 10f, 990f, boardBottom - 10f, 22f, 22f, borderPaint)

        canvas.restore()
    }

    private fun drawWallCell(canvas: Canvas, p: Paint, gx: Int, gy: Int) {
        val l = gx * cell + 3f
        val t = gy * cell + 3f
        val r = (gx + 1) * cell - 3f
        val b = (gy + 1) * cell - 3f
        // Drop shadow
        p.color = 0x55000000
        canvas.drawRoundRect(l + 2f, t + 4f, r + 2f, b + 4f, 8f, 8f, p)
        // Main terracotta brick body
        p.color = 0xFF9C5242.toInt()
        canvas.drawRoundRect(l, t, r, b, 8f, 8f, p)
        // Top highlight bevel
        p.color = 0xFFBC6C5B.toInt()
        canvas.drawRoundRect(l + 3f, t + 3f, r - 3f, t + (b - t) * 0.42f, 5f, 5f, p)
        // Brick mortar lines
        p.color = 0xFF5D2F26.toInt()
        p.strokeWidth = 3f
        val midY = (t + b) * 0.5f
        val midX = (l + r) * 0.5f
        canvas.drawLine(l + 3f, midY, r - 3f, midY, p)
        canvas.drawLine(midX, t + 3f, midX, midY, p)
        // Crisp dark outline
        p.style = Paint.Style.STROKE
        p.color = 0xFF2B1612.toInt()
        p.strokeWidth = 3f
        canvas.drawRoundRect(l, t, r, b, 8f, 8f, p)
        p.style = Paint.Style.FILL
    }

    private fun drawRockCell(canvas: Canvas, p: Paint, gx: Int, gy: Int) {
        val cx = center(gx)
        val cy = center(gy)
        val rad = cell * 0.41f
        // Shadow
        p.color = 0x55000000
        canvas.drawOval(cx - rad, cy - rad * 0.65f + 6f, cx + rad, cy + rad * 0.95f + 6f, p)
        // Main stone
        p.color = 0xFF7D8996.toInt()
        canvas.drawOval(cx - rad, cy - rad * 0.88f, cx + rad, cy + rad * 0.88f, p)
        // Lower shade
        p.color = 0xFF5A6572.toInt()
        canvas.drawOval(cx - rad * 0.78f, cy, cx + rad * 0.82f, cy + rad * 0.78f, p)
        // Top highlight
        p.color = 0xFFB2BECB.toInt()
        canvas.drawOval(cx - rad * 0.60f, cy - rad * 0.68f, cx + rad * 0.25f, cy - rad * 0.12f, p)
        // Outline
        p.style = Paint.Style.STROKE
        p.color = 0xFF283038.toInt()
        p.strokeWidth = 3f
        canvas.drawOval(cx - rad, cy - rad * 0.88f, cx + rad, cy + rad * 0.88f, p)
        p.style = Paint.Style.FILL
    }

    private fun drawPonds(canvas: Canvas) {
        if (pondCells.isEmpty()) return
        for (pos in pondCells) {
            val l = pos.x * cell + 2f
            val t = pos.y * cell + 2f
            val r = (pos.x + 1) * cell - 2f
            val b = (pos.y + 1) * cell - 2f
            // Mossy pond rim
            paint.color = 0xFF145C68.toInt()
            canvas.drawRoundRect(l, t, r, b, 12f, 12f, paint)
            // Deep turquoise water
            paint.color = 0xFF289EB8.toInt()
            canvas.drawRoundRect(l + 4f, t + 4f, r - 4f, b - 4f, 9f, 9f, paint)
            // Animated wave shimmer
            val waveShift = sin(elapsed * 3.2f + pos.x * 1.1f + pos.y * 0.7f) * 5f
            paint.color = 0x88B4F2FF.toInt()
            paint.strokeWidth = 3.2f
            paint.strokeCap = Paint.Cap.ROUND
            val cy1 = t + (b - t) * 0.38f
            val cy2 = t + (b - t) * 0.66f
            canvas.drawLine(l + 14f + waveShift, cy1, r - 18f + waveShift, cy1, paint)
            canvas.drawLine(l + 18f - waveShift, cy2, r - 14f - waveShift, cy2, paint)
        }
    }

    private fun center(index: Int) = (index + 0.5f) * cell

    private fun drawFruit(canvas: Canvas, fruit: SnakeFruit) {
        val x = center(fruit.cell.x)
        val y = center(fruit.cell.y) + sin(elapsed * 5f + fruit.cell.x) * 3f
        val radius = cell * 0.32f
        paint.color = 0xAA0D2117.toInt()
        canvas.drawOval(x - radius, y + radius * 0.53f, x + radius, y + radius * 1.04f, paint)
        paint.color = fruitColors[fruit.kind]
        when (fruit.kind) {
            0 -> {
                canvas.drawCircle(x - radius * 0.36f, y + 2f, radius * 0.72f, paint)
                canvas.drawCircle(x + radius * 0.36f, y + 2f, radius * 0.72f, paint)
                canvas.drawOval(x - radius * 0.72f, y, x + radius * 0.72f, y + radius * 0.94f, paint)
            }
            1 -> canvas.drawCircle(x, y, radius, paint)
            else -> {
                canvas.drawCircle(x - radius * 0.42f, y - radius * 0.16f, radius * 0.56f, paint)
                canvas.drawCircle(x + radius * 0.42f, y - radius * 0.16f, radius * 0.56f, paint)
                canvas.drawCircle(x, y + radius * 0.39f, radius * 0.58f, paint)
            }
        }
        paint.color = 0xFFADEA6E.toInt()
        canvas.drawOval(x, y - radius * 1.15f, x + radius * 0.69f, y - radius * 0.78f, paint)
        paint.color = 0xCCFFFFFF.toInt()
        canvas.drawCircle(x - radius * 0.48f, y - radius * 0.3f, radius * 0.17f, paint)
    }

    private fun drawSegment(canvas: Canvas, positions: List<SnakePosition>, index: Int) {
        val point = positions[index]
        val next = positions.getOrNull(index + 1)
        val wave = if (result == ArcadeResult.WON) {
            val phase = ((endTime - index * 0.034f) / 0.43f).coerceIn(0f, 1f)
            sin(phase * Math.PI.toFloat()) * 13f
        } else 0f
        val eatPulse = if (index == 0 && mealTime >= 0f && result == ArcadeResult.PLAYING) {
            sin(((elapsed - mealTime) / 0.27f).coerceIn(0f, 1f) * Math.PI.toFloat()) * 10f
        } else 0f
        val fading = if (result == ArcadeResult.LOST) {
            ((endTime - index * 0.027f) / 0.51f).coerceIn(0f, 1f)
        } else 0f
        val half = (cell * 0.40f + wave + eatPulse) * (1f - fading * 0.27f)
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
                    val ex = x + faceX * half * 0.37f + faceY * side * half * 0.38f
                    val ey = y + faceY * half * 0.37f - faceX * side * half * 0.38f
                    paint.color = 0xFF122B20.toInt()
                    canvas.drawCircle(ex, ey, half * 0.15f, paint)
                }
            } else {
                paint.color = 0x50F1FFAA
                canvas.drawCircle(x, y, half * 0.15f, paint)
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
                if (!arena.contains(event.x, event.y)) return false
                swipeX = event.x
                swipeY = event.y
                return true
            }
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP -> {
                val dx = event.x - swipeX
                val dy = event.y - swipeY
                if (maxOf(abs(dx), abs(dy)) > 16f * resources.displayMetrics.density) {
                    steer(
                        if (abs(dx) > abs(dy)) {
                            if (dx > 0) SnakeDirection.RIGHT else SnakeDirection.LEFT
                        } else if (dy > 0) SnakeDirection.DOWN else SnakeDirection.UP
                    )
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
