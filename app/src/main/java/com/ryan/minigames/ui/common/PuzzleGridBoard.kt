package com.ryan.minigames.ui.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import org.json.JSONArray
import kotlin.math.sin

internal abstract class PuzzleGridBoard(context: Context, private val size: Int) : ArcadeBoard(context) {
    final override val boardRatio = 1f
    protected open val grid = RectF(30f, 30f, 970f, 970f)
    protected val tile: Float get() = grid.width() / size

    protected fun tileRect(index: Int, inset: Float = 0f): RectF {
        val x = grid.left + index % size * tile
        val y = grid.top + index / size * tile
        return RectF(x + inset, y + inset, x + tile - inset, y + tile - inset)
    }

    protected fun label(canvas: Canvas, value: String, x: Float, y: Float, size: Float, color: Int) {
        paint.color = color
        paint.typeface = Typeface.DEFAULT_BOLD
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = size
        canvas.drawText(value, x, y - (paint.ascent() + paint.descent()) * .5f, paint)
    }

    protected abstract fun tapCell(index: Int)
    protected open fun previewSelection(start: Int, end: Int) = Unit
    protected open fun releaseSelection(start: Int, end: Int) {
        if (start == end) tapCell(end)
    }
    protected fun pulse(age: Float, duration: Float): Float =
        if (age in 0f..<duration) sin(age / duration * Math.PI.toFloat()) else 0f

    private var downCell = -1

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!acceptsInput) return false
        val x = (event.x - arena.left) * 1000f / arena.width()
        val y = (event.y - arena.top) * 1000f / arena.height()
        val index = if (grid.contains(x, y)) {
            ((y - grid.top) / tile).toInt() * size + ((x - grid.left) / tile).toInt()
        } else -1
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downCell = index
                if (index >= 0) previewSelection(index, index)
                return index >= 0
            }
            MotionEvent.ACTION_MOVE -> {
                if (downCell >= 0 && index >= 0) previewSelection(downCell, index)
            }
            MotionEvent.ACTION_CANCEL -> {
                downCell = -1
                previewSelection(-1, -1)
            }
            MotionEvent.ACTION_UP -> {
                if (index >= 0 && downCell >= 0) {
                    performClick()
                    releaseSelection(downCell, index)
                    invalidate()
                }
                downCell = -1
                previewSelection(-1, -1)
            }
        }
        return true
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }
}

internal fun IntArray.toJsonArray(): JSONArray = JSONArray(toList())
internal fun JSONArray.toIntArray(): IntArray = IntArray(length(), ::getInt)
