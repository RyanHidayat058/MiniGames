package com.ryan.minigames.game.killersudoku

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.Interpolator
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import androidx.core.animation.doOnEnd
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.PI
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class KillerSudokuBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    var engine: KillerSudokuEngine? = null
        set(value) {
            if (field !== value) clearAnimations()
            field = value
            invalidate()
        }

    var onCellSelectedListener: ((row: Int, col: Int) -> Unit)? = null
    var onCageSelectedListener: ((cage: KillerCage?, currentSum: Int) -> Unit)? = null

    private val boardRect = RectF()
    private var cellSize: Float = 0f

    private class CompletionPulse(val delays: FloatArray, var progress: Float = 0f) {
        val span = 1f - delays.max().coerceAtLeast(0f)
    }

    private val runningAnimations = mutableSetOf<ValueAnimator>()
    private val numberScales = mutableMapOf<Int, Float>()
    private val completionPulses = mutableListOf<CompletionPulse>()
    private val cellPulses = FloatArray(81)
    private val cageAnchors = BooleanArray(81)

    fun animateNumberPop(row: Int, col: Int) {
        val index = row * 9 + col
        if (index in numberScales) return
        numberScales[index] = 0.35f
        runAnimation(
            durationMs = 180L,
            interpolator = OvershootInterpolator(2.2f),
            onFrame = { fraction -> numberScales[index] = 0.35f + 0.65f * fraction },
            onComplete = { numberScales.remove(index) }
        )
    }

    fun animateStructureCompletion(cells: Set<Pair<Int, Int>>) {
        val delays = FloatArray(81) { -1f }
        for ((row, col) in cells) delays[row * 9 + col] = 0f
        animatePulse(delays, 600L)
    }

    fun animateVictory(onComplete: () -> Unit) {
        val direction = Random.nextInt(5)
        val delays = FloatArray(81) { index ->
            val row = index / 9
            val col = index % 9
            when (direction) {
                0 -> (row + col) * 0.032f
                1 -> (row + 8 - col) * 0.032f
                2 -> (8 - row + col) * 0.032f
                3 -> (16 - row - col) * 0.032f
                else -> 0f
            }
        }
        animatePulse(delays, 1250L, onComplete)
    }

    private fun animatePulse(delays: FloatArray, durationMs: Long, onComplete: () -> Unit = {}) {
        val pulse = CompletionPulse(delays)
        completionPulses.add(pulse)
        runAnimation(
            durationMs,
            LinearInterpolator(),
            onFrame = { progress -> pulse.progress = progress },
            onComplete = {
                completionPulses.remove(pulse)
                onComplete()
            }
        )
    }

    private fun runAnimation(
        durationMs: Long,
        interpolator: Interpolator,
        onFrame: (Float) -> Unit,
        onComplete: () -> Unit
    ) {
        val animation = ValueAnimator.ofFloat(0f, 1f)
        animation.duration = durationMs
        animation.interpolator = interpolator
        animation.addUpdateListener {
            onFrame(it.animatedFraction)
            invalidate()
        }
        animation.doOnEnd {
            if (runningAnimations.remove(animation)) onComplete()
            invalidate()
        }
        runningAnimations.add(animation)
        animation.start()
    }

    fun clearAnimations() {
        val animations = runningAnimations.toList()
        runningAnimations.clear()
        animations.forEach { it.cancel() }
        numberScales.clear()
        completionPulses.clear()
        invalidate()
    }

    override fun onDetachedFromWindow() {
        clearAnimations()
        super.onDetachedFromWindow()
    }

    private fun updateCellPulses() {
        cellPulses.fill(0f)
        for (pulse in completionPulses) {
            for (index in cellPulses.indices) {
                val delay = pulse.delays[index]
                if (delay < 0f) continue
                val progress = ((pulse.progress - delay) / pulse.span).coerceIn(0f, 1f)
                val amount = sin(progress * PI).toFloat()
                cellPulses[index] = maxOf(cellPulses[index], amount)
            }
        }
    }

    // Paints
    private val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private val outerBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val thickLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val thinLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val selectedCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.parseColor("#58A9C3")
    }
    private val highlightGroupPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val highlightSameNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val sameCageHighlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val errorCellPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val completionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.rgb(84, 199, 145)
    }

    private val cageDashedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val cageCluePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    private val valueTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val notesTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val textBounds = Rect()
    private val cagePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cageColors = intArrayOf(0xFFF6EEFE.toInt(), 0xFFEAF3FF.toInt(), 0xFFFFF1DB.toInt(), 0xFFE7F6EF.toInt())

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val width = MeasureSpec.getSize(widthMeasureSpec)
        val height = MeasureSpec.getSize(heightMeasureSpec)
        val size = if (height in 1 until width) height else width
        val finalSpec = MeasureSpec.makeMeasureSpec(size, MeasureSpec.EXACTLY)
        super.onMeasure(finalSpec, finalSpec)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0 || h <= 0) return

        val eng = engine ?: return

        val outlineColor = 0xFF231E1A.toInt()

        val density = resources.displayMetrics.density
        val boardPadding = 6f * density
        val boardSize = min(w, h) - boardPadding * 2
        cellSize = boardSize / 9f

        // 1. Clean theme colors (matching standard Sudoku)
        bgPaint.color = 0xFFF9F4EA.toInt()
        outerBorderPaint.color = outlineColor
        outerBorderPaint.strokeWidth = 3f * density

        thickLinePaint.color = outlineColor
        thickLinePaint.strokeWidth = 2.2f * density

        thinLinePaint.color = 0xFF231E1A.toInt()
        thinLinePaint.strokeWidth = 1f * density

        highlightGroupPaint.color = Color.rgb(224, 232, 255)
        sameCageHighlightPaint.color = Color.rgb(213, 191, 246)
        highlightSameNumPaint.color = Color.rgb(175, 222, 206)
        errorCellPaint.color = Color.rgb(255, 212, 223)

        cageDashedPaint.color = 0xFF231E1A.toInt()
        cageDashedPaint.strokeWidth = 1.6f * density
        cageDashedPaint.pathEffect = DashPathEffect(floatArrayOf(4.5f * density, 3.5f * density), 0f)

        cageCluePaint.textSize = cellSize * 0.22f
        cageCluePaint.color = 0xFF231E1A.toInt()

        valueTextPaint.textSize = cellSize * 0.54f
        notesTextPaint.color = 0xFF231E1A.toInt()
        val clueInset = min(3.5f * density, cellSize * 0.12f)
        val clueMetrics = cageCluePaint.fontMetrics
        val clueBand = clueInset + (clueMetrics.descent - clueMetrics.ascent) + cellSize * 0.03f
        cageAnchors.fill(false)
        updateCellPulses()

        boardRect.set(boardPadding, boardPadding, boardPadding + boardSize, boardPadding + boardSize)

        // 1. Board Background (Clean pure white or dark)
        canvas.drawRoundRect(boardRect, 12f * density, 12f * density, bgPaint)

        // 2. Cell Highlights (Selected, Same Number, Same Cage, Same Row/Col/Box)
        val selRow = eng.selectedRow
        val selCol = eng.selectedCol
        val selValue = eng.getCell(selRow, selCol)?.takeUnless { it.isError }?.value ?: 0
        val selCage = if (selRow >= 0 && selCol >= 0) eng.getCageFor(selRow, selCol) else null

        for (r in 0 until 9) {
            for (c in 0 until 9) {
                val left = boardPadding + c * cellSize
                val top = boardPadding + r * cellSize
                val cRect = RectF(left, top, left + cellSize, top + cellSize)

                val cell = eng.getCell(r, c) ?: continue
                val isSelected = (r == selRow && c == selCol)
                val inSameCage = (selCage != null && selCage.cells.any { it.first == r && it.second == c })
                val inSameRowOrCol = (selRow >= 0 && (r == selRow || c == selCol))
                val inSameBox = (selRow >= 0 && (r / 3 == selRow / 3 && c / 3 == selCol / 3))
                val isSameNumber = selValue in 1..9 && cell.value == selValue && !cell.isError
                val cage = eng.getCageFor(r, c)
                val isExceeded = cage != null && eng.isCageExceeded(cage)
                val isError = cell.isError || isExceeded

                when {
                    isSelected -> canvas.drawRect(cRect, selectedCellPaint)
                    isError -> canvas.drawRect(cRect, errorCellPaint)
                    isSameNumber -> canvas.drawRect(cRect, highlightSameNumPaint)
                    inSameCage -> canvas.drawRect(cRect, sameCageHighlightPaint)
                    inSameRowOrCol || inSameBox -> canvas.drawRect(cRect, highlightGroupPaint)
                    cage != null -> {
                        cagePaint.color = cageColors[Math.floorMod(cage.id, cageColors.size)]
                        canvas.drawRect(cRect, cagePaint)
                    }
                }
            }
        }

        for (index in cellPulses.indices) {
            val amount = cellPulses[index]
            if (amount <= 0f) continue
            val row = index / 9
            val col = index % 9
            val opacity = if (row == selRow && col == selCol) 0.46f else 0.72f
            completionPaint.alpha = (amount * opacity * 255f).toInt()
            val left = boardPadding + col * cellSize
            val top = boardPadding + row * cellSize
            canvas.drawRect(left, top, left + cellSize, top + cellSize, completionPaint)
        }

        // 3. Thin & Thick Sudoku Grid Lines
        for (i in 1 until 9) {
            val offset = boardPadding + i * cellSize
            val isBoxBorder = (i % 3 == 0)
            val paint = if (isBoxBorder) thickLinePaint else thinLinePaint
            // Vertical
            canvas.drawLine(offset, boardPadding, offset, boardPadding + boardSize, paint)
            // Horizontal
            canvas.drawLine(boardPadding, offset, boardPadding + boardSize, offset, paint)
        }

        // 4. Cage Dashed Boundaries
        val inset = 2.5f * density
        for (cage in eng.cages) {
            for (cell in cage.cells) {
                val r = cell.first
                val c = cell.second

                val cLeft = boardPadding + c * cellSize + inset
                val cTop = boardPadding + r * cellSize + inset
                val cRight = cLeft + cellSize - inset * 2
                val cBottom = cTop + cellSize - inset * 2

                if (!cage.cells.contains(Pair(r - 1, c))) {
                    canvas.drawLine(cLeft, cTop, cRight, cTop, cageDashedPaint)
                }
                if (!cage.cells.contains(Pair(r + 1, c))) {
                    canvas.drawLine(cLeft, cBottom, cRight, cBottom, cageDashedPaint)
                }
                if (!cage.cells.contains(Pair(r, c - 1))) {
                    canvas.drawLine(cLeft, cTop, cLeft, cBottom, cageDashedPaint)
                }
                if (!cage.cells.contains(Pair(r, c + 1))) {
                    canvas.drawLine(cRight, cTop, cRight, cBottom, cageDashedPaint)
                }
            }

            val anchor = cage.cells.minWithOrNull(compareBy({ it.first }, { it.second }))
            if (anchor != null) {
                val clueText = cage.sum.toString()
                cageAnchors[anchor.first * 9 + anchor.second] = true
                val textX = boardPadding + anchor.second * cellSize + clueInset
                val textY = boardPadding + anchor.first * cellSize + clueInset - clueMetrics.ascent
                canvas.drawText(clueText, textX, textY, cageCluePaint)
            }
        }

        // 5. Draw Cell Numbers and Pencil Notes
        for (r in 0 until 9) {
            for (c in 0 until 9) {
                val cell = eng.getCell(r, c) ?: continue
                val cLeft = boardPadding + c * cellSize
                val cTop = boardPadding + r * cellSize
                val cx = cLeft + cellSize / 2f
                val cy = cTop + cellSize / 2f
                val index = r * 9 + c
                val isAnchor = cageAnchors[index]

                if (cell.value > 0) {
                    val cage = eng.getCageFor(r, c)
                    val isExceeded = cage != null && eng.isCageExceeded(cage)
                    val isError = cell.isError || isExceeded

                    valueTextPaint.color = if (isError) Color.rgb(156, 29, 29) else 0xFF231E1A.toInt()

                    val textStr = cell.value.toString()
                    valueTextPaint.getTextBounds(textStr, 0, textStr.length, textBounds)
                    val pulse = cellPulses[index]
                    val anchorOffset = if (isAnchor) clueBand * 0.15f else 0f
                    val targetY = cy + textBounds.height() / 2f + anchorOffset - cellSize * 0.12f * pulse

                    val scale = (numberScales[index] ?: 1f) * (1f + pulse * 0.12f)
                    if (scale != 1f) {
                        canvas.save()
                        canvas.scale(scale, scale, cx, targetY)
                        canvas.drawText(textStr, cx, targetY, valueTextPaint)
                        canvas.restore()
                    } else {
                        canvas.drawText(textStr, cx, targetY, valueTextPaint)
                    }
                } else if (cell.pencilNotes.isNotEmpty()) {
                    val noteTop = cTop + if (isAnchor) clueBand else cellSize * 0.04f
                    val noteHeight = (cTop + cellSize * 0.94f - noteTop) / 3f
                    val noteWidth = cellSize / 3f
                    notesTextPaint.textSize = noteHeight * 0.78f
                    val metrics = notesTextPaint.fontMetrics
                    val baselineOffset = -(metrics.ascent + metrics.descent) / 2f
                    for (note in cell.pencilNotes) {
                        val noteRow = (note - 1) / 3
                        val noteCol = (note - 1) % 3
                        val noteX = cLeft + (noteCol + 0.5f) * noteWidth
                        val noteY = noteTop + (noteRow + 0.5f) * noteHeight + baselineOffset
                        canvas.drawText(note.toString(), noteX, noteY, notesTextPaint)
                    }
                }
            }
        }

        // 6. Outer Border
        canvas.drawRoundRect(boardRect, 12f * density, 12f * density, outerBorderPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        if (eng.isFinished) return false
        if (cellSize <= 0) return false
        if (!boardRect.contains(event.x, event.y)) return false

        val col = ((event.x - boardRect.left) / cellSize).toInt()
        val row = ((event.y - boardRect.top) / cellSize).toInt()

        if (event.action == MotionEvent.ACTION_DOWN) {
            if (row in 0 until 9 && col in 0 until 9) {
                eng.selectCell(row, col)
                sound.playKsTap(isNote = false)
                val cage = eng.getCageFor(row, col)
                val currentSum = cage?.cells?.sumOf { eng.getCell(it.first, it.second)?.value ?: 0 } ?: 0
                onCageSelectedListener?.invoke(cage, currentSum)
                invalidate()
                onCellSelectedListener?.invoke(row, col)
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
