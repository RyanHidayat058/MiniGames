package com.ryan.minigames.game.monopoly

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.view.animation.LinearInterpolator
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

class MonopolyBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var engine: MonopolyEngine? = null
        set(value) {
            field = value
            invalidate()
        }

    var localPlayerId: String? = null
    var onTileTapped: ((Int) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    // Warm Tactile Editorial palette
    private val parchment = 0xFFEFE7D8.toInt()
    private val ivory = 0xFFF9F4EA.toInt()
    private val oatSand = 0xFFE3D9C6.toInt()
    private val ink = 0xFF231E1A.toInt()
    private val umber = 0xFF5B5147.toInt()
    private val terracotta = 0xFFC45A3D.toInt()
    private val forest = 0xFF3A6E53.toInt()
    private val ochre = 0xFFC98C32.toInt()
    private val slate = 0xFF395575.toInt()

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = ink
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ink
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-black", Typeface.NORMAL)
    }
    private val subTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = umber
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
    }

    // Geometry: 11x11 layout where corners are 1.45x standard edge tile width
    private val boardRect = RectF()
    private val tileRects = Array(40) { RectF() }
    private val centerRect = RectF()

    // Dice roll & pawn hop animation state
    private var diceRolling = false
    private var diceShowingResult = false
    private var animDice1 = 1
    private var animDice2 = 1
    private var movingPlayerId: String? = null
    private var movingTilePos: Float = 0f
    private var movingHopHeight: Float = 0f
    private var activeAnim: Animator? = null
    private var pendingMoveRunnable: Runnable? = null

    fun holdPawnAt(playerId: String, tileIndex: Int) {
        movingPlayerId = playerId
        movingTilePos = tileIndex.coerceIn(0, 39).toFloat()
        movingHopHeight = 0f
        invalidate()
    }

    fun releaseHeldPawn() {
        movingPlayerId = null
        movingHopHeight = 0f
        invalidate()
    }

    fun animateDiceAndMove(
        d1: Int,
        d2: Int,
        playerId: String?,
        fromTile: Int?,
        toTile: Int?,
        keepHeldAtEnd: Boolean = false,
        onStepSound: ((Int) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ) {
        activeAnim?.cancel()
        pendingMoveRunnable?.let { removeCallbacks(it) }
        pendingMoveRunnable = null
        diceRolling = true
        diceShowingResult = false
        // Anchor pawn at starting tile IMMEDIATELY so it never flashes at destination while dice roll!
        if (playerId != null && fromTile != null) {
            movingPlayerId = playerId
            movingTilePos = fromTile.coerceIn(0, 39).toFloat()
            movingHopHeight = 0f
        }
        invalidate()

        var lastStep = -1
        val diceAnim = ValueAnimator.ofInt(0, 14).apply {
            duration = 820L
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { va ->
                val step = va.animatedValue as Int
                if (step != lastStep) {
                    lastStep = step
                    if (step < 14) {
                        animDice1 = ((animDice1 + (1..4).random()) % 6) + 1
                        animDice2 = ((animDice2 + (1..4).random()) % 6) + 1
                    } else {
                        animDice1 = d1
                        animDice2 = d2
                    }
                    invalidate()
                }
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    diceRolling = false
                    diceShowingResult = true
                    animDice1 = d1
                    animDice2 = d2
                    invalidate()
                    // Pause 650ms so player clearly reads both dice faces & sum BEFORE pawn starts walking!
                    val launchMove = Runnable {
                        pendingMoveRunnable = null
                        diceShowingResult = false
                        if (playerId != null && fromTile != null && toTile != null && fromTile != toTile) {
                            animatePawnOnly(playerId, fromTile, toTile, keepHeldAtEnd, onStepSound, onComplete)
                        } else {
                            if (!keepHeldAtEnd) {
                                movingPlayerId = null
                                movingHopHeight = 0f
                            }
                            invalidate()
                            onComplete?.invoke()
                        }
                    }
                    pendingMoveRunnable = launchMove
                    postDelayed(launchMove, 650L)
                }
            })
        }
        activeAnim = diceAnim
        diceAnim.start()
    }

    fun animatePawnOnly(
        playerId: String,
        fromTile: Int,
        toTile: Int,
        keepHeldAtEnd: Boolean = false,
        onStepSound: ((Int) -> Unit)? = null,
        onComplete: (() -> Unit)? = null
    ) {
        if (fromTile == toTile) {
            if (!keepHeldAtEnd) releaseHeldPawn()
            onComplete?.invoke()
            return
        }
        val forwardSteps = ((toTile - fromTile) + 40) % 40
        val backwardSteps = ((fromTile - toTile) + 40) % 40
        val isShortBack = backwardSteps in 1..5
        val isShortForward = forwardSteps in 1..15
        val steps = when {
            isShortForward -> forwardSteps
            isShortBack -> backwardSteps
            else -> 1
        }
        val dir = if (isShortBack && !isShortForward) -1f else 1f

        movingPlayerId = playerId
        movingTilePos = fromTile.toFloat()
        var lastStepFired = -1
        val moveAnim = ValueAnimator.ofFloat(0f, steps.toFloat()).apply {
            duration = (steps * 210L).coerceIn(320L, 3200L)
            interpolator = LinearInterpolator()
            addUpdateListener { va ->
                val v = va.animatedValue as Float
                val curStep = v.toInt()
                if (curStep > lastStepFired && curStep < steps) {
                    lastStepFired = curStep
                    onStepSound?.invoke(curStep)
                }
                movingTilePos = if (!isShortForward && !isShortBack) {
                    // Long jump (e.g., Card move to Denpasar/Jakarta/Penjara)
                    if (v < 0.5f) fromTile.toFloat() else toTile.toFloat()
                } else {
                    ((fromTile + dir * v) % 40f + 40f) % 40f
                }
                val frac = v - curStep
                movingHopHeight = sin(frac * Math.PI).toFloat() * dp(8f)
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (keepHeldAtEnd) {
                        movingTilePos = toTile.toFloat()
                        movingHopHeight = 0f
                    } else {
                        movingPlayerId = null
                        movingHopHeight = 0f
                    }
                    invalidate()
                    onComplete?.invoke()
                }
            })
        }
        activeAnim = moveAnim
        moveAnim.start()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        val size = min(w, h)
        setMeasuredDimension(size, size)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeGeometry(w.toFloat(), h.toFloat())
    }

    private fun computeGeometry(w: Float, h: Float) {
        val pad = dp(4f)
        val size = min(w, h) - pad * 2f - dp(3f)
        val left = (w - size) / 2f
        val top = (h - size - dp(3f)) / 2f
        boardRect.set(left, top, left + size, top + size)

        // Corner width = 1.45 * edgeWidth -> 2*1.45 + 9 = 11.9 units
        val unit = size / 11.9f
        val corner = unit * 1.45f

        // Bottom row: 0 (bottom-right) -> 10 (bottom-left)
        tileRects[0].set(left + size - corner, top + size - corner, left + size, top + size)
        for (i in 1..9) {
            val r = left + size - corner - (i - 1) * unit
            tileRects[i].set(r - unit, top + size - corner, r, top + size)
        }
        tileRects[10].set(left, top + size - corner, left + corner, top + size)

        // Left column: 11 (bottom-left up) -> 19 -> 20 (top-left)
        for (i in 1..9) {
            val b = top + size - corner - (i - 1) * unit
            tileRects[10 + i].set(left, b - unit, left + corner, b)
        }
        tileRects[20].set(left, top, left + corner, top + corner)

        // Top row: 21 -> 29 -> 30 (top-right)
        for (i in 1..9) {
            val l = left + corner + (i - 1) * unit
            tileRects[20 + i].set(l, top, l + unit, top + corner)
        }
        tileRects[30].set(left + size - corner, top, left + size, top + corner)

        // Right column: 31 -> 39 (top-right down)
        for (i in 1..9) {
            val t = top + corner + (i - 1) * unit
            tileRects[30 + i].set(left + size - corner, t, left + size, t + unit)
        }

        centerRect.set(left + corner, top + corner, left + size - corner, top + size - corner)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (boardRect.isEmpty) computeGeometry(width.toFloat(), height.toFloat())
        val eng = engine

        // Hard offset shadow (0dp 3dp 0dp #231E1A)
        fillPaint.color = ink
        canvas.drawRoundRect(
            boardRect.left, boardRect.top + dp(3f),
            boardRect.right, boardRect.bottom + dp(3f),
            dp(8f), dp(8f), fillPaint
        )

        // Board base
        fillPaint.color = ivory
        canvas.drawRoundRect(boardRect, dp(8f), dp(8f), fillPaint)

        // Center inner area
        fillPaint.color = parchment
        canvas.drawRect(centerRect, fillPaint)
        drawCenterDecor(canvas, eng)

        // Draw all 40 tiles
        for (i in 0 until 40) {
            drawTile(canvas, MonopolyBoardData.tiles[i], tileRects[i], eng)
        }

        // Crisp outer border
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(boardRect, dp(8f), dp(8f), strokePaint)
        strokePaint.strokeWidth = dp(1.5f)
        canvas.drawRect(centerRect, strokePaint)

        // Draw pawns on top
        if (eng != null) {
            drawPawns(canvas, eng)
        }
    }

    private fun drawCenterDecor(canvas: Canvas, eng: MonopolyEngine?) {
        val cx = centerRect.centerX()
        val cy = centerRect.centerY()
        val cw = centerRect.width()

        // Title banner
        textPaint.color = ink
        textPaint.textSize = (cw * 0.088f).coerceIn(dp(11f), dp(22f))
        canvas.drawText("MONOPOLI", cx, centerRect.top + cw * 0.16f, textPaint)
        textPaint.color = terracotta
        textPaint.textSize = (cw * 0.072f).coerceIn(dp(10f), dp(18f))
        canvas.drawText("NUSANTARA", cx, centerRect.top + cw * 0.25f, textPaint)

        // Subtle Monas silhouette behind dice
        val mTop = cy - cw * 0.20f
        val mBot = cy + cw * 0.20f
        fillPaint.color = oatSand
        val monas = Path().apply {
            moveTo(cx, mTop)
            lineTo(cx + cw * 0.028f, mTop + cw * 0.06f)
            lineTo(cx + cw * 0.022f, mBot - cw * 0.06f)
            lineTo(cx + cw * 0.08f, mBot - cw * 0.06f)
            lineTo(cx + cw * 0.10f, mBot)
            lineTo(cx - cw * 0.10f, mBot)
            lineTo(cx - cw * 0.08f, mBot - cw * 0.06f)
            lineTo(cx - cw * 0.022f, mBot - cw * 0.06f)
            lineTo(cx - cw * 0.028f, mTop + cw * 0.06f)
            close()
        }
        canvas.drawPath(monas, fillPaint)
        strokePaint.strokeWidth = dp(1f)
        strokePaint.color = 0xFFC4B69F.toInt()
        canvas.drawPath(monas, strokePaint)

        // Two tactile dice in center
        val d1 = if (diceRolling || diceShowingResult) animDice1 else (eng?.lastDice1 ?: 1)
        val d2 = if (diceRolling || diceShowingResult) animDice2 else (eng?.lastDice2 ?: 1)
        val dieSize = (cw * 0.19f).coerceIn(dp(24f), dp(46f))
        val gap = dieSize * 0.28f
        val dieY = cy - dieSize * 0.42f
        drawDie(canvas, cx - dieSize - gap / 2f, dieY, dieSize, d1)
        drawDie(canvas, cx + gap / 2f, dieY, dieSize, d2)

        // Exact dice sum label right below dice (highlights doubles during result pause!)
        val isDouble = (d1 == d2)
        textPaint.color = when {
            diceRolling -> terracotta
            diceShowingResult && isDouble -> forest
            else -> ink
        }
        textPaint.textSize = (cw * 0.058f).coerceIn(dp(8.5f), dp(14.5f))
        val diceLabel = when {
            diceRolling -> "Mengocok dadu..."
            isDouble -> "$d1 + $d2 = ${d1 + d2} (KEMBAR!)"
            else -> "$d1 + $d2 = ${d1 + d2}"
        }
        canvas.drawText(diceLabel, cx, dieY + dieSize + dp(15f), textPaint)

        // Bottom caption: tap hint
        subTextPaint.color = umber
        subTextPaint.textSize = (cw * 0.044f).coerceIn(dp(7.5f), dp(12f))
        canvas.drawText("Ketuk petak untuk lihat sertifikat & bangun", cx, centerRect.bottom - cw * 0.08f, subTextPaint)
    }

    private fun drawDie(canvas: Canvas, x: Float, y: Float, size: Float, value: Int) {
        val r = size * 0.18f
        fillPaint.color = ink
        canvas.drawRoundRect(x, y + dp(2.5f), x + size, y + size + dp(2.5f), r, r, fillPaint)
        fillPaint.color = ivory
        canvas.drawRoundRect(x, y, x + size, y + size, r, r, fillPaint)
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1.5f)
        canvas.drawRoundRect(x, y, x + size, y + size, r, r, strokePaint)

        val pipR = size * 0.095f
        val p1 = size * 0.26f
        val p2 = size * 0.50f
        val p3 = size * 0.74f
        fillPaint.color = if (value == 1) terracotta else ink

        fun pip(px: Float, py: Float) = canvas.drawCircle(x + px, y + py, pipR, fillPaint)
        when (value) {
            1 -> pip(p2, p2)
            2 -> { pip(p1, p1); pip(p3, p3) }
            3 -> { pip(p1, p1); pip(p2, p2); pip(p3, p3) }
            4 -> { pip(p1, p1); pip(p3, p1); pip(p1, p3); pip(p3, p3) }
            5 -> { pip(p1, p1); pip(p3, p1); pip(p2, p2); pip(p1, p3); pip(p3, p3) }
            else -> { pip(p1, p1); pip(p3, p1); pip(p1, p2); pip(p3, p2); pip(p1, p3); pip(p3, p3) }
        }
    }

    private fun drawTile(canvas: Canvas, tile: MonopolyTile, rect: RectF, eng: MonopolyEngine?) {
        val prop = eng?.properties?.get(tile.index)
        val owner = prop?.ownerId?.let { eng.playerById(it) }

        // Tile background
        fillPaint.color = when {
            tile.type == TileType.GO -> 0xFFE5DFC8.toInt()
            tile.type == TileType.JAIL -> 0xFFE8D8C8.toInt()
            tile.type == TileType.GO_TO_JAIL -> 0xFFEDD4CC.toInt()
            tile.type == TileType.FREE_PARKING -> 0xFFDCE6DB.toInt()
            prop?.isMortgaged == true -> oatSand
            else -> ivory
        }
        canvas.drawRect(rect, fillPaint)

        // Color band for PROPERTY tiles (facing board interior)
        if (tile.type == TileType.PROPERTY) {
            val band = min(rect.width(), rect.height()) * 0.26f
            fillPaint.color = tile.group.colorHex
            val bandRect = when (tile.index) {
                in 1..9 -> RectF(rect.left, rect.top, rect.right, rect.top + band)
                in 11..19 -> RectF(rect.right - band, rect.top, rect.right, rect.bottom)
                in 21..29 -> RectF(rect.left, rect.bottom - band, rect.right, rect.bottom)
                else -> RectF(rect.left, rect.top, rect.left + band, rect.bottom)
            }
            canvas.drawRect(bandRect, fillPaint)
            strokePaint.color = ink
            strokePaint.strokeWidth = dp(0.8f)
            canvas.drawRect(bandRect, strokePaint)

            // Houses (1..4 green) or Hotel (5 terracotta) inside color band
            val houses = prop?.houses ?: 0
            if (houses > 0) {
                drawHousesInBand(canvas, bandRect, houses)
            }
        }

        // Owner color indicator strip along outer edge
        if (owner != null) {
            val strip = dp(3.5f)
            fillPaint.color = owner.pawnColor.colorInt
            when (tile.index) {
                in 1..9 -> canvas.drawRect(rect.left, rect.bottom - strip, rect.right, rect.bottom, fillPaint)
                in 11..19 -> canvas.drawRect(rect.left, rect.top, rect.left + strip, rect.bottom, fillPaint)
                in 21..29 -> canvas.drawRect(rect.left, rect.top, rect.right, rect.top + strip, fillPaint)
                else -> canvas.drawRect(rect.right - strip, rect.top, rect.right, rect.bottom, fillPaint)
            }
        }

        // Tile short name + price
        val isCorner = tile.index % 10 == 0
        val minDim = min(rect.width(), rect.height())
        textPaint.color = if (prop?.isMortgaged == true) umber else ink
        textPaint.textSize = (minDim * if (isCorner) 0.17f else 0.22f).coerceIn(dp(5.5f), dp(10.5f))

        val cx = rect.centerX()
        val cy = rect.centerY()
        val label = when (tile.type) {
            TileType.CHANCE -> "?"
            TileType.COMMUNITY -> "DANA"
            else -> tile.shortName
        }
        if (tile.type == TileType.CHANCE) {
            textPaint.color = terracotta
            textPaint.textSize = (minDim * 0.42f).coerceIn(dp(9f), dp(16f))
            canvas.drawText("?", cx, cy + textPaint.textSize * 0.36f, textPaint)
        } else {
            val labelY = if (tile.price > 0 && !isCorner) cy + textPaint.textSize * 0.1f else cy + textPaint.textSize * 0.35f
            canvas.drawText(label, cx, labelY, textPaint)
            if (tile.price > 0 && !isCorner) {
                subTextPaint.color = umber
                subTextPaint.textSize = (minDim * 0.19f).coerceIn(dp(4.8f), dp(8.5f))
                val priceLabel = if (prop?.isMortgaged == true) "GADAI" else "${tile.price}k"
                canvas.drawText(priceLabel, cx, labelY + subTextPaint.textSize * 1.15f, subTextPaint)
            }
        }

        // Tile cell border
        strokePaint.color = ink
        strokePaint.strokeWidth = dp(1f)
        canvas.drawRect(rect, strokePaint)
    }

    private fun drawHousesInBand(canvas: Canvas, band: RectF, houses: Int) {
        val horizontal = band.width() >= band.height()
        if (houses >= 5) {
            // Hotel: solid terracotta rectangle with ivory outline
            val w = min(band.width(), band.height()) * 0.72f
            fillPaint.color = terracotta
            val l = band.centerX() - w * 0.7f
            val t = band.centerY() - w * 0.5f
            canvas.drawRect(l, t, l + w * 1.4f, t + w, fillPaint)
            strokePaint.color = ivory
            strokePaint.strokeWidth = dp(0.9f)
            canvas.drawRect(l, t, l + w * 1.4f, t + w, strokePaint)
        } else {
            val dotR = min(band.width(), band.height()) * 0.28f
            fillPaint.color = forest
            strokePaint.color = ivory
            strokePaint.strokeWidth = dp(0.7f)
            for (i in 0 until houses) {
                val frac = (i + 1f) / (houses + 1f)
                val px = if (horizontal) band.left + band.width() * frac else band.centerX()
                val py = if (horizontal) band.centerY() else band.top + band.height() * frac
                canvas.drawCircle(px, py, dotR, fillPaint)
                canvas.drawCircle(px, py, dotR, strokePaint)
            }
        }
    }

    private fun drawPawns(canvas: Canvas, eng: MonopolyEngine) {
        val active = eng.players.filter { !it.isBankrupt }
        val pawnR = (boardRect.width() * 0.022f).coerceIn(dp(5.5f), dp(11f))

        // Group static players by tile so multiple pawns on the same tile don't overlap
        val grouped = active.filter { it.id != movingPlayerId }.groupBy { it.position }
        for ((tileIdx, list) in grouped) {
            val rect = tileRects[tileIdx.coerceIn(0, 39)]
            list.forEachIndexed { slot, player ->
                val (ox, oy) = pawnOffset(slot, list.size, pawnR * 0.95f)
                drawSinglePawn(
                    canvas = canvas,
                    cx = rect.centerX() + ox,
                    cy = rect.centerY() + oy,
                    radius = pawnR,
                    player = player,
                    isCurrentTurn = eng.currentPlayer.id == player.id,
                    isLocal = player.id == localPlayerId
                )
            }
        }

        // Draw animated moving pawn on top
        val mId = movingPlayerId
        if (mId != null) {
            val mp = active.firstOrNull { it.id == mId }
            if (mp != null) {
                val idx0 = movingTilePos.toInt().coerceIn(0, 39)
                val idx1 = (idx0 + 1) % 40
                val frac = movingTilePos - idx0
                val r0 = tileRects[idx0]
                val r1 = tileRects[idx1]
                val cx = r0.centerX() + (r1.centerX() - r0.centerX()) * frac
                val cy = r0.centerY() + (r1.centerY() - r0.centerY()) * frac - movingHopHeight
                drawSinglePawn(canvas, cx, cy, pawnR * 1.12f, mp, true, mp.id == localPlayerId)
            }
        }
    }

    private fun pawnOffset(index: Int, total: Int, spread: Float): Pair<Float, Float> {
        if (total <= 1) return 0f to 0f
        return when (index % 4) {
            0 -> -spread to -spread * 0.7f
            1 -> spread to -spread * 0.7f
            2 -> -spread to spread * 0.7f
            else -> spread to spread * 0.7f
        }
    }

    private fun drawSinglePawn(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        player: MonopolyPlayer,
        isCurrentTurn: Boolean,
        isLocal: Boolean
    ) {
        // Active turn halo ring
        if (isCurrentTurn) {
            strokePaint.color = ochre
            strokePaint.strokeWidth = dp(2.2f)
            canvas.drawCircle(cx, cy, radius + dp(3f), strokePaint)
        }
        // Hard offset shadow
        fillPaint.color = ink
        canvas.drawCircle(cx, cy + dp(2f), radius, fillPaint)
        // Pawn body
        fillPaint.color = player.pawnColor.colorInt
        canvas.drawCircle(cx, cy, radius, fillPaint)
        // Crisp ivory ring for local player, ink border for others
        strokePaint.color = if (isLocal) ivory else ink
        strokePaint.strokeWidth = dp(if (isLocal) 2f else 1.4f)
        canvas.drawCircle(cx, cy, radius, strokePaint)
        // Initial letter inside pawn
        textPaint.color = ivory
        textPaint.textSize = radius * 1.05f
        val initial = player.name.firstOrNull()?.uppercaseChar()?.toString() ?: "P"
        canvas.drawText(initial, cx, cy + radius * 0.36f, textPaint)
    }

    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                if (abs(event.x - downX) < dp(16f) && abs(event.y - downY) < dp(16f)) {
                    for (i in 0 until 40) {
                        if (tileRects[i].contains(event.x, event.y)) {
                            onTileTapped?.invoke(i)
                            return true
                        }
                    }
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }
}
