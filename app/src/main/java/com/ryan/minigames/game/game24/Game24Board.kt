package com.ryan.minigames.game.game24

import android.content.Context
import android.graphics.Canvas
import android.graphics.RectF
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard

internal class Game24Board(context: Context, private val game: Game24) : PuzzleGridBoard(context,2) {
    override val grid = RectF(42f,42f,958f,958f)
    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = .87f
    private var selected = -1
    private var operation: Operation? = null
    val selectedOperation get() = operation
    private var effectAt = -1f
    private var combined = -1
    private var invalid = -1
    private var feedback: String? = null
    private val fills = intArrayOf(0xFFFAD489.toInt(),0xFFC5B7F0.toInt(),0xFFACE0C4.toInt(),0xFFF6B3AE.toInt())

    init { contentDescription = "Papan Game 24. Pilih angka pertama, operator, dan angka kedua." }

    val status: String get() {
        feedback?.let { return it }
        game.finalTerm?.let { return "${it.expression} = ${it.value}" }
        val symbol = operation?.symbol
        return when {
            selected < 0 && symbol == null -> "Pilih angka pertama"
            selected < 0 -> "Operator $symbol / pilih angka pertama"
            symbol == null -> "Pilih operator"
            else -> "${game.terms[selected]?.value} $symbol  ?  / pilih angka kedua"
        }
    }

    override fun advance(dt: Float) = Unit

    fun choose(value: Operation) {
        if (!acceptsInput) return
        operation = value
        feedback = null
        onProgress?.invoke()
    }

    fun restart() {
        if (!acceptsInput) return
        game.restart()
        feedback=null
        selected=-1
        operation=null
        invalid=-1
        combined=-1
        onProgress?.invoke()
    }

    override fun tapCell(index: Int) {
        if (game.terms[index] == null) return
        feedback=null
        val op=operation
        if (selected < 0 || op == null) selected=if (selected == index) -1 else index
        else if (selected == index) selected=-1
        else {
            effectAt=elapsed
            if (game.combine(selected,index,op)) {
                combined=selected
                invalid=-1
                selected=-1
                operation=null
                if (game.won) {
                    val b=tileRect(combined)
                    burst(b.centerX(),b.centerY(),0xFFFFDC80.toInt(),22)
                } else if (game.finalTerm != null) {
                    feedback="Hasil ${game.finalTerm?.value}. Tekan Ulang untuk coba lagi."
                }
            } else {
                invalid=index
                combined=-1
                feedback="Pembagi nol. Pilih angka lain."
            }
        }
        onProgress?.invoke()
    }

    override fun drawArena(canvas: Canvas) {
        val ink=0xFF222C43.toInt()
        rect(canvas,0f,0f,1000f,1000f,31f,ink)
        rect(canvas,9f,9f,991f,991f,24f,0xFF354769.toInt())
        for ((index,term) in game.terms.withIndex()) {
            val b = tileRect(index,13f)
            if (term == null) {
                rect(canvas,b.left,b.top,b.right,b.bottom,26f,0xFF2B3B58.toInt())
                continue
            }
            val t=pulse(elapsed+endTime-effectAt,.33f)
            val wave=if (game.won) pulse(endTime,.55f) else 0f
            val scale=1f+if (index==combined) t*.066f+wave*.047f else 0f
            val color=when (index) {
                invalid -> ColorUtils.blendARGB(fills[index],0xFFFF685C.toInt(),t*.80f)
                selected -> 0xFFFBF3D9.toInt()
                combined -> ColorUtils.blendARGB(fills[index],0xFFFFF4AC.toInt(),maxOf(t,wave))
                else -> fills[index]
            }
            canvas.save()
            canvas.scale(scale,scale,b.centerX(),b.centerY())
            rect(canvas,b.left,b.top+8f,b.right,b.bottom,26f,ink)
            rect(canvas,b.left,b.top,b.right,b.bottom-8f,26f,color)
            val value=term.value.toString()
            label(canvas,value,b.centerX(),b.centerY()-15f,minOf(102f,295f/value.length),ink)
            if (term.expression.startsWith("(")) {
                label(canvas,term.expression,b.centerX(),b.centerY()+100f,minOf(43f,580f/term.expression.length),ink)
            }
            canvas.restore()
        }
    }
}
