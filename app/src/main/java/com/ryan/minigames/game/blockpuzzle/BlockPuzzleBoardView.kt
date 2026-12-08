package com.ryan.minigames.game.blockpuzzle

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.core.animation.doOnEnd
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.abs

class BlockPuzzleBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private var engine: BlockPuzzleEngine? = null

    private var cellSize: Float = 0f
    private val cellRect = RectF()

    private val bgPaint = Paint().apply {
        color = Color.parseColor("#0F172A")
        style = Paint.Style.FILL
    }

    private val checkerPaint = Paint().apply {
        color = Color.parseColor("#141E33")
        style = Paint.Style.FILL
    }

    private val gridLinePaint = Paint().apply {
        color = Color.parseColor("#1E293B")
        strokeWidth = dpToPx(0.9f)
        style = Paint.Style.STROKE
    }

    private val blockPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val bevelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val blockBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF090D16.toInt()
        strokeWidth = dpToPx(1.2f)
        style = Paint.Style.STROKE
    }

    private val ghostFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val ghostPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        strokeWidth = dpToPx(1.5f)
        style = Paint.Style.STROKE
    }

    data class BPParticle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        var size: Float,
        var rotation: Float,
        var vRot: Float,
        val color: Int,
        var alpha: Float = 1f
    )

    private val activeParticles = mutableListOf<BPParticle>()
    private var clearAnimator: android.animation.ValueAnimator? = null
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val particleStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = android.graphics.Color.BLACK
    }
    private val flashPaint = Paint().apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.WHITE
    }
    private var flashRows: List<Int> = emptyList()
    private var flashAlpha: Float = 0f

    fun triggerLineClearAnimation(clearedRows: List<Int>) {
        if (clearedRows.isEmpty() || cellSize <= 0f) return

        clearAnimator?.cancel()
        activeParticles.clear()
        flashRows = clearedRows
        flashAlpha = 0.85f

        val eng = engine
        val random = kotlin.random.Random
        for (r in clearedRows) {
            for (c in 0 until BlockPuzzleEngine.BOARD_WIDTH) {
                val color = eng?.board?.getOrNull(r)?.getOrNull(c) ?: 0
                val blockColor = if (color != 0) color else android.graphics.Color.parseColor("#B9E4E8")
                val cx = c * cellSize + cellSize / 2f
                val cy = r * cellSize + cellSize / 2f

                for (i in 0 until 4) {
                    val angle = random.nextDouble(0.0, 2 * Math.PI)
                    val speed = random.nextDouble(4.0, 12.0).toFloat()
                    val vx = (kotlin.math.cos(angle) * speed).toFloat()
                    val vy = (kotlin.math.sin(angle) * speed).toFloat() - 3.5f
                    val size = cellSize * random.nextDouble(0.25, 0.45).toFloat()
                    val rot = random.nextDouble(0.0, 360.0).toFloat()
                    val vRot = random.nextDouble(-15.0, 15.0).toFloat()

                    activeParticles.add(
                        BPParticle(
                            x = cx,
                            y = cy,
                            vx = vx,
                            vy = vy,
                            size = size,
                            rotation = rot,
                            vRot = vRot,
                            color = blockColor,
                            alpha = 1f
                        )
                    )
                }
            }
        }

        clearAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 450L
            interpolator = android.view.animation.DecelerateInterpolator()
            addUpdateListener { animator ->
                val fraction = animator.animatedFraction
                flashAlpha = (1f - fraction * 2.5f).coerceAtLeast(0f)
                for (p in activeParticles) {
                    p.x += p.vx
                    p.y += p.vy
                    p.vy += 0.65f // gravity
                    p.rotation += p.vRot
                    p.alpha = (1f - fraction).coerceIn(0f, 1f)
                }
                invalidate()
            }
            doOnEnd {
                activeParticles.clear()
                flashRows = emptyList()
                flashAlpha = 0f
                invalidate()
            }
            start()
        }
    }

    private val gestureDetector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(e: MotionEvent): Boolean = true

        override fun onSingleTapUp(e: MotionEvent): Boolean {
            if (engine?.rotate() == true) {
                MiniGamesApplication.instance.soundManager.playBpRotate()
            }
            invalidate()
            return true
        }

        override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
            if (e1 == null) return false
            val diffX = e2.x - e1.x
            val diffY = e2.y - e1.y

            if (abs(diffX) > abs(diffY)) {
                if (diffX > 40) {
                    if (engine?.moveRight() == true) {
                        MiniGamesApplication.instance.soundManager.playBpMove()
                    }
                } else if (diffX < -40) {
                    if (engine?.moveLeft() == true) {
                        MiniGamesApplication.instance.soundManager.playBpMove()
                    }
                }
            } else {
                if (diffY > 50) {
                    engine?.hardDrop()
                }
            }
            invalidate()
            return true
        }
    })

    fun bindEngine(engine: BlockPuzzleEngine) {
        this.engine = engine
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val widthMode = MeasureSpec.getMode(widthMeasureSpec)
        val widthSize = MeasureSpec.getSize(widthMeasureSpec)
        val heightMode = MeasureSpec.getMode(heightMeasureSpec)
        val heightSize = MeasureSpec.getSize(heightMeasureSpec)

        val size = when {
            widthMode != MeasureSpec.UNSPECIFIED && heightMode != MeasureSpec.UNSPECIFIED ->
                minOf(widthSize, heightSize)
            widthMode != MeasureSpec.UNSPECIFIED -> widthSize
            heightMode != MeasureSpec.UNSPECIFIED -> heightSize
            else -> dpToPx(300f).toInt()
        }
        setMeasuredDimension(size, size)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        cellSize = w.toFloat() / BlockPuzzleEngine.BOARD_WIDTH.toFloat()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return

        // 1. Sleek Dark Arcade Background with subtle checkerboard cells
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)
        for (r in 0 until BlockPuzzleEngine.BOARD_HEIGHT) {
            for (c in 0 until BlockPuzzleEngine.BOARD_WIDTH) {
                if ((r + c) % 2 == 1) {
                    canvas.drawRect(
                        c * cellSize,
                        r * cellSize,
                        (c + 1) * cellSize,
                        (r + 1) * cellSize,
                        checkerPaint
                    )
                }
            }
        }

        // 2. Subtle grid lines
        for (i in 0..BlockPuzzleEngine.BOARD_WIDTH) {
            val pos = i * cellSize
            canvas.drawLine(pos, 0f, pos, height.toFloat(), gridLinePaint)
            canvas.drawLine(0f, pos, width.toFloat(), pos, gridLinePaint)
        }

        // 3. Draw locked board cells
        val radius = cellSize * 0.18f
        for (r in 0 until BlockPuzzleEngine.BOARD_HEIGHT) {
            for (c in 0 until BlockPuzzleEngine.BOARD_WIDTH) {
                val color = eng.board[r][c]
                if (color != 0) {
                    drawBlock(canvas, c, r, color, radius)
                }
            }
        }

        // 4. Draw Ghost Piece (tinted translucent outline of landing position)
        if (eng.state == BlockPuzzleState.FALLING) {
            val activeColor = eng.currentPiece?.type?.colorHex ?: Color.parseColor("#94A3B8")
            ghostFillPaint.color = activeColor
            ghostFillPaint.alpha = 38
            ghostPaint.color = activeColor
            ghostPaint.alpha = 155
            val ghostCoords = eng.getGhostCoordinates()
            for (p in ghostCoords) {
                if (p.y in 0 until BlockPuzzleEngine.BOARD_HEIGHT && p.x in 0 until BlockPuzzleEngine.BOARD_WIDTH) {
                    val left = p.x * cellSize + 2f
                    val top = p.y * cellSize + 2f
                    val right = left + cellSize - 4f
                    val bottom = top + cellSize - 4f
                    cellRect.set(left, top, right, bottom)
                    canvas.drawRoundRect(cellRect, radius, radius, ghostFillPaint)
                    canvas.drawRoundRect(cellRect, radius, radius, ghostPaint)
                }
            }

            // 5. Draw Active Falling Piece
            eng.currentPiece?.let { piece ->
                val coords = piece.getBlockCoordinates()
                for (p in coords) {
                    if (p.y in 0 until BlockPuzzleEngine.BOARD_HEIGHT && p.x in 0 until BlockPuzzleEngine.BOARD_WIDTH) {
                        drawBlock(canvas, p.x, p.y, piece.type.colorHex, radius)
                    }
                }
            }
        }

        // 6. Draw Line Clearing Flash Bar
        if (flashAlpha > 0.02f && flashRows.isNotEmpty()) {
            flashPaint.alpha = (flashAlpha * 255).toInt().coerceIn(0, 255)
            for (r in flashRows) {
                val top = r * cellSize
                val bottom = top + cellSize
                canvas.drawRect(0f, top, width.toFloat(), bottom, flashPaint)
            }
        }

        // 7. Draw Shattering Particles
        for (p in activeParticles) {
            if (p.alpha <= 0.02f) continue
            canvas.save()
            canvas.translate(p.x, p.y)
            canvas.rotate(p.rotation)

            particlePaint.color = p.color
            particlePaint.alpha = (p.alpha * 255).toInt().coerceIn(0, 255)
            particleStrokePaint.alpha = (p.alpha * 255).toInt().coerceIn(0, 255)

            val half = p.size / 2f
            cellRect.set(-half, -half, half, half)
            canvas.drawRoundRect(cellRect, 3f, 3f, particlePaint)
            canvas.drawRoundRect(cellRect, 3f, 3f, particleStrokePaint)
            canvas.restore()
        }
    }

    private fun drawBlock(canvas: Canvas, col: Int, row: Int, color: Int, radius: Float) {
        val left = col * cellSize + 1.2f
        val top = row * cellSize + 1.2f
        val right = left + cellSize - 2.4f
        val bottom = top + cellSize - 2.4f
        val bw = right - left
        val bh = bottom - top
        val bevel = (bw * 0.18f).coerceAtLeast(2f)

        cellRect.set(left, top, right, bottom)
        val isRisingStone = (color == BlockPuzzleEngine.COLOR_RISING_ROW)
        val baseColor = if (isRisingStone) Color.parseColor("#475569") else color

        // Outer base
        blockPaint.color = darken(baseColor, 0.62f)
        canvas.drawRoundRect(cellRect, radius, radius, blockPaint)

        // Bright top-left bevel highlight
        bevelPaint.color = lighten(baseColor, if (isRisingStone) 0.22f else 0.42f)
        canvas.drawRoundRect(left, top, right - bevel * 0.45f, bottom - bevel * 0.45f, radius, radius, bevelPaint)

        // Raised glossy inner core
        blockPaint.color = baseColor
        canvas.drawRoundRect(
            left + bevel,
            top + bevel,
            right - bevel,
            bottom - bevel,
            radius * 0.55f,
            radius * 0.55f,
            blockPaint
        )

        if (isRisingStone) {
            // Subtle metallic rivet dots for stone/steel rising row
            bevelPaint.color = Color.parseColor("#94A3B8")
            val rDot = (bw * 0.06f).coerceAtLeast(1.2f)
            canvas.drawCircle(left + bevel * 1.4f, top + bevel * 1.4f, rDot, bevelPaint)
            canvas.drawCircle(right - bevel * 1.4f, bottom - bevel * 1.4f, rDot, bevelPaint)
        } else {
            // Crisp glossy top-left specular glint
            bevelPaint.color = Color.argb(145, 255, 255, 255)
            canvas.drawRoundRect(
                left + bevel * 1.15f,
                top + bevel * 1.1f,
                left + bw * 0.52f,
                top + bh * 0.34f,
                radius * 0.4f,
                radius * 0.4f,
                bevelPaint
            )
        }

        // Crisp dark outline
        canvas.drawRoundRect(cellRect, radius, radius, blockBorderPaint)
    }

    private fun darken(color: Int, factor: Float): Int {
        return Color.rgb(
            (Color.red(color) * factor).toInt().coerceIn(0, 255),
            (Color.green(color) * factor).toInt().coerceIn(0, 255),
            (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        )
    }

    private fun lighten(color: Int, amount: Float): Int {
        return Color.rgb(
            (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255),
            (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255),
            (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
        )
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(event)
        return true
    }

    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }
}
