package com.ryan.minigames.game.mahjong

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import androidx.core.animation.doOnEnd
import androidx.core.graphics.ColorUtils
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class MahjongBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var engine: MahjongEngine? = null
        set(value) {
            field = value
            wobbleTiles.clear()
            animatingMatch = null
            sparkleParticles.clear()
            updateGeometry()
            invalidate()
        }

    var onTileMatchedListener: (() -> Unit)? = null

    private val boardRect = RectF()
    private val tileArea = RectF()
    private val face = RectF()
    private val depthFace = RectF()
    private var geometry: MahjongBoardGeometry? = null
    private var finalPair: List<MahjongTile>? = null
    private val tileOrder = compareBy<MahjongTile>({ it.layer }, { it.row }, { it.col })

    // Animations
    private val wobbleTiles = mutableMapOf<Int, Float>() // tileId -> X wobble offset

    private data class AnimatingMatch(
        val rect1: RectF,
        val rect2: RectF,
        var progress: Float = 0f
    )
    private var animatingMatch: AnimatingMatch? = null

    private data class SparkleParticle(
        var x: Float,
        var y: Float,
        var vx: Float,
        var vy: Float,
        val color: Int,
        var radius: Float
    )
    private val sparkleParticles = mutableListOf<SparkleParticle>()
    private val particlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }

    private fun triggerTileWobble(tileId: Int, travel: Float) {
        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 240L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                wobbleTiles[tileId] = sin(f * 4 * PI.toFloat()) * travel * (1f - f)
                invalidate()
            }
            doOnEnd {
                wobbleTiles.remove(tileId)
                invalidate()
            }
            start()
        }
    }

    private fun triggerMatchAnim(r1: RectF, r2: RectF, ink: Int) {
        animatingMatch = AnimatingMatch(r1, r2)
        sparkleParticles.clear()

        val colors = intArrayOf(ink, Color.rgb(45, 142, 156), Color.rgb(239, 183, 56))

        val centers = listOf(Pair(r1.centerX(), r1.centerY()), Pair(r2.centerX(), r2.centerY()))
        for (c in centers) {
            for (i in 0 until 8) {
                val angle = Random.nextFloat() * 2 * PI.toFloat()
                val speed = (Random.nextFloat() * 8f + 4f) * resources.displayMetrics.density
                sparkleParticles.add(
                    SparkleParticle(
                        x = c.first,
                        y = c.second,
                        vx = cos(angle) * speed,
                        vy = sin(angle) * speed,
                        color = colors.random(),
                        radius = (Random.nextFloat() * 3f + 2.5f) * resources.displayMetrics.density
                    )
                )
            }
        }

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 320L
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val f = anim.animatedFraction
                animatingMatch?.progress = f
                for (p in sparkleParticles) {
                    p.x += p.vx * 0.16f
                    p.y += p.vy * 0.16f
                    p.radius *= 0.94f
                }
                invalidate()
            }
            doOnEnd {
                animatingMatch = null
                sparkleParticles.clear()
                invalidate()
            }
            start()
        }
    }

    private val boardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(214, 238, 221) }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.BLACK }
    private val boardStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.BLACK
    }
    private val tileDepthPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(24, 35, 40) }
    private val tileStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = Color.BLACK
    }
    private val facePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val stateStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val stateOutline = RectF()
    private val tileIcons = MahjongTileIcons()
    private val blockedShade = Color.rgb(90, 98, 104)
    private val selectedColor = Color.rgb(158, 217, 231)
    private val selectedOutline = Color.rgb(9, 101, 129)
    private val hintOutline = Color.rgb(168, 100, 0)

    private val symbolPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        textAlign = Paint.Align.CENTER
    }
    private val textBounds = Rect()

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateGeometry()
    }

    private fun updateGeometry() {
        val eng = engine ?: return
        finalPair = eng.finalPairDisplay()
        val tiles = finalPair ?: eng.tiles
        val dp = resources.displayMetrics.density
        val frameWidth = minOf(width - 8f * dp, 484f * dp)
        val frameHeight = minOf(height - 8f * dp, frameWidth * 1.17f)
        val left = (width - frameWidth - 4f * dp) / 2f
        val top = (height - frameHeight - 4f * dp) / 2f
        boardRect.set(left, top, left + frameWidth, top + frameHeight)
        tileArea.set(boardRect)
        tileArea.inset(10f * dp, 12f * dp)
        // Keep the layout steady when tiles are removed, and leave room for lift and hard shadows.
        geometry = MahjongBoardGeometry.fit(tiles, tileArea.width(), tileArea.height(), 64f * dp)
    }

    private fun getFaceRect(tile: MahjongTile, grid: MahjongBoardGeometry, out: RectF) {
        val selected = engine?.selectedTileId == tile.id
        val x = tileArea.left + grid.left(tile) + (wobbleTiles[tile.id] ?: 0f)
        val y = tileArea.top + grid.top(tile) - if (selected) grid.lift else 0f
        out.set(x, y, x + grid.tileWidth, y + grid.tileHeight)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        val grid = geometry ?: return

        val dp = resources.displayMetrics.density
        val boardRadius = 16f * dp
        val shadow = 4f * dp
        canvas.drawRoundRect(
            boardRect.left + shadow, boardRect.top + shadow,
            boardRect.right + shadow, boardRect.bottom + shadow,
            boardRadius, boardRadius, shadowPaint
        )
        canvas.drawRoundRect(boardRect, boardRadius, boardRadius, boardPaint)
        boardStrokePaint.strokeWidth = 2.25f * dp
        canvas.drawRoundRect(boardRect, boardRadius, boardRadius, boardStrokePaint)

        tileStrokePaint.strokeWidth = grid.stroke
        stateStrokePaint.strokeWidth = grid.tileWidth * 0.055f
        symbolPaint.textSize = grid.tileWidth * 0.40f
        val corner = grid.tileWidth * 0.155f
        val hintPair = eng.hintPair
        for (tile in finalPair ?: eng.tiles.filterNot { it.isRemoved }.sortedWith(tileOrder)) {
            getFaceRect(tile, grid, face)
            depthFace.set(face)
            depthFace.offset(grid.depth, grid.depth)
            canvas.drawRoundRect(depthFace, corner, corner, tileDepthPaint)
            canvas.drawRoundRect(depthFace, corner, corner, tileStrokePaint)

            val free = eng.isTileFree(tile)
            val symbol = MahjongSymbols.getSymbol(tile.symbolId)
            facePaint.color = if (free) symbol.face else ColorUtils.blendARGB(symbol.face, blockedShade, 0.43f)
            canvas.drawRoundRect(face, corner, corner, facePaint)
            canvas.drawRoundRect(face, corner, corner, tileStrokePaint)

            facePaint.color = when (tile.id) {
                eng.selectedTileId -> selectedOutline
                hintPair?.first, hintPair?.second -> hintOutline
                else -> Color.TRANSPARENT
            }
            if (facePaint.color != Color.TRANSPARENT) {
                stateStrokePaint.color = facePaint.color
                val inset = grid.tileWidth * 0.072f
                stateOutline.set(face)
                stateOutline.inset(inset, inset)
                canvas.drawRoundRect(stateOutline, corner - inset, corner - inset, stateStrokePaint)
            }

            val cx = face.centerX()
            val ink = if (free) symbol.ink else ColorUtils.blendARGB(symbol.ink, Color.BLACK, 0.33f)
            tileIcons.draw(canvas, symbol, ink, cx, face.top + grid.tileHeight * 0.36f, grid.tileWidth * 0.56f)
            symbolPaint.color = ink
            val value = symbol.valueStr
            symbolPaint.getTextBounds(value, 0, value.length, textBounds)
            val baseline = face.top + grid.tileHeight * 0.75f - textBounds.exactCenterY()
            canvas.drawText(value, cx, baseline, symbolPaint)
        }

        animatingMatch?.let { match ->
            val scale = 1f - match.progress
            val alpha = (scale * 255).toInt().coerceIn(0, 255)
            facePaint.color = selectedColor
            facePaint.alpha = alpha
            tileStrokePaint.alpha = alpha
            for (rect in listOf(match.rect1, match.rect2)) {
                canvas.save()
                canvas.scale(scale, scale, rect.centerX(), rect.centerY())
                canvas.drawRoundRect(rect, corner, corner, facePaint)
                canvas.drawRoundRect(rect, corner, corner, tileStrokePaint)
                canvas.restore()
            }
            tileStrokePaint.alpha = 255
        }

        for (particle in sparkleParticles) {
            particlePaint.color = particle.color
            canvas.drawCircle(particle.x, particle.y, particle.radius, particlePaint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val eng = engine ?: return super.onTouchEvent(event)
        val grid = geometry ?: return false
        if (eng.isWon || animatingMatch != null || event.actionMasked != MotionEvent.ACTION_DOWN) {
            return super.onTouchEvent(event)
        }

        val tiles = finalPair ?: eng.tiles.filterNot { it.isRemoved }.sortedWith(tileOrder)
        for (tile in tiles.asReversed()) {
            getFaceRect(tile, grid, face)
            depthFace.set(face)
            depthFace.offset(grid.depth, grid.depth)
            if (!face.contains(event.x, event.y) && !depthFace.contains(event.x, event.y)) continue

            if (!eng.isTileFree(tile)) {
                triggerTileWobble(tile.id, grid.wobble)
                return true
            }

            val firstTile = tiles.firstOrNull { it.id == eng.selectedTileId }
            val matches = firstTile != null && firstTile.id != tile.id && firstTile.symbolId == tile.symbolId
            if (matches && firstTile != null) {
                val firstRect = RectF()
                getFaceRect(firstTile, grid, firstRect)
                val secondRect = RectF(face)
                if (eng.selectTile(tile.id)) {
                    onTileMatchedListener?.invoke()
                    triggerMatchAnim(firstRect, secondRect, MahjongSymbols.getSymbol(tile.symbolId).ink)
                }
            } else {
                eng.selectTile(tile.id)
                invalidate()
                onTileMatchedListener?.invoke()
            }
            return true
        }
        return super.onTouchEvent(event)
    }
}
