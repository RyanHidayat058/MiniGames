package com.ryan.minigames.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

internal enum class ArcadeResult { PLAYING, WON, LOST }

internal abstract class ArcadeBoard(context: Context) : View(context) {
    protected val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    protected val arena = RectF()
    protected var elapsed = 0f
        private set
    protected var endTime = 0f
        private set
    protected abstract val result: ArcadeResult
    protected abstract val boardRatio: Float
    private var lastCheckpoint = 0f
    val elapsedSeconds get() = elapsed
    val canSave get() = result == ArcadeResult.PLAYING
    private var lastFrame = 0L
    private var active = false
    protected val acceptsInput get() = active && result == ArcadeResult.PLAYING
    private var reported = false
    private var resultReady = false
    private val sparks = mutableListOf<Spark>()

    var onProgress: (() -> Unit)? = null
    var onRoundEnd: ((ArcadeResult, Long) -> Unit)? = null
    var onResultReady: ((ArcadeResult) -> Unit)? = null
    var onCheckpoint: (() -> Unit)? = null

    fun restoreClock(seconds: Float) {
        elapsed = seconds
        lastCheckpoint = seconds
    }

    fun runFrames(run: Boolean) {
        active = run
        lastFrame = 0L
        if (run) invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        val inset = 3f * resources.displayMetrics.density
        val boardWidth = minOf(w - 2f * inset, (h - 2f * inset) * boardRatio).coerceAtLeast(1f)
        val boardHeight = boardWidth / boardRatio
        arena.set((w - boardWidth) / 2f, (h - boardHeight) / 2f,
            (w + boardWidth) / 2f, (h + boardHeight) / 2f)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = SystemClock.uptimeMillis()
        val dt = if (active && lastFrame != 0L) ((now - lastFrame) / 1000f).coerceIn(0f, .048f) else 0f
        lastFrame = if (active) now else 0L
        if (result == ArcadeResult.PLAYING && dt > 0f) {
            elapsed += dt
            advance(dt)
            if (canSave && elapsed - lastCheckpoint >= 1.25f) {
                lastCheckpoint = elapsed
                onCheckpoint?.invoke()
            }
        }
        if (result != ArcadeResult.PLAYING) {
            endTime += dt
            if (!reported) {
                reported = true
                post { onRoundEnd?.invoke(result, elapsed.toLong()) }
            }
            if (!resultReady && endTime >= resultDelay) {
                resultReady = true
                post { onResultReady?.invoke(result) }
            }
        }

        canvas.save()
        canvas.translate(arena.left, arena.top)
        canvas.scale(arena.width() / 1000f, arena.height() / (1000f / boardRatio))
        canvas.clipRect(0f, 0f, 1000f, 1000f / boardRatio)
        drawArena(canvas)
        if (drawSparks) {
            for (spark in sparks) {
                spark.age += dt
                paint.color = spark.color
                paint.alpha = ((1f - spark.age / spark.life).coerceAtLeast(0f) * 255).toInt()
                canvas.drawCircle(
                    spark.x + spark.dx * spark.age,
                    spark.y + spark.dy * spark.age + 110f * spark.age * spark.age,
                    spark.radius, paint
                )
            }
            paint.alpha = 255
        }
        sparks.removeAll { it.age >= it.life }
        canvas.restore()
        if (active && (result == ArcadeResult.PLAYING || endTime < maxOf(1.65f, resultDelay))) {
            postInvalidateOnAnimation()
        }
    }

    protected open val drawSparks: Boolean get() = true
    protected open val resultDelay: Float get() = 0f
    protected abstract fun advance(dt: Float)
    protected abstract fun drawArena(canvas: Canvas)

    protected fun burst(x: Float, y: Float, color: Int, amount: Int = 10) {
        repeat(amount) {
            val angle = Random.nextFloat() * (2 * PI).toFloat()
            val speed = 70f + Random.nextFloat() * 260f
            sparks.add(Spark(x, y, cos(angle) * speed, sin(angle) * speed, color,
                4f + Random.nextFloat() * 9f, .28f + Random.nextFloat() * .35f))
        }
    }

    protected fun rect(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float, r: Float, color: Int) {
        paint.color = color
        canvas.drawRoundRect(left, top, right, bottom, r, r, paint)
    }

    private data class Spark(val x: Float, val y: Float, val dx: Float, val dy: Float,
                             val color: Int, val radius: Float, val life: Float, var age: Float = 0f)
}
