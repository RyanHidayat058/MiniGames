package com.ryan.minigames.game.queens

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeResult
import com.ryan.minigames.ui.common.PuzzleGridBoard
import kotlin.math.abs
import kotlin.math.max

internal class QueensBoard(
    context: Context,
    private val game: QueensGame
) : PuzzleGridBoard(context, game.size), HasCustomTouchSound {

    override val result get() = if (game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = 0.96f

    // 11 distinct, high-contrast pastel region colors (supports 5x5 up to 11x11)
    private val colors = intArrayOf(
        0xFFF3C37E.toInt(), // 0 Warm Apricot
        0xFFB5E49C.toInt(), // 1 Mint Leaf
        0xFFC9C0F5.toInt(), // 2 Soft Lavender
        0xFFF6B4C8.toInt(), // 3 Rose Pink
        0xFF93DCEB.toInt(), // 4 Sky Cyan
        0xFFF7E78C.toInt(), // 5 Lemon Butter
        0xFFF7A889.toInt(), // 6 Coral Peach
        0xFFB0DFC8.toInt(), // 7 Seafoam
        0xFFE4B4E8.toInt(), // 8 Orchid Lilac
        0xFFD4CC9E.toInt(), // 9 Warm Sand
        0xFFA8C6F5.toInt()  // 10 Periwinkle Blue
    )

    private val ink = 0xFF262936.toInt()
    private val crownGold = 0xFFFFCF48.toInt()
    private val clashRed = 0xFFC62E45.toInt()
    private val crossInk = 0xFF3E3B52.toInt()

    private val stamps = FloatArray(game.marks.size) { Float.NEGATIVE_INFINITY }
    private val crossStamps = FloatArray(game.marks.size) { Float.NEGATIVE_INFINITY }
    private val blockedStamps = FloatArray(game.marks.size) { Float.NEGATIVE_INFINITY }

    private val crown = Path().apply {
        moveTo(-0.34f, 0.26f)
        lineTo(-0.44f, -0.22f)
        lineTo(-0.19f, -0.04f)
        lineTo(0f, -0.35f)
        lineTo(0.19f, -0.04f)
        lineTo(0.44f, -0.22f)
        lineTo(0.34f, 0.26f)
        close()
    }

    private val crownStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }

    private val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }

    init {
        contentDescription = "Papan Queens. Ketuk kotak untuk menaruh atau mencabut mahkota."
    }

    fun performUndo(): Boolean {
        if (!acceptsInput) return false
        if (game.undo()) {
            MiniGamesApplication.instance.soundManager.playQnRemove()
            onProgress?.invoke()
            return true
        }
        return false
    }

    fun performReset(): Boolean {
        if (!acceptsInput) return false
        if (game.reset()) {
            MiniGamesApplication.instance.soundManager.playQnRemove()
            onProgress?.invoke()
            return true
        }
        return false
    }

    override fun advance(dt: Float) = Unit

    override fun tapCell(index: Int) {
        val wasCrossed = BooleanArray(game.marks.size) { game.isAutoCrossed(it) }
        val outcome = game.tapCell(index)
        val sound = MiniGamesApplication.instance.soundManager

        when (outcome) {
            QueensTapOutcome.PLACED -> {
                stamps[index] = elapsed
                val qx = index % game.size
                val qy = index / game.size
                for (c in game.affectedByQueen(index)) {
                    if (!wasCrossed[c]) {
                        val dist = max(abs(c % game.size - qx), abs(c / game.size - qy))
                        crossStamps[c] = elapsed + dist * 0.016f
                    }
                }
                val cell = tileRect(index)
                if (game.won) {
                    sound.playQnWin()
                    burst(cell.centerX(), cell.centerY(), 0xFFFFD54F.toInt(), 18)
                    for (i in game.marks.indices) {
                        if (game.marks[i] == 1 && i != index) {
                            val rc = tileRect(i)
                            burst(rc.centerX(), rc.centerY(), 0xFFFFE082.toInt(), 8)
                        }
                    }
                } else {
                    sound.playQnPlace(game.placed)
                    burst(cell.centerX(), cell.centerY(), 0xFFFFD54F.toInt(), 7)
                }
                onProgress?.invoke()
            }
            QueensTapOutcome.REMOVED -> {
                stamps[index] = elapsed
                sound.playQnRemove()
                onProgress?.invoke()
            }
            QueensTapOutcome.BLOCKED -> {
                blockedStamps[index] = elapsed
                for (q in game.blockingQueens(index)) {
                    blockedStamps[q] = elapsed
                }
                sound.playQnBlocked()
            }
            QueensTapOutcome.IGNORED -> Unit
        }
    }

    override fun drawArena(canvas: Canvas) {
        rect(canvas, 0f, 0f, 1000f, 1000f, 30f, ink)
        rect(canvas, 9f, 9f, 991f, 991f, 24f, 0xFFF8F0E0.toInt())
        val won = game.won
        val now = elapsed + endTime

        // 1. Draw cell backgrounds
        for (i in game.regions.indices) {
            val cell = tileRect(i)
            val wave = if (won) pulse(endTime - (i / game.size) * 0.055f, 0.38f) else 0f
            val tapped = pulse(now - stamps[i], 0.24f)
            val blocked = pulse(now - blockedStamps[i], 0.30f)
            val baseColor = colors[game.regions[i] % colors.size]
            var finalColor = ColorUtils.blendARGB(baseColor, 0xFFF9F4EA.toInt(), (wave * 0.48f + tapped * 0.22f).coerceIn(0f, 1f))
            if (blocked > 0.01f) {
                finalColor = ColorUtils.blendARGB(finalColor, clashRed, blocked * 0.42f)
            }
            paint.color = finalColor
            canvas.drawRect(cell, paint)
        }

        // 2. Draw region borders & cell marks (Queens and dynamic auto-crosses)
        val borderHeavy = (6.2f - (game.size - 5) * 0.22f).coerceIn(4.2f, 6.2f)
        val borderThin = 1.45f

        for (i in game.regions.indices) {
            val cell = tileRect(i)
            val x = i % game.size
            val y = i / game.size

            paint.color = ink
            paint.strokeWidth = if (x == 0 || game.regions[i - 1] != game.regions[i]) borderHeavy else borderThin
            canvas.drawLine(cell.left, cell.top, cell.left, cell.bottom, paint)

            paint.strokeWidth = if (y == 0 || game.regions[i - game.size] != game.regions[i]) borderHeavy else borderThin
            canvas.drawLine(cell.left, cell.top, cell.right, cell.top, paint)

            paint.strokeWidth = borderHeavy
            if (x == game.size - 1) canvas.drawLine(cell.right, cell.top, cell.right, cell.bottom, paint)
            if (y == game.size - 1) canvas.drawLine(cell.left, cell.bottom, cell.right, cell.bottom, paint)

            if (game.marks[i] == 1) {
                val isClash = game.clashes(i)
                val pop = pulse(now - stamps[i], 0.26f)
                val winBounce = if (won) pulse(endTime - y * 0.055f, 0.36f) else 0f
                val scale = tile * (0.68f + 0.16f * pop + 0.14f * winBounce)

                canvas.save()
                canvas.translate(cell.centerX(), cell.centerY())

                // Subtle soft drop shadow
                canvas.save()
                canvas.translate(0f, tile * 0.045f)
                canvas.scale(scale, scale)
                paint.color = 0x38000000
                canvas.drawPath(crown, paint)
                canvas.restore()

                // Main crown fill + crisp outline
                canvas.scale(scale, scale)
                paint.color = if (isClash) clashRed else if (won) crownGold else ink
                canvas.drawPath(crown, paint)

                // Inner gold jewel highlight when not clashing
                if (!isClash) {
                    crownStrokePaint.color = if (won) ink else crownGold
                    crownStrokePaint.strokeWidth = 0.07f
                    canvas.drawPath(crown, crownStrokePaint)
                }
                canvas.restore()
            } else if (game.isAutoCrossed(i)) {
                val age = now - crossStamps[i]
                val appear = when {
                    crossStamps[i].isInfinite() -> 1f
                    age <= 0f -> 0f
                    age < 0.14f -> (age / 0.14f).coerceIn(0f, 1f)
                    else -> 1f
                }
                if (appear > 0.01f) {
                    val half = tile * 0.16f * (0.45f + 0.55f * appear)
                    val cx = cell.centerX()
                    val cy = cell.centerY()
                    crossPaint.color = crossInk
                    crossPaint.alpha = (165 * appear).toInt().coerceIn(0, 255)
                    crossPaint.strokeWidth = (tile * 0.058f).coerceIn(2.6f, 5.2f)
                    canvas.drawLine(cx - half, cy - half, cx + half, cy + half, crossPaint)
                    canvas.drawLine(cx + half, cy - half, cx - half, cy + half, crossPaint)
                }
            }
        }
    }
}
