package com.ryan.minigames.game.beadsort

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View
import android.view.ViewConfiguration
import android.view.animation.AccelerateDecelerateInterpolator
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import kotlin.math.*

class BeadSortBoardView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr), HasCustomTouchSound {

    var engine: BeadSortEngine? = null
        set(value) {
            field = value
            activeFlights.clear()
            hiddenBoardCells.clear()
            hiddenTraySlots.clear()
            sparkleEffects.clear()
            colorCelebrateAnimator?.cancel()
            victoryCleanAnimator?.cancel()
            celebratingColor = 0
            colorCelebrateProgress = 0f
            victoryCleanProgress = 0f
            victoryAnimating = false
            resetZoom(notify = true)
            computeLayout(width.toFloat(), height.toFloat())
            invalidate()
        }

    var onMoveListener: (() -> Unit)? = null
    var onVictoryListener: (() -> Unit)? = null
    var onDeadlockListener: (() -> Unit)? = null
    var onZoomChangedListener: ((Float) -> Unit)? = null

    private val density = resources.displayMetrics.density
    private fun dp(v: Float) = v * density

    // Warm Tactile Editorial palette constants (zero pure #000000 / #FFFFFF)
    private val inkColor = Color.parseColor("#231E1A")
    private val ivoryColor = Color.parseColor("#F9F4EA")
    private val oatSandColor = Color.parseColor("#E3D9C6")
    private val terracottaColor = Color.parseColor("#C45A3D")
    private val sageColor = Color.parseColor("#3A6E53")
    private val warmOchreColor = Color.parseColor("#C98C32")

    // Clamped Pinch-to-Zoom & Pan state (board viewport only; bottom trays stay fixed)
    private val minZoom = 1.0f
    private val maxZoom = 2.4f
    private var zoomScale = 1.0f
    private var panX = 0f
    private var panY = 0f
    private val boardViewportRect = RectF()
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop.toFloat().coerceAtLeast(dp(8f))
    private var isPanning = false
    private var wasPinching = false
    private var touchStartedInTray = false
    private var lastTouchX = 0f
    private var lastTouchY = 0f

    private val scaleGestureDetector = ScaleGestureDetector(
        context,
        object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
            override fun onScaleBegin(detector: ScaleGestureDetector): Boolean {
                wasPinching = true
                isPanning = false
                return true
            }

            override fun onScale(detector: ScaleGestureDetector): Boolean {
                val oldScale = zoomScale
                val newScale = (oldScale * detector.scaleFactor).coerceIn(minZoom, maxZoom)
                if (abs(newScale - oldScale) > 0.0005f) {
                    val vpCx = boardViewportRect.centerX()
                    val vpCy = boardViewportRect.centerY()
                    val focusX = detector.focusX
                    val focusY = detector.focusY
                    val ratio = newScale / oldScale
                    // Keep pinch focal point anchored under the user's fingers
                    panX = (focusX - vpCx) * (1f - ratio) + panX * ratio
                    panY = (focusY - vpCy) * (1f - ratio) + panY * ratio
                    zoomScale = newScale
                    clampPan()
                    onZoomChangedListener?.invoke(zoomScale)
                    invalidate()
                }
                return true
            }
        }
    )

    fun resetZoom(notify: Boolean = true) {
        zoomScale = 1.0f
        panX = 0f
        panY = 0f
        if (notify) onZoomChangedListener?.invoke(zoomScale)
        invalidate()
    }

    private fun clampPan() {
        val eng = engine
        if (eng == null || zoomScale <= 1.01f || cellSize <= 0f) {
            zoomScale = 1.0f
            panX = 0f
            panY = 0f
            return
        }
        val stickerPad = cellSize * 0.6f
        val scaledBoardW = (eng.stage.gridWidth * cellSize + stickerPad) * zoomScale
        val scaledBoardH = (eng.stage.gridHeight * cellSize + stickerPad) * zoomScale
        val vpW = boardViewportRect.width()
        val vpH = boardViewportRect.height()

        // Strictly clamp pan so board edges can never drift far off-screen
        val maxPanX = if (scaledBoardW <= vpW) 0f else (scaledBoardW - vpW) * 0.5f + dp(10f)
        val maxPanY = if (scaledBoardH <= vpH) 0f else (scaledBoardH - vpH) * 0.5f + dp(10f)

        panX = panX.coerceIn(-maxPanX, maxPanX)
        panY = panY.coerceIn(-maxPanY, maxPanY)
    }

    private fun boardToScreen(bx: Float, by: Float): Pair<Float, Float> {
        val vpCx = boardViewportRect.centerX()
        val vpCy = boardViewportRect.centerY()
        val sx = vpCx + panX + (bx - vpCx) * zoomScale
        val sy = vpCy + panY + (by - vpCy) * zoomScale
        return sx to sy
    }

    private fun screenToBoard(sx: Float, sy: Float): Pair<Float, Float> {
        val vpCx = boardViewportRect.centerX()
        val vpCy = boardViewportRect.centerY()
        val bx = vpCx + (sx - vpCx - panX) / zoomScale
        val by = vpCy + (sy - vpCy - panY) / zoomScale
        return bx to by
    }

    // Paints (Warm Tactile Editorial)
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = inkColor
        strokeWidth = dp(2f)
    }

    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = inkColor
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ivoryColor
    }

    private val stickerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ivoryColor
    }

    private val stickerShadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(42, 35, 30, 26)
    }

    private val highlightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = terracottaColor
        strokeWidth = dp(3.5f)
    }

    private val cellBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beadFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val beadStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = inkColor
        strokeWidth = dp(1.2f)
    }

    private val beadShinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = ivoryColor
    }

    private val sparklePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    // Layout geometry (single unified 6x3 18-slot tray at bottom)
    private val trayRect = RectF()
    private var boardLeft = 0f
    private var boardTop = 0f
    private var cellSize = 0f

    // Animation state
    private data class FlyingBead(
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val radius: Float,
        val color: Int,
        val startTimeMs: Long,
        val durationMs: Long,
        val isLandingCorrect: Boolean,
        val destBoardPos: Pair<Int, Int>? = null,
        val destTraySlot: Int? = null,
        var landed: Boolean = false
    )

    private data class SparkleParticle(
        var x: Float,
        var y: Float,
        val vx: Float,
        val vy: Float,
        val color: Int,
        val baseSize: Float,
        var alpha: Float = 1f,
        var rotation: Float = 0f,
        val rotSpeed: Float = 0f
    )

    private data class SparkleEffect(
        val cx: Float,
        val cy: Float,
        val particles: List<SparkleParticle>,
        var progress: Float = 0f
    )

    private val activeFlights = mutableListOf<FlyingBead>()
    private val hiddenBoardCells = HashSet<Pair<Int, Int>>() // solved cells waiting for bead arrival
    private val hiddenTraySlots = HashSet<Int>()              // unified tray slot indices waiting for arrival
    private val sparkleEffects = mutableListOf<SparkleEffect>()
    private var flightAnimator: ValueAnimator? = null
    private var colorCelebrateAnimator: ValueAnimator? = null
    private var victoryCleanAnimator: ValueAnimator? = null
    private var celebratingColor: Int = 0
    private var colorCelebrateProgress: Float = 0f
    private var victoryCleanProgress: Float = 0f
    private var victoryAnimating = false

    private val isAnimating: Boolean
        get() = activeFlights.isNotEmpty() || victoryAnimating

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        computeLayout(w.toFloat(), h.toFloat())
    }

    private fun computeLayout(w: Float, h: Float) {
        if (w <= 0f || h <= 0f) return
        val padH = dp(12f)
        val padTop = dp(8f)
        val padBottom = dp(14f)

        val trayH = dp(104f).coerceAtMost(h * 0.22f)
        val trayW = (trayH * 2.0f).coerceAtMost(w - padH * 2f)
        val trayY = h - padBottom - trayH
        val trayStartX = (w - trayW) / 2f

        trayRect.set(trayStartX, trayY, trayStartX + trayW, trayY + trayH)

        val eng = engine ?: return
        val gw = eng.stage.gridWidth.coerceAtLeast(1)
        val gh = eng.stage.gridHeight.coerceAtLeast(1)

        val availW = w - padH * 2f
        val availH = if (eng.isShowcaseMode) {
            h - padTop - padBottom
        } else {
            trayY - padTop - dp(12f)
        }
        boardViewportRect.set(0f, 0f, w, if (eng.isShowcaseMode) h else (trayY - dp(8f)))
        cellSize = min(availW / (gw + 0.8f), availH / (gh + 0.8f))

        val totalBoardW = gw * cellSize
        val totalBoardH = gh * cellSize
        boardLeft = (w - totalBoardW) / 2f
        boardTop = padTop + (availH - totalBoardH) / 2f
        clampPan()
    }

    private fun cellCenter(row: Int, col: Int): Pair<Float, Float> {
        return (boardLeft + (col + 0.5f) * cellSize) to (boardTop + (row + 0.5f) * cellSize)
    }

    private fun traySlotCenter(slotIdx: Int): Pair<Float, Float> {
        val padH = trayRect.width() * 0.04f
        val padV = trayRect.height() * 0.08f
        val innerW = trayRect.width() - padH * 2f
        val innerH = trayRect.height() - padV * 2f
        val cw = innerW / BeadTray.COLS.toFloat()
        val ch = innerH / BeadTray.ROWS.toFloat()
        val clamped = slotIdx.coerceIn(0, BeadTray.CAPACITY - 1)
        val r = clamped / BeadTray.COLS
        val c = clamped % BeadTray.COLS
        return (trayRect.left + padH + (c + 0.5f) * cw) to (trayRect.top + padV + (r + 0.5f) * ch)
    }

    private fun hitTestTraySlot(x: Float, y: Float): Int {
        val padH = trayRect.width() * 0.04f
        val padV = trayRect.height() * 0.08f
        val innerW = trayRect.width() - padH * 2f
        val innerH = trayRect.height() - padV * 2f
        val cw = innerW / BeadTray.COLS.toFloat()
        val ch = innerH / BeadTray.ROWS.toFloat()
        val col = ((x - (trayRect.left + padH)) / cw).toInt().coerceIn(0, BeadTray.COLS - 1)
        val row = ((y - (trayRect.top + padV)) / ch).toInt().coerceIn(0, BeadTray.ROWS - 1)
        return row * BeadTray.COLS + col
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val eng = engine ?: return
        if (cellSize <= 0f) computeLayout(width.toFloat(), height.toFloat())

        // 1 & 2. Draw Pegboard inside clipped, zoomable/pannable viewport
        canvas.save()
        canvas.clipRect(boardViewportRect)
        val vpCx = boardViewportRect.centerX()
        val vpCy = boardViewportRect.centerY()
        canvas.translate(vpCx + panX, vpCy + panY)
        canvas.scale(zoomScale, zoomScale)
        canvas.translate(-vpCx, -vpCy)

        drawStickerContour(canvas, eng)
        drawBoardCells(canvas, eng)
        canvas.restore()

        // 3. Draw Unified Fixed Bottom 6x3 Tray (18 slots, always reachable even while zoomed)
        if (!eng.isShowcaseMode) {
            drawUnifiedTray(canvas, eng)
        }

        // 4. Draw Flying Beads (in screen space)
        drawFlyingBeads(canvas)

        // 5. Draw Sparkles (in screen space)
        drawSparkles(canvas)
    }

    private fun drawStickerContour(canvas: Canvas, eng: BeadSortEngine) {
        val borderPad = cellSize * 0.28f
        val corner = cellSize * 0.35f
        val sh = dp(3f)

        // Shadow pass
        for (cell in eng.cells) {
            val l = boardLeft + cell.col * cellSize - borderPad + sh
            val t = boardTop + cell.row * cellSize - borderPad + sh
            val r = boardLeft + (cell.col + 1) * cellSize + borderPad + sh
            val b = boardTop + (cell.row + 1) * cellSize + borderPad + sh
            canvas.drawRoundRect(l, t, r, b, corner, corner, stickerShadowPaint)
        }

        // White sticker backing pass
        for (cell in eng.cells) {
            val l = boardLeft + cell.col * cellSize - borderPad
            val t = boardTop + cell.row * cellSize - borderPad
            val r = boardLeft + (cell.col + 1) * cellSize + borderPad
            val b = boardTop + (cell.row + 1) * cellSize + borderPad
            canvas.drawRoundRect(l, t, r, b, corner, corner, stickerPaint)
        }
    }

    private fun drawBoardCells(canvas: Canvas, eng: BeadSortEngine) {
        val beadR = cellSize * 0.41f
        val socketR = cellSize * 0.39f
        val activeHighlightColor = when {
            eng.selectedBoardCells.isNotEmpty() -> eng.selectedBoardColor
            eng.selectedTrayColor != 0 -> eng.selectedTrayColor
            else -> 0
        }
        val liftedSet = if (eng.selectedBoardCells.isEmpty()) emptySet() else eng.selectedBoardCells.toHashSet()

        for (cell in eng.cells) {
            val left = boardLeft + cell.col * cellSize
            val top = boardTop + cell.row * cellSize
            val right = left + cellSize
            val bottom = top + cellSize
            val cx = (left + right) / 2f
            val cy = (top + bottom) / 2f

            // Square tile base always tinted in targetColor
            cellBgPaint.color = cell.targetColor
            canvas.drawRect(left, top, right, bottom, cellBgPaint)

            val waitingForArrival = (cell.row to cell.col) in hiddenBoardCells
            if ((cell.row to cell.col) in liftedSet) {
                // Socket beneath lifted bead
                drawEmptySocket(canvas, cx, cy, socketR, cell.targetColor, false)
            } else if (cell.isEmpty || waitingForArrival) {
                drawEmptySocket(canvas, cx, cy, socketR, cell.targetColor, activeHighlightColor == cell.targetColor)
            } else if (cell.isSolved) {
                var extraScale = 1f
                var sheenAlpha = 0
                val maxDiag = (eng.stage.gridWidth + eng.stage.gridHeight - 2).coerceAtLeast(1).toFloat()
                val diagNorm = ((cell.row + cell.col) / maxDiag).coerceIn(0f, 1f)
                if (victoryAnimating) {
                    val waveCenter = victoryCleanProgress * 1.35f - 0.15f
                    val dist = abs(diagNorm - waveCenter)
                    if (dist < 0.24f) {
                        val local = 1f - dist / 0.24f
                        extraScale = 1f + sin(local * Math.PI.toFloat()) * 0.24f
                        sheenAlpha = (local * 200f).toInt().coerceIn(0, 220)
                    }
                } else if (celebratingColor != 0 && cell.targetColor == celebratingColor) {
                    val waveCenter = colorCelebrateProgress * 1.35f - 0.15f
                    val dist = abs(diagNorm - waveCenter)
                    if (dist < 0.28f) {
                        val local = 1f - dist / 0.28f
                        extraScale = 1f + sin(local * Math.PI.toFloat()) * 0.22f
                        sheenAlpha = (local * 185f).toInt().coerceIn(0, 200)
                    }
                }
                drawSolvedBead(canvas, cx, cy, beadR * extraScale, cell.targetColor, sheenAlpha)
            } else {
                val bc = cell.beadColor ?: cell.targetColor
                drawWrongBead(canvas, cx, cy, beadR, bc)
            }
        }

        // Draw selected beads centered cleanly in place (NO upward floating offset, NO white ring!)
        if (liftedSet.isNotEmpty()) {
            for ((r, c) in eng.selectedBoardCells) {
                val (cx, cy) = cellCenter(r, c)
                drawSelectedBead(canvas, cx, cy, beadR * 1.07f, eng.selectedBoardColor)
            }
        }
    }

    private fun drawEmptySocket(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        radius: Float,
        targetColor: Int,
        isHighlighted: Boolean
    ) {
        // Recessed pegboard hole (darker shade of targetColor)
        beadFillPaint.color = shadeColor(targetColor, 0.72f)
        canvas.drawCircle(cx, cy, radius, beadFillPaint)

        // Subtle inner rim highlight
        beadStrokePaint.color = Color.argb(55, 35, 30, 26)
        beadStrokePaint.strokeWidth = dp(0.9f)
        canvas.drawCircle(cx, cy, radius * 0.92f, beadStrokePaint)

        if (isHighlighted) {
            // Clean dark ink target ring (no distracting bright white ring)
            beadStrokePaint.color = inkColor
            beadStrokePaint.strokeWidth = dp(1.8f)
            canvas.drawCircle(cx, cy, radius * 0.96f, beadStrokePaint)
        }
    }

    private fun drawWrongBead(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        // Crisp warm shadow
        beadFillPaint.color = Color.argb(70, 35, 30, 26)
        canvas.drawCircle(cx + dp(1f), cy + dp(1.5f), radius, beadFillPaint)

        // Tactile matte bead fill
        beadFillPaint.color = color
        canvas.drawCircle(cx, cy, radius, beadFillPaint)

        // Subtle warm paper highlight dot
        beadShinePaint.alpha = 145
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.28f, radius * 0.24f, beadShinePaint)

        // Crisp Espresso Ink outline so wrong beads visually pop out against target square
        beadStrokePaint.color = Color.argb(215, 35, 30, 26)
        beadStrokePaint.strokeWidth = dp(1.1f)
        canvas.drawCircle(cx, cy, radius, beadStrokePaint)
    }

    private fun drawSelectedBead(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int) {
        // Subtle grounded shadow (stays centered on cell, never floats upward!)
        beadFillPaint.color = Color.argb(105, 35, 30, 26)
        canvas.drawCircle(cx, cy + dp(2f), radius, beadFillPaint)

        // Slightly enlarged bead fill
        beadFillPaint.color = lightenColor(color, 0.08f)
        canvas.drawCircle(cx, cy, radius, beadFillPaint)

        // Soft warm specular dot
        beadShinePaint.alpha = 170
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.28f, radius * 0.25f, beadShinePaint)

        // Clean Espresso Ink selection border (NO distracting white halo!)
        beadStrokePaint.color = inkColor
        beadStrokePaint.strokeWidth = dp(1.9f)
        canvas.drawCircle(cx, cy, radius, beadStrokePaint)
    }

    private fun drawSolvedBead(canvas: Canvas, cx: Float, cy: Float, radius: Float, color: Int, sheenAlpha: Int = 0) {
        // Flush, seamless glowing bead
        beadFillPaint.color = lightenColor(color, 0.08f)
        canvas.drawCircle(cx, cy, radius * 0.98f, beadFillPaint)

        // Soft glossy sheen
        beadShinePaint.alpha = 140
        canvas.drawCircle(cx - radius * 0.28f, cy - radius * 0.28f, radius * 0.26f, beadShinePaint)

        // Tiny crisp sparkle glint bottom-right (just like screenshot 3)
        beadShinePaint.alpha = 220
        canvas.drawCircle(cx + radius * 0.32f, cy + radius * 0.32f, radius * 0.14f, beadShinePaint)

        if (sheenAlpha > 0) {
            beadShinePaint.alpha = sheenAlpha
            canvas.drawCircle(cx, cy, radius * 0.96f, beadShinePaint)
        }
    }

    private fun drawUnifiedTray(canvas: Canvas, eng: BeadSortEngine) {
        val rect = trayRect
        val corner = dp(12f)
        val shY = dp(3f)

        // Crisp solid hard offset shadow (0dp 3dp 0dp #231E1A)
        shadowPaint.color = inkColor
        canvas.drawRoundRect(rect.left, rect.top + shY, rect.right, rect.bottom + shY, corner, corner, shadowPaint)

        fillPaint.color = ivoryColor
        canvas.drawRoundRect(rect, corner, corner, fillPaint)

        // Subtle center vertical seam uniting the two 3x3 halves into one seamless 6x3 tray
        beadStrokePaint.color = oatSandColor
        beadStrokePaint.strokeWidth = dp(1.4f)
        canvas.drawLine(rect.centerX(), rect.top + dp(8f), rect.centerX(), rect.bottom - dp(8f), beadStrokePaint)

        val padH = rect.width() * 0.04f
        val innerCell = (rect.width() - padH * 2f) / BeadTray.COLS.toFloat()
        val slotR = (innerCell * 0.38f).coerceAtMost((rect.height() * 0.84f / BeadTray.ROWS.toFloat()) * 0.40f)

        for (slot in 0 until BeadTray.CAPACITY) {
            val (cx, cy) = traySlotCenter(slot)
            beadFillPaint.color = oatSandColor
            canvas.drawCircle(cx, cy, slotR, beadFillPaint)

            beadStrokePaint.color = Color.parseColor("#C9BFA9")
            beadStrokePaint.strokeWidth = dp(1f)
            canvas.drawCircle(cx, cy, slotR, beadStrokePaint)

            val beadColor = eng.tray.colorAt(slot)
            if (beadColor != null && slot !in hiddenTraySlots) {
                if (eng.selectedTrayColor == beadColor) {
                    drawSelectedBead(canvas, cx, cy, slotR * 1.07f, beadColor)
                } else {
                    drawWrongBead(canvas, cx, cy, slotR * 1.02f, beadColor)
                }
            }
        }

        val canAcceptLifted = eng.selectedBoardCells.isNotEmpty() && !eng.tray.isFull
        if (canAcceptLifted) {
            highlightPaint.color = terracottaColor
            highlightPaint.strokeWidth = dp(3f)
            canvas.drawRoundRect(rect, corner, corner, highlightPaint)
        }

        strokePaint.color = inkColor
        strokePaint.strokeWidth = dp(2f)
        canvas.drawRoundRect(rect, corner, corner, strokePaint)
    }

    private fun drawFlyingBeads(canvas: Canvas) {
        if (activeFlights.isEmpty()) return
        val now = System.currentTimeMillis()
        for (fb in activeFlights) {
            if (fb.landed) continue
            val elapsed = (now - fb.startTimeMs).toFloat()
            if (elapsed < 0f) {
                // Waiting for its stagger delay: draw at start pos
                drawWrongBead(canvas, fb.startX, fb.startY, fb.radius, fb.color)
                continue
            }
            val t = (elapsed / fb.durationMs.toFloat()).coerceIn(0f, 1f)
            val arc = sin(t * Math.PI.toFloat()) * dp(32f)
            val cx = fb.startX + (fb.endX - fb.startX) * t
            val cy = fb.startY + (fb.endY - fb.startY) * t - arc
            val scale = 1f + sin(t * Math.PI.toFloat()) * 0.25f

            drawWrongBead(canvas, cx, cy, fb.radius * scale, fb.color)
        }
    }

    private fun drawSparkles(canvas: Canvas) {
        val iterator = sparkleEffects.iterator()
        while (iterator.hasNext()) {
            val effect = iterator.next()
            for (p in effect.particles) {
                sparklePaint.color = p.color
                sparklePaint.alpha = (p.alpha * 255).toInt().coerceIn(0, 255)

                canvas.save()
                canvas.translate(p.x, p.y)
                canvas.rotate(p.rotation)
                val s = p.baseSize * (1f - effect.progress * 0.3f)

                val path = Path().apply {
                    moveTo(0f, -s)
                    quadTo(s * 0.18f, -s * 0.18f, s, 0f)
                    quadTo(s * 0.18f, s * 0.18f, 0f, s)
                    quadTo(-s * 0.18f, s * 0.18f, -s, 0f)
                    quadTo(-s * 0.18f, -s * 0.18f, 0f, -s)
                    close()
                }
                canvas.drawPath(path, sparklePaint)
                canvas.restore()
            }
        }
    }

    private var downX = 0f
    private var downY = 0f

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (isAnimating) return true
        val eng = engine ?: return false

        // Always feed multi-touch pinch-to-zoom detector
        scaleGestureDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = event.x
                downY = event.y
                lastTouchX = event.x
                lastTouchY = event.y
                isPanning = false
                wasPinching = false
                touchStartedInTray = !eng.isShowcaseMode && trayRect.contains(event.x, event.y)
                return true
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                wasPinching = true
                isPanning = false
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (!scaleGestureDetector.isInProgress &&
                    !wasPinching &&
                    !touchStartedInTray &&
                    zoomScale > 1.02f &&
                    event.pointerCount == 1
                ) {
                    val totalDx = abs(event.x - downX)
                    val totalDy = abs(event.y - downY)
                    if (!isPanning && (totalDx > touchSlop || totalDy > touchSlop)) {
                        isPanning = true
                    }
                    if (isPanning) {
                        panX += event.x - lastTouchX
                        panY += event.y - lastTouchY
                        clampPan()
                        invalidate()
                    }
                }
                lastTouchX = event.x
                lastTouchY = event.y
                return true
            }
            MotionEvent.ACTION_UP -> {
                val dx = abs(event.x - downX)
                val dy = abs(event.y - downY)
                if (!isPanning && !wasPinching && !eng.isShowcaseMode && dx < dp(16f) && dy < dp(16f)) {
                    handleTap(event.x, event.y, eng)
                }
                isPanning = false
                wasPinching = false
                touchStartedInTray = false
                return true
            }
            MotionEvent.ACTION_CANCEL -> {
                isPanning = false
                wasPinching = false
                touchStartedInTray = false
                return true
            }
        }
        return true
    }

    private fun handleTap(x: Float, y: Float, eng: BeadSortEngine) {
        if (trayRect.contains(x, y)) {
            val slot = hitTestTraySlot(x, y)
            processMoveResult(eng.onTraySlotTapped(slot), eng)
            return
        }

        if (cellSize > 0f && boardViewportRect.contains(x, y)) {
            val (bx, by) = screenToBoard(x, y)
            val col = floor((bx - boardLeft) / cellSize).toInt()
            val row = floor((by - boardTop) / cellSize).toInt()
            if (row in 0 until eng.stage.gridHeight && col in 0 until eng.stage.gridWidth) {
                if (eng.getCellAt(row, col) != null) {
                    processMoveResult(eng.onCellTapped(row, col), eng)
                }
            }
        }
    }

    private fun processMoveResult(result: BeadMoveResult, eng: BeadSortEngine) {
        when (result) {
            is BeadMoveResult.BoardToTray -> {
                val now = System.currentTimeMillis()
                result.fromCells.forEachIndexed { idx, (r, c) ->
                    val (bx, by) = cellCenter(r, c)
                    val (sx, sy) = boardToScreen(bx, by)
                    val slotIdx = result.destSlots.getOrElse(idx) { idx }
                    val (ex, ey) = traySlotCenter(slotIdx)
                    hiddenTraySlots.add(slotIdx)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = (cellSize * 0.41f * zoomScale).coerceAtMost(dp(18f)),
                            color = result.color,
                            startTimeMs = now + idx * 24L,
                            durationMs = 220L,
                            isLandingCorrect = false,
                            destTraySlot = slotIdx
                        )
                    )
                }
                startFlightLoop(eng)
                MiniGamesApplication.instance.soundManager.playBeadTray()
                onMoveListener?.invoke()
            }
            is BeadMoveResult.BoardToBoard -> {
                val now = System.currentTimeMillis()
                result.fromCells.forEachIndexed { idx, (fr, fc) ->
                    val (tr, tc) = result.toCells[idx]
                    val (sbx, sby) = cellCenter(fr, fc)
                    val (ebx, eby) = cellCenter(tr, tc)
                    val (sx, sy) = boardToScreen(sbx, sby)
                    val (ex, ey) = boardToScreen(ebx, eby)
                    hiddenBoardCells.add(tr to tc)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = (cellSize * 0.41f * zoomScale).coerceAtMost(dp(20f)),
                            color = result.color,
                            startTimeMs = now + idx * 24L,
                            durationMs = 250L,
                            isLandingCorrect = true,
                            destBoardPos = tr to tc
                        )
                    )
                }
                startFlightLoop(eng, result.color)
                onMoveListener?.invoke()
            }
            is BeadMoveResult.TrayToBoard -> {
                val now = System.currentTimeMillis()
                result.toCells.forEachIndexed { idx, (tr, tc) ->
                    val slotIdx = result.fromSlots.getOrElse(idx) { 0 }
                    val (sx, sy) = traySlotCenter(slotIdx)
                    val (ebx, eby) = cellCenter(tr, tc)
                    val (ex, ey) = boardToScreen(ebx, eby)
                    hiddenBoardCells.add(tr to tc)
                    activeFlights.add(
                        FlyingBead(
                            startX = sx,
                            startY = sy,
                            endX = ex,
                            endY = ey,
                            radius = (cellSize * 0.41f * zoomScale).coerceAtMost(dp(20f)),
                            color = result.color,
                            startTimeMs = now + idx * 24L,
                            durationMs = 240L,
                            isLandingCorrect = true,
                            destBoardPos = tr to tc
                        )
                    )
                }
                startFlightLoop(eng, result.color)
                onMoveListener?.invoke()
            }
            BeadMoveResult.SelectionChanged -> {
                if (eng.selectedBoardCells.isNotEmpty() || eng.selectedTrayColor != 0) {
                    MiniGamesApplication.instance.soundManager.playBeadSelect()
                }
                invalidate()
            }
            BeadMoveResult.Invalid -> invalidate()
        }
    }

    private fun startFlightLoop(eng: BeadSortEngine, landedTargetColor: Int? = null) {
        flightAnimator?.cancel()
        val maxEndTime = activeFlights.maxOfOrNull { it.startTimeMs + it.durationMs } ?: System.currentTimeMillis()
        val totalDur = (maxEndTime - System.currentTimeMillis() + 30L).coerceAtLeast(150L)

        var landedSoundStep = 0
        var lastLandSoundMs = 0L

        flightAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = totalDur
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                val now = System.currentTimeMillis()
                for (fb in activeFlights) {
                    if (!fb.landed && now >= fb.startTimeMs + fb.durationMs) {
                        fb.landed = true
                        fb.destBoardPos?.let { hiddenBoardCells.remove(it) }
                        fb.destTraySlot?.let { hiddenTraySlots.remove(it) }
                        if (fb.isLandingCorrect) {
                            triggerSparkle(fb.endX, fb.endY, fb.color)
                            if (now - lastLandSoundMs >= 36L) {
                                MiniGamesApplication.instance.soundManager.playBeadPlace(landedSoundStep++)
                                lastLandSoundMs = now
                            }
                        }
                    }
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    for (fb in activeFlights) {
                        if (!fb.landed) {
                            fb.landed = true
                            fb.destBoardPos?.let { hiddenBoardCells.remove(it) }
                            fb.destTraySlot?.let { hiddenTraySlots.remove(it) }
                            if (fb.isLandingCorrect) {
                                triggerSparkle(fb.endX, fb.endY, fb.color)
                                if (landedSoundStep == 0) {
                                    MiniGamesApplication.instance.soundManager.playBeadPlace(landedSoundStep++)
                                }
                            }
                        }
                    }
                    activeFlights.clear()
                    hiddenBoardCells.clear()
                    hiddenTraySlots.clear()
                    invalidate()

                    if (eng.isWon) {
                        playVictoryCleanWave(eng)
                    } else {
                        if (landedTargetColor != null && eng.isColorCompleted(landedTargetColor)) {
                            playColorCompleteAnimation(eng, landedTargetColor)
                        }
                        if (!eng.hasAnyValidMove()) {
                            onDeadlockListener?.invoke()
                        }
                    }
                }
            })
            start()
        }
    }

    private fun playColorCompleteAnimation(eng: BeadSortEngine, color: Int) {
        colorCelebrateAnimator?.cancel()
        MiniGamesApplication.instance.soundManager.playColorComplete()
        celebratingColor = color
        colorCelebrateProgress = 0f

        val colorCells = eng.cells.filter { it.targetColor == color }
        val step = (colorCells.size / 8).coerceAtLeast(1)
        colorCells.filterIndexed { i, _ -> i % step == 0 }.take(8).forEachIndexed { idx, c ->
            postDelayed({
                if (isAttachedToWindow) {
                    val (bx, by) = cellCenter(c.row, c.col)
                    val (cx, cy) = boardToScreen(bx, by)
                    triggerSparkle(cx, cy, color)
                }
            }, idx * 40L)
        }

        colorCelebrateAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 680L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                colorCelebrateProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    celebratingColor = 0
                    colorCelebrateProgress = 0f
                    invalidate()
                }
            })
            start()
        }
    }

    private fun playVictoryCleanWave(eng: BeadSortEngine) {
        victoryCleanAnimator?.cancel()
        colorCelebrateAnimator?.cancel()
        MiniGamesApplication.instance.soundManager.playStageClean()
        celebratingColor = 0
        victoryAnimating = true
        victoryCleanProgress = 0f

        val maxDiag = (eng.stage.gridWidth + eng.stage.gridHeight - 2).coerceAtLeast(1).toFloat()
        val sampleCells = eng.cells.filterIndexed { i, _ -> i % 6 == 0 }.take(26)
        for (c in sampleCells) {
            val delay = (((c.row + c.col) / maxDiag) * 750L).toLong().coerceAtLeast(0L)
            postDelayed({
                if (isAttachedToWindow) {
                    val (bx, by) = cellCenter(c.row, c.col)
                    val (cx, cy) = boardToScreen(bx, by)
                    triggerSparkle(cx, cy, c.targetColor)
                }
            }, delay)
        }

        victoryCleanAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 1100L
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                victoryCleanProgress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    victoryAnimating = false
                    victoryCleanProgress = 0f
                    invalidate()
                    if (isAttachedToWindow) {
                        onVictoryListener?.invoke()
                    }
                }
            })
            start()
        }
    }

    fun triggerSparkle(cx: Float, cy: Float, accentColor: Int = BeadColors.GOLD) {
        val rng = java.util.Random()
        val particles = mutableListOf<SparkleParticle>()
        val colors = intArrayOf(
            terracottaColor,
            warmOchreColor,
            ivoryColor,
            accentColor
        )

        for (i in 0 until 8) {
            val angle = rng.nextFloat() * 2f * Math.PI.toFloat()
            val speed = dp(35f + rng.nextFloat() * 55f)
            val vx = cos(angle) * speed
            val vy = sin(angle) * speed
            val color = colors[rng.nextInt(colors.size)]
            val size = dp(3.5f + rng.nextFloat() * 4f)
            val rot = rng.nextFloat() * 360f
            val rotSpeed = -180f + rng.nextFloat() * 360f
            particles.add(SparkleParticle(cx, cy, vx, vy, color, size, 1f, rot, rotSpeed))
        }

        val effect = SparkleEffect(cx, cy, particles)
        sparkleEffects.add(effect)

        ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 420
            addUpdateListener { va ->
                val f = va.animatedValue as Float
                effect.progress = f
                val dt = 0.016f
                for (p in effect.particles) {
                    p.x += p.vx * dt
                    p.y += p.vy * dt
                    p.rotation += p.rotSpeed * dt
                    p.alpha = (1f - f).coerceIn(0f, 1f)
                }
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    sparkleEffects.remove(effect)
                    invalidate()
                }
            })
            start()
        }
    }

    private fun shadeColor(color: Int, factor: Float): Int {
        val r = (Color.red(color) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    private fun lightenColor(color: Int, amount: Float): Int {
        val r = (Color.red(color) + (255 - Color.red(color)) * amount).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * amount).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * amount).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }
}
