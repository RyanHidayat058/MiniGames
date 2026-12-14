package com.ryan.minigames.game.sudoku

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.animation.doOnEnd
import androidx.core.content.ContextCompat
import com.ryan.minigames.R
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.min

class SudokuBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    private var engine: SudokuEngine? = null
    var onCellSelectedListener: ((row: Int, col: Int) -> Unit)? = null

    private var cellSize: Float = 0f

    // Paints
    private val boardBgPaint = Paint().apply {
        color = android.graphics.Color.WHITE
        style = Paint.Style.FILL
    }

    private val completionShimmerPaint = Paint().apply {
        style = Paint.Style.FILL
        color = android.graphics.Color.parseColor("#B9E4E8") // Bright Neobrutalism gold
    }

    private val activeAnimatedCells = mutableSetOf<Pair<Int, Int>>()
    private var animFraction: Float = 0f
    private var isVictoryWave: Boolean = false
    private var completionAnimator: android.animation.ValueAnimator? = null

    fun animateStructureCompletion(cells: Set<Pair<Int, Int>>, isBoardComplete: Boolean) {
        if (cells.isEmpty() && !isBoardComplete) return

        completionAnimator?.cancel()
        activeAnimatedCells.clear()
        activeAnimatedCells.addAll(cells)
        isVictoryWave = isBoardComplete

        completionAnimator = android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = if (isBoardComplete) 1100L else 550L
            interpolator = android.view.animation.AccelerateDecelerateInterpolator()
            addUpdateListener { animator ->
                animFraction = animator.animatedFraction
                invalidate()
            }
            doOnEnd {
                activeAnimatedCells.clear()
                isVictoryWave = false
                invalidate()
            }
            start()
        }
    }

    private val thickLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_grid_thick)
        strokeWidth = dpToPx(2.5f)
        style = Paint.Style.STROKE
    }

    private val outerLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_grid_outer)
        strokeWidth = dpToPx(3.5f)
        style = Paint.Style.STROKE
    }

    private val thinLinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_grid_thin)
        strokeWidth = dpToPx(1f)
        style = Paint.Style.STROKE
    }

    private val selectedCellPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.sudoku_selected_cell)
        style = Paint.Style.FILL
    }

    private val highlightGroupPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.sudoku_highlight_group)
        style = Paint.Style.FILL
    }

    private val highlightSameNumPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.sudoku_highlight_same_num)
        style = Paint.Style.FILL
    }

    private val errorCellPaint = Paint().apply {
        color = ContextCompat.getColor(context, R.color.sudoku_error_cell)
        style = Paint.Style.FILL
    }

    private val initialNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_initial_num)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val userNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_user_num)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
    }

    private val hintNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_hint_num)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val errorNumPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.sudoku_error_num)
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val pencilNotePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    private val textBounds = Rect()

    fun bindEngine(sudokuEngine: SudokuEngine?) {
        this.engine = sudokuEngine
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
        cellSize = w.toFloat() / 9f

        val numberTextSize = cellSize * 0.55f
        initialNumPaint.textSize = numberTextSize
        userNumPaint.textSize = numberTextSize
        hintNumPaint.textSize = numberTextSize
        errorNumPaint.textSize = numberTextSize
        pencilNotePaint.textSize = cellSize * 0.28f
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        boardBgPaint.color = android.graphics.Color.rgb(249, 252, 255)
        pencilNotePaint.color = android.graphics.Color.rgb(70, 94, 129)

        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), boardBgPaint)
        val eng = engine ?: return

        val selRow = eng.selectedRow
        val selCol = eng.selectedCol
        val selValue = if (selRow in 0..8 && selCol in 0..8) {
            eng.cells[selRow * 9 + selCol].value
        } else 0

        // 1. Draw cell backgrounds (highlights)
        for (r in 0 until 9) {
            for (c in 0 until 9) {
                val idx = r * 9 + c
                val cell = eng.cells[idx]
                val left = c * cellSize
                val top = r * cellSize
                val right = left + cellSize
                val bottom = top + cellSize

                val isSelected = (r == selRow && c == selCol)
                val isSameGroup = (selRow != -1 && (r == selRow || c == selCol || (r / 3 == selRow / 3 && c / 3 == selCol / 3)))
                val isSameNumber = (selValue != 0 && cell.value == selValue)

                if (cell.isError) {
                    canvas.drawRect(left, top, right, bottom, errorCellPaint)
                } else if (isSelected) {
                    canvas.drawRect(left, top, right, bottom, selectedCellPaint)
                } else if (isSameNumber) {
                    canvas.drawRect(left, top, right, bottom, highlightSameNumPaint)
                } else if (isSameGroup) {
                    canvas.drawRect(left, top, right, bottom, highlightGroupPaint)
                }
            }
        }

        // 1.5. Draw Structure Completion Shimmer or Victory Wave
        if (isVictoryWave) {
            // Sweeping diagonal wave across all 81 cells
            for (r in 0 until 9) {
                for (c in 0 until 9) {
                    val cellProgress = (r + c) / 16f
                    val dist = kotlin.math.abs(cellProgress - animFraction)
                    if (dist < 0.22f) {
                        val alpha = ((1f - (dist / 0.22f)) * 0.75f * 255).toInt().coerceIn(0, 255)
                        completionShimmerPaint.color = android.graphics.Color.rgb(91, 211, 147)
                        completionShimmerPaint.alpha = alpha
                        canvas.drawRect(c * cellSize, r * cellSize, (c + 1) * cellSize, (r + 1) * cellSize, completionShimmerPaint)
                    }
                }
            }
        } else if (activeAnimatedCells.isNotEmpty()) {
            val alpha = (kotlin.math.sin(animFraction * Math.PI) * 0.65f * 255).toInt().coerceIn(0, 255)
            completionShimmerPaint.color = android.graphics.Color.rgb(246, 194, 78)
            completionShimmerPaint.alpha = alpha
            for (cell in activeAnimatedCells) {
                val r = cell.first
                val c = cell.second
                canvas.drawRect(c * cellSize, r * cellSize, (c + 1) * cellSize, (r + 1) * cellSize, completionShimmerPaint)
            }
        }

        // 2. Draw Grid Lines
        for (i in 0..9) {
            val pos = i * cellSize
            val paint = when {
                i == 0 || i == 9 -> outerLinePaint
                i % 3 == 0 -> thickLinePaint
                else -> thinLinePaint
            }
            // Vertical line
            canvas.drawLine(pos, 0f, pos, height.toFloat(), paint)
            // Horizontal line
            canvas.drawLine(0f, pos, width.toFloat(), pos, paint)
        }

        // 3. Draw Numbers & Pencil Notes
        for (r in 0 until 9) {
            for (c in 0 until 9) {
                val idx = r * 9 + c
                val cell = eng.cells[idx]
                val centerX = c * cellSize + cellSize / 2f
                val centerY = r * cellSize + cellSize / 2f

                if (cell.value != 0) {
                    val paint = when {
                        cell.isError -> errorNumPaint
                        cell.isHint -> hintNumPaint
                        cell.isGiven -> initialNumPaint
                        else -> userNumPaint
                    }
                    val text = cell.value.toString()
                    paint.getTextBounds(text, 0, text.length, textBounds)
                    val baseline = centerY + textBounds.height() / 2f
                    canvas.drawText(text, centerX, baseline, paint)
                } else if (cell.pencilNotes.isNotEmpty()) {
                    // Draw 3x3 mini-grid notes
                    val subCellSize = cellSize / 3f
                    for (note in cell.pencilNotes) {
                        if (note in 1..9) {
                            val noteR = (note - 1) / 3
                            val noteC = (note - 1) % 3
                            val noteX = c * cellSize + noteC * subCellSize + subCellSize / 2f
                            val noteY = r * cellSize + noteR * subCellSize + subCellSize / 2f

                            val noteText = note.toString()
                            pencilNotePaint.getTextBounds(noteText, 0, noteText.length, textBounds)
                            val noteBaseline = noteY + textBounds.height() / 2f
                            canvas.drawText(noteText, noteX, noteBaseline, pencilNotePaint)
                        }
                    }
                }
            }
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!isEnabled || engine == null) return false
        if (event.actionMasked == MotionEvent.ACTION_DOWN) {
            if (cellSize <= 0f) return false
            val boardSize = cellSize * 9
            if (event.x < 0f || event.y < 0f || event.x >= boardSize || event.y >= boardSize) return false
            val col = (event.x / cellSize).toInt()
            val row = (event.y / cellSize).toInt()

            onCellSelectedListener?.invoke(row, col)
        }
        return true
    }

    private fun dpToPx(dp: Float): Float {
        return dp * resources.displayMetrics.density
    }
}
