package com.ryan.minigames.game.game24

import android.content.Context
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.view.MotionEvent
import androidx.core.graphics.ColorUtils
import com.ryan.minigames.MiniGamesApplication
import com.ryan.minigames.audio.HasCustomTouchSound
import com.ryan.minigames.ui.common.ArcadeBoard
import com.ryan.minigames.ui.common.ArcadeResult
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.sin

internal class Game24Board(context: Context, private val game: Game24) : ArcadeBoard(context), HasCustomTouchSound {
    override val boardRatio = 0.76f // Virtual canvas: 1000 x 1315.8
    override val result get() = if (!game.isShowcaseMode && game.won) ArcadeResult.WON else ArcadeResult.PLAYING
    override val resultDelay = 1.05f

    private val sound by lazy { (context.applicationContext as MiniGamesApplication).soundManager }

    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val dashEffect = DashPathEffect(floatArrayOf(18f, 14f), 0f)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }

    // Layout geometry in virtual 1000 x 1316 space
    private val eqPanel = RectF(24f, 22f, 976f, 606f)
    private val numSlotRects = arrayOf(
        RectF(104f, 114f, 264f, 266f),   // N0
        RectF(498f, 114f, 658f, 266f),   // N1
        RectF(104f, 304f, 264f, 456f),   // N2
        RectF(498f, 304f, 658f, 456f)    // N3
    )
    private val opSlotRects = arrayOf(
        RectF(314f, 126f, 440f, 254f),   // Op0
        RectF(716f, 126f, 842f, 254f),   // Op1
        RectF(314f, 316f, 440f, 444f)    // Op2
    )
    private val target24Rect = RectF(716f, 304f, 940f, 456f)

    // Bracket pattern selector controls inside bottom of eqPanel
    private val bracketPrevRect = RectF(54f, 492f, 144f, 578f)
    private val bracketPillRect = RectF(158f, 492f, 738f, 578f)
    private val bracketNextRect = RectF(752f, 492f, 842f, 578f)
    private val bracketClearRect = RectF(856f, 492f, 946f, 578f)

    private val numDeckPanel = RectF(24f, 634f, 976f, 946f)
    private val numTrayRects = Array(4) { i ->
        val left = 68f + i * 222f
        RectF(left, 716f, left + 196f, 912f)
    }

    private val opDeckPanel = RectF(24f, 974f, 976f, 1290f)
    private val opTrayRects = Array(4) { i ->
        val left = 84f + i * 216f
        RectF(left, 1058f, left + 184f, 1240f)
    }

    private enum class DragKind { NUMBER, OPERATOR }

    private data class DragState(
        val kind: DragKind,
        val cardIdx: Int,        // 0..3 for NUMBER, Operation.ordinal for OPERATOR
        val fromSlot: Int,       // -1 if from deck, 0..3 or 0..2 if from equation slot
        val startX: Float,
        val startY: Float,
        var x: Float,
        var y: Float,
        var vx: Float = 0f,
        var hoveredSlot: Int = -1,
        var moved: Boolean = false,
        val startedAt: Float
    )

    private data class ReturnAnim(
        val kind: DragKind,
        val label: String,
        val startX: Float,
        val startY: Float,
        val endX: Float,
        val endY: Float,
        val width: Float,
        val height: Float,
        val startedAt: Float,
        val duration: Float = 0.18f
    )

    private var drag: DragState? = null
    private var returnAnim: ReturnAnim? = null

    private val numPopAt = FloatArray(4) { -10f }
    private val opPopAt = FloatArray(3) { -10f }
    private var bracketPopAt = -10f
    private var wrongAnimAt = -10f
    private var lastWrongMessage: String? = null

    // Colors: Warm Gold/Amber for Numbers, Vivid Teal/Cyan for Operators, Lavender-Purple for Brackets
    private val ink = 0xFF1E263B.toInt()
    private val panelBg = 0xFF2B3A57.toInt()
    private val panelInner = 0xFF344668.toInt()

    private val numCardFill = 0xFFFFDF85.toInt()
    private val numCardHighlight = 0xFFFFF4CC.toInt()
    private val numSlotBg = 0xFF423D36.toInt()
    private val numSlotBorder = 0xFFF2C14E.toInt()

    private val opCardFill = 0xFF63D4C8.toInt()
    private val opCardHighlight = 0xFFB3F4EC.toInt()
    private val opSlotBg = 0xFF25454B.toInt()
    private val opSlotBorder = 0xFF53C9BC.toInt()

    private val bracketAccent = 0xFFD2A8FF.toInt()
    private val bracketBtnBg = 0xFF473C6A.toInt()
    private val clearActiveBg = 0xFFE85D56.toInt()

    private val targetBg = 0xFF24B47E.toInt()
    private val targetGlow = 0xFF7BF2B8.toInt()
    private val wrongColor = 0xFFFF6358.toInt()

    init {
        contentDescription = "Papan Game 24. Seret kartu angka dan kartu operator ke slot persamaan, atur pola kurung jika perlu, agar hasilnya 24."
    }

    val status: String
        get() {
            if (game.won) return "${game.expressionString} = 24"
            lastWrongMessage?.let { return it }
            val filledNums = (0 until 4).count { game.numberCardInSlot(it) != null }
            val filledOps = (0 until 3).count { game.opInSlot(it) != null }
            return when {
                filledNums == 0 && filledOps == 0 -> "Seret kartu angka & kalibataku ke kotak atas"
                filledNums < 4 -> "Angka $filledNums/4 • Operator $filledOps/3"
                filledOps < 3 -> "Lengkapi kartu operator ($filledOps/3)"
                else -> "${game.expressionString} = ?"
            }
        }

    override fun advance(dt: Float) {
        val anim = returnAnim
        if (anim != null && elapsed - anim.startedAt >= anim.duration) {
            returnAnim = null
        }
        val d = drag
        if (d != null) {
            d.vx *= 0.82f
        }
    }

    fun restart() {
        if (!acceptsInput) return
        game.restart()
        drag = null
        returnAnim = null
        lastWrongMessage = null
        wrongAnimAt = -10f
        bracketPopAt = elapsed
        sound.playG24Pickup(isOperator = false)
        onProgress?.invoke()
        invalidate()
    }

    private fun toVirtual(event: MotionEvent): Pair<Float, Float> {
        val vx = (event.x - arena.left) / arena.width().coerceAtLeast(1f) * 1000f
        val vy = (event.y - arena.top) / arena.height().coerceAtLeast(1f) * (1000f / boardRatio)
        return vx to vy
    }

    private fun findHoveredSlot(kind: DragKind, x: Float, y: Float): Int {
        val slots = if (kind == DragKind.NUMBER) numSlotRects else opSlotRects
        var best = -1
        var bestDist = 138f
        for (i in slots.indices) {
            val r = slots[i]
            val padded = RectF(r.left - 24f, r.top - 24f, r.right + 24f, r.bottom + 24f)
            if (padded.contains(x, y)) {
                val dist = hypot(x - r.centerX(), y - r.centerY())
                if (dist < bestDist) {
                    bestDist = dist
                    best = i
                }
            }
        }
        return best
    }

    private fun hitsWrongTypeSlot(kind: DragKind, x: Float, y: Float): Boolean {
        val opposite = if (kind == DragKind.NUMBER) opSlotRects else numSlotRects
        return opposite.any { r ->
            x in (r.left - 12f)..(r.right + 12f) && y in (r.top - 12f)..(r.bottom + 12f)
        }
    }

    private fun onBracketChanged() {
        bracketPopAt = elapsed
        lastWrongMessage = null
        if (game.isEquationComplete) {
            evaluateCompletion()
        } else {
            sound.playG24Place(isOperator = true)
        }
        onProgress?.invoke()
        invalidate()
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!acceptsInput || game.isShowcaseMode) return false
        val (vx, vy) = toVirtual(event)
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                returnAnim = null

                // 0. Check Bracket Pattern Bar buttons
                if (bracketPrevRect.contains(vx, vy)) {
                    game.cycleBracketPattern(-1)
                    onBracketChanged()
                    return true
                }
                if (bracketNextRect.contains(vx, vy) || bracketPillRect.contains(vx, vy)) {
                    game.cycleBracketPattern(1)
                    onBracketChanged()
                    return true
                }
                if (bracketClearRect.contains(vx, vy)) {
                    if (game.clearBrackets()) {
                        onBracketChanged()
                    }
                    return true
                }

                // 1. Check occupied Number Slots
                for (slot in 0 until 4) {
                    val cardIdx = game.numberCardInSlot(slot) ?: continue
                    if (numSlotRects[slot].contains(vx, vy)) {
                        drag = DragState(DragKind.NUMBER, cardIdx, slot, vx, vy, vx, vy, startedAt = elapsed)
                        sound.playG24Pickup(isOperator = false)
                        invalidate()
                        return true
                    }
                }
                // 2. Check occupied Operator Slots
                for (slot in 0 until 3) {
                    val op = game.opInSlot(slot) ?: continue
                    if (opSlotRects[slot].contains(vx, vy)) {
                        drag = DragState(DragKind.OPERATOR, op.ordinal, slot, vx, vy, vx, vy, startedAt = elapsed)
                        sound.playG24Pickup(isOperator = true)
                        invalidate()
                        return true
                    }
                }
                // 3. Check available Number Cards in Deck
                for (cardIdx in 0 until 4) {
                    if (game.isCardPlaced(cardIdx)) continue
                    if (numTrayRects[cardIdx].contains(vx, vy)) {
                        drag = DragState(DragKind.NUMBER, cardIdx, -1, vx, vy, vx, vy, startedAt = elapsed)
                        sound.playG24Pickup(isOperator = false)
                        invalidate()
                        return true
                    }
                }
                // 4. Check Operator Cards in Kalibataku Deck
                for (opIdx in Operation.entries.indices) {
                    if (opTrayRects[opIdx].contains(vx, vy)) {
                        drag = DragState(DragKind.OPERATOR, opIdx, -1, vx, vy, vx, vy, startedAt = elapsed)
                        sound.playG24Pickup(isOperator = true)
                        invalidate()
                        return true
                    }
                }
                return false
            }

            MotionEvent.ACTION_MOVE -> {
                val d = drag ?: return false
                val dx = vx - d.x
                d.vx = d.vx * 0.5f + dx * 0.5f
                d.x = vx
                d.y = vy
                if (hypot(vx - d.startX, vy - d.startY) > 16f) d.moved = true
                d.hoveredSlot = findHoveredSlot(d.kind, vx, vy)
                invalidate()
                return true
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val d = drag ?: return false
                drag = null
                handleDrop(d)
                invalidate()
                return true
            }
        }
        return false
    }

    private fun handleDrop(d: DragState) {
        val target = findHoveredSlot(d.kind, d.x, d.y)
        if (target >= 0) {
            val changed = if (d.kind == DragKind.NUMBER) {
                game.placeNumber(d.cardIdx, target)
            } else {
                game.placeOperator(Operation.entries[d.cardIdx], target, d.fromSlot)
            }
            if (changed) {
                if (d.kind == DragKind.NUMBER) {
                    numPopAt[target] = elapsed
                    if (d.fromSlot >= 0 && game.numberCardInSlot(d.fromSlot) != null) {
                        numPopAt[d.fromSlot] = elapsed
                    }
                } else {
                    opPopAt[target] = elapsed
                    if (d.fromSlot >= 0 && game.opInSlot(d.fromSlot) != null) {
                        opPopAt[d.fromSlot] = elapsed
                    }
                }
                lastWrongMessage = null
                sound.playG24Place(isOperator = d.kind == DragKind.OPERATOR)
                evaluateCompletion()
                onProgress?.invoke()
            } else {
                if (d.kind == DragKind.NUMBER) numPopAt[target] = elapsed else opPopAt[target] = elapsed
                sound.playG24Place(isOperator = d.kind == DragKind.OPERATOR)
            }
            return
        }

        val wrongType = hitsWrongTypeSlot(d.kind, d.x, d.y)
        if (d.fromSlot >= 0 && !wrongType) {
            val removed = if (d.kind == DragKind.NUMBER) {
                game.removeNumberFromSlot(d.fromSlot)
            } else {
                game.removeOperatorFromSlot(d.fromSlot)
            }
            if (removed) {
                lastWrongMessage = null
                val dest = if (d.kind == DragKind.NUMBER) numTrayRects[d.cardIdx] else opTrayRects[d.cardIdx]
                val label = if (d.kind == DragKind.NUMBER) game.numbers[d.cardIdx].toString() else Operation.entries[d.cardIdx].symbol
                returnAnim = ReturnAnim(d.kind, label, d.x, d.y, dest.centerX(), dest.centerY(), dest.width(), dest.height(), elapsed)
                sound.playG24Place(isOperator = d.kind == DragKind.OPERATOR)
                onProgress?.invoke()
            }
        } else {
            val origin = when {
                d.kind == DragKind.NUMBER && d.fromSlot >= 0 -> numSlotRects[d.fromSlot]
                d.kind == DragKind.NUMBER -> numTrayRects[d.cardIdx]
                d.fromSlot >= 0 -> opSlotRects[d.fromSlot]
                else -> opTrayRects[d.cardIdx]
            }
            val label = if (d.kind == DragKind.NUMBER) game.numbers[d.cardIdx].toString() else Operation.entries[d.cardIdx].symbol
            returnAnim = ReturnAnim(d.kind, label, d.x, d.y, origin.centerX(), origin.centerY(), origin.width(), origin.height(), elapsed)
        }
    }

    private fun evaluateCompletion() {
        if (!game.isEquationComplete) return
        if (game.won) {
            lastWrongMessage = null
            sound.playG24Win()
            burst(target24Rect.centerX(), target24Rect.centerY(), 0xFFFFDC80.toInt(), 24)
            burst(eqPanel.centerX(), eqPanel.centerY(), targetGlow, 18)
        } else {
            wrongAnimAt = elapsed
            val res = game.evaluatedResult
            lastWrongMessage = if (res == null) {
                "Tidak bisa dibagi 0 • ubah kartu/kurung"
            } else {
                "Hasil $res \u2260 24 • geser kartu / ganti kurung"
            }
            sound.playG24Wrong()
        }
    }

    override fun drawArena(canvas: Canvas) {
        val virtualHeight = 1000f / boardRatio
        val wrongElapsed = elapsed - wrongAnimAt
        val wrongActive = wrongElapsed in 0f..0.48f
        val shakeX = if (wrongActive) sin(wrongElapsed * 48f) * exp(-wrongElapsed * 5.8f) * 18f else 0f
        val wrongGlow = if (wrongActive) (1f - wrongElapsed / 0.48f).coerceIn(0f, 1f) else 0f

        // Outer frame
        rect(canvas, 0f, 0f, 1000f, virtualHeight, 36f, ink)
        rect(canvas, 9f, 9f, 991f, virtualHeight - 9f, 29f, panelBg)

        // 1. Equation Panel (with shake on wrong)
        canvas.save()
        canvas.translate(shakeX, 0f)
        drawEquationPanel(canvas, wrongGlow)
        canvas.restore()

        // 2. Number Cards Deck
        drawNumberDeck(canvas)

        // 3. Operator (Kalibataku) Cards Deck
        drawOperatorDeck(canvas)

        // 4. Returning Card Animation
        returnAnim?.let { anim ->
            val t = ((elapsed - anim.startedAt) / anim.duration).coerceIn(0f, 1f)
            val ease = 1f - (1f - t) * (1f - t)
            val cx = anim.startX + (anim.endX - anim.startX) * ease
            val cy = anim.startY + (anim.endY - anim.startY) * ease
            val r = RectF(cx - anim.width / 2f, cy - anim.height / 2f, cx + anim.width / 2f, cy + anim.height / 2f)
            drawCard(canvas, r, anim.label, isOperator = anim.kind == DragKind.OPERATOR, elevated = false)
        }

        // 5. Floating Dragged Card on top
        drag?.let { d ->
            val isOp = d.kind == DragKind.OPERATOR
            val w = if (isOp) 186f else 198f
            val h = if (isOp) 180f else 192f
            val liftProgress = ((elapsed - d.startedAt) / 0.10f).coerceIn(0f, 1f)
            val scale = 1f + 0.11f * liftProgress
            val tilt = (d.vx * 0.18f).coerceIn(-8f, 8f)
            val r = RectF(d.x - w / 2f, d.y - h / 2f - 14f * liftProgress, d.x + w / 2f, d.y + h / 2f - 14f * liftProgress)
            val label = if (isOp) Operation.entries[d.cardIdx].symbol else game.numbers[d.cardIdx].toString()
            canvas.save()
            canvas.rotate(tilt, d.x, d.y)
            canvas.scale(scale, scale, d.x, d.y)
            drawCard(canvas, r, label, isOperator = isOp, elevated = true)
            canvas.restore()
        }
    }

    private fun drawEquationPanel(canvas: Canvas, wrongGlow: Float) {
        val borderColor = if (wrongGlow > 0f) ColorUtils.blendARGB(ink, wrongColor, wrongGlow * 0.85f) else ink
        val bgColor = if (wrongGlow > 0f) ColorUtils.blendARGB(panelInner, 0xFF56323D.toInt(), wrongGlow * 0.55f) else panelInner
        rect(canvas, eqPanel.left, eqPanel.top, eqPanel.right, eqPanel.bottom, 30f, borderColor)
        rect(canvas, eqPanel.left + 7f, eqPanel.top + 7f, eqPanel.right - 7f, eqPanel.bottom - 7f, 24f, bgColor)

        // Header label inside equation panel
        val headerText = when {
            game.isShowcaseMode -> "SELESAI ✓ • ${game.expressionString} = 24"
            game.won -> "BENAR! HASIL = 24"
            lastWrongMessage != null -> lastWrongMessage!!.uppercase()
            else -> "SUSUN PERSAMAAN (= 24)"
        }
        val headerColor = when {
            game.won -> targetGlow
            wrongGlow > 0f || lastWrongMessage != null -> 0xFFFFB2AC.toInt()
            else -> 0xFFD9E3F5.toInt()
        }
        drawTextCentered(canvas, headerText, eqPanel.centerX(), eqPanel.top + 54f, 27f, headerColor)

        // Subtle continuation indicator from end of Row 1 to Row 2
        drawTextCentered(canvas, "\u21B3", 896f, 206f, 44f, 0x77D9E3F5)

        val currentDrag = drag

        // Draw 4 Number Slots
        for (slot in 0 until 4) {
            val r = numSlotRects[slot]
            val isHighlighted = currentDrag?.kind == DragKind.NUMBER
            val isHovered = isHighlighted && currentDrag?.hoveredSlot == slot
            val cardIdx = game.numberCardInSlot(slot)
            val hiddenByDrag = currentDrag?.kind == DragKind.NUMBER && currentDrag.fromSlot == slot

            drawSlotFrame(canvas, r, isOperator = false, highlighted = isHighlighted, hovered = isHovered, hint = "?")

            if (cardIdx != null && !hiddenByDrag) {
                val pop = popScale(numPopAt[slot])
                val winBounce = winWaveScale(slot * 0.08f)
                val scale = pop * winBounce
                canvas.save()
                canvas.scale(scale, scale, r.centerX(), r.centerY())
                drawCard(canvas, r, game.numbers[cardIdx].toString(), isOperator = false, elevated = false)
                canvas.restore()
            }
        }

        // Draw 3 Operator Slots
        for (slot in 0 until 3) {
            val r = opSlotRects[slot]
            val isHighlighted = currentDrag?.kind == DragKind.OPERATOR
            val isHovered = isHighlighted && currentDrag?.hoveredSlot == slot
            val op = game.opInSlot(slot)
            val hiddenByDrag = currentDrag?.kind == DragKind.OPERATOR && currentDrag.fromSlot == slot

            drawSlotFrame(canvas, r, isOperator = true, highlighted = isHighlighted, hovered = isHovered, hint = "+ \u00D7")

            if (op != null && !hiddenByDrag) {
                val pop = popScale(opPopAt[slot])
                val winBounce = winWaveScale((slot + 0.5f) * 0.08f)
                val scale = pop * winBounce
                canvas.save()
                canvas.scale(scale, scale, r.centerX(), r.centerY())
                drawCard(canvas, r, op.symbol, isOperator = true, elevated = false)
                canvas.restore()
            }
        }

        // Draw Visual Parentheses attached to the left/right of Number Slots
        drawAttachedParentheses(canvas)

        // Draw Permanent "= 24" Target Card
        drawPermanentTarget24(canvas, wrongGlow)

        // Draw Interactive Bracket Selector Bar
        drawBracketBar(canvas)
    }

    private fun drawAttachedParentheses(canvas: Canvas) {
        val pattern = game.bracketPattern
        if (pattern == BracketPattern.NONE) return
        val bScale = popScale(bracketPopAt)
        val parenColor = if (game.won) targetGlow else bracketAccent

        for (slot in 0 until 4) {
            val r = numSlotRects[slot]
            val opens = pattern.openBefore[slot]
            val closes = pattern.closeAfter[slot]
            if (opens > 0) {
                val text = "(".repeat(opens)
                val x = r.left - (if (opens == 2) 30f else 22f)
                val y = r.centerY() + 26f
                canvas.save()
                canvas.scale(bScale, bScale, x, r.centerY())
                drawTextCentered(canvas, text, x + 3f, y + 4f, if (opens == 2) 64f else 78f, ink)
                drawTextCentered(canvas, text, x, y, if (opens == 2) 64f else 78f, parenColor)
                canvas.restore()
            }
            if (closes > 0) {
                val text = ")".repeat(closes)
                val x = r.right + (if (closes == 2) 30f else 23f)
                val y = r.centerY() + 26f
                canvas.save()
                canvas.scale(bScale, bScale, x, r.centerY())
                drawTextCentered(canvas, text, x + 3f, y + 4f, if (closes == 2) 64f else 78f, ink)
                drawTextCentered(canvas, text, x, y, if (closes == 2) 64f else 78f, parenColor)
                canvas.restore()
            }
        }
    }

    private fun drawBracketBar(canvas: Canvas) {
        val hasBracket = game.bracketPattern != BracketPattern.NONE
        val pillPop = popScale(bracketPopAt)

        // Prev button ◀
        drawMiniButton(canvas, bracketPrevRect, "\u25C0", bracketBtnBg, 0xFFFFFFFF.toInt(), 32f)

        // Center Pattern Pill (tappable)
        canvas.save()
        canvas.scale(1f + (pillPop - 1f) * 0.45f, 1f + (pillPop - 1f) * 0.45f, bracketPillRect.centerX(), bracketPillRect.centerY())
        rect(canvas, bracketPillRect.left + 4f, bracketPillRect.top + 6f, bracketPillRect.right + 4f, bracketPillRect.bottom + 6f, 20f, ink)
        rect(canvas, bracketPillRect.left, bracketPillRect.top, bracketPillRect.right, bracketPillRect.bottom, 20f, ink)
        val pillFill = if (hasBracket) 0xFF53407D.toInt() else 0xFF2B3854.toInt()
        rect(canvas, bracketPillRect.left + 5f, bracketPillRect.top + 5f, bracketPillRect.right - 5f, bracketPillRect.bottom - 5f, 16f, pillFill)
        val pillText = if (hasBracket) "KURUNG: ${game.bracketPattern.label}" else "KURUNG: TANPA KURUNG (TAP)"
        val pillTextColor = if (hasBracket) 0xFFF3E4FF.toInt() else 0xFFB8C7E0.toInt()
        drawTextCentered(canvas, pillText, bracketPillRect.centerX(), bracketPillRect.centerY() + 10f, 27f, pillTextColor)
        canvas.restore()

        // Next button ▶
        drawMiniButton(canvas, bracketNextRect, "\u25B6", bracketBtnBg, 0xFFFFFFFF.toInt(), 32f)

        // Clear brackets button ✕
        val clearFill = if (hasBracket) clearActiveBg else 0xFF2A364F.toInt()
        val clearTextCol = if (hasBracket) 0xFFFFFFFF.toInt() else 0x55B8C7E0
        drawMiniButton(canvas, bracketClearRect, "\u2715", clearFill, clearTextCol, 34f)
    }

    private fun drawMiniButton(canvas: Canvas, r: RectF, label: String, fill: Int, textColor: Int, textSize: Float) {
        rect(canvas, r.left + 4f, r.top + 6f, r.right + 4f, r.bottom + 6f, 20f, ink)
        rect(canvas, r.left, r.top, r.right, r.bottom, 20f, ink)
        rect(canvas, r.left + 5f, r.top + 5f, r.right - 5f, r.bottom - 5f, 16f, fill)
        drawTextCentered(canvas, label, r.centerX(), r.centerY() + textSize * 0.36f, textSize, textColor)
    }

    private fun drawPermanentTarget24(canvas: Canvas, wrongGlow: Float) {
        val r = target24Rect
        val winScale = if (game.won) 1f + 0.08f * sin(minOf(endTime / 0.45f, 1f) * PI.toFloat()) else 1f
        val fill = when {
            game.won -> ColorUtils.blendARGB(targetBg, targetGlow, 0.45f)
            wrongGlow > 0f -> ColorUtils.blendARGB(targetBg, wrongColor, wrongGlow * 0.80f)
            else -> targetBg
        }
        canvas.save()
        canvas.scale(winScale, winScale, r.centerX(), r.centerY())
        rect(canvas, r.left + 6f, r.top + 10f, r.right + 6f, r.bottom + 10f, 24f, ink)
        rect(canvas, r.left, r.top, r.right, r.bottom, 24f, ink)
        rect(canvas, r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f, 19f, fill)
        paint.color = 0x551E263B
        canvas.drawCircle(r.left + 20f, r.top + 20f, 5f, paint)
        canvas.drawCircle(r.right - 20f, r.top + 20f, 5f, paint)
        canvas.drawCircle(r.left + 20f, r.bottom - 20f, 5f, paint)
        canvas.drawCircle(r.right - 20f, r.bottom - 20f, 5f, paint)

        drawTextCentered(canvas, "= 24", r.centerX(), r.centerY() + 24f, 66f, 0xFFFFFFFF.toInt())
        canvas.restore()
    }

    private fun drawNumberDeck(canvas: Canvas) {
        rect(canvas, numDeckPanel.left, numDeckPanel.top, numDeckPanel.right, numDeckPanel.bottom, 28f, ink)
        rect(canvas, numDeckPanel.left + 6f, numDeckPanel.top + 6f, numDeckPanel.right - 6f, numDeckPanel.bottom - 6f, 23f, 0xFF313F5C.toInt())

        paint.color = numCardFill
        canvas.drawCircle(numDeckPanel.left + 44f, numDeckPanel.top + 42f, 11f, paint)
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 27f
        textPaint.color = 0xFFFFEAB0.toInt()
        canvas.drawText("KARTU ANGKA (SERET KE SLOT KUNING)", numDeckPanel.left + 68f, numDeckPanel.top + 51f, textPaint)
        textPaint.textAlign = Paint.Align.CENTER

        val currentDrag = drag
        for (cardIdx in 0 until 4) {
            val r = numTrayRects[cardIdx]
            val placed = game.isCardPlaced(cardIdx)
            val beingDragged = currentDrag?.kind == DragKind.NUMBER && currentDrag.fromSlot == -1 && currentDrag.cardIdx == cardIdx
            drawSlotFrame(canvas, r, isOperator = false, highlighted = false, hovered = false, hint = "")
            if (!placed && !beingDragged) {
                drawCard(canvas, r, game.numbers[cardIdx].toString(), isOperator = false, elevated = false)
            }
        }
    }

    private fun drawOperatorDeck(canvas: Canvas) {
        rect(canvas, opDeckPanel.left, opDeckPanel.top, opDeckPanel.right, opDeckPanel.bottom, 28f, ink)
        rect(canvas, opDeckPanel.left + 6f, opDeckPanel.top + 6f, opDeckPanel.right - 6f, opDeckPanel.bottom - 6f, 23f, 0xFF283E4F.toInt())

        paint.color = opCardFill
        canvas.drawCircle(opDeckPanel.left + 44f, opDeckPanel.top + 42f, 11f, paint)
        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 27f
        textPaint.color = 0xFFAEEFF0.toInt()
        canvas.drawText("KARTU KALIBATAKU (SERET KE SLOT BIRU)", opDeckPanel.left + 68f, opDeckPanel.top + 51f, textPaint)
        textPaint.textAlign = Paint.Align.CENTER

        val currentDrag = drag
        for (opIdx in Operation.entries.indices) {
            val r = opTrayRects[opIdx]
            val op = Operation.entries[opIdx]
            val isSource = currentDrag?.kind == DragKind.OPERATOR && currentDrag.fromSlot == -1 && currentDrag.cardIdx == opIdx
            drawCard(canvas, r, op.symbol, isOperator = true, elevated = false, dimmed = isSource)
        }
    }

    private fun drawSlotFrame(
        canvas: Canvas,
        r: RectF,
        isOperator: Boolean,
        highlighted: Boolean,
        hovered: Boolean,
        hint: String
    ) {
        val baseBg = if (isOperator) opSlotBg else numSlotBg
        val borderCol = if (isOperator) opSlotBorder else numSlotBorder
        val pulse = if (highlighted) 0.5f + 0.5f * sin(elapsed * 7.5f) else 0f
        val bg = when {
            hovered -> ColorUtils.blendARGB(baseBg, borderCol, 0.35f)
            highlighted -> ColorUtils.blendARGB(baseBg, borderCol, 0.14f + 0.10f * pulse)
            else -> baseBg
        }

        val scale = if (hovered) 1.06f else 1f
        canvas.save()
        canvas.scale(scale, scale, r.centerX(), r.centerY())

        rect(canvas, r.left, r.top, r.right, r.bottom, 24f, bg)

        strokePaint.color = if (hovered) 0xFFFFFFFF.toInt() else ColorUtils.setAlphaComponent(borderCol, if (highlighted) 245 else 160)
        strokePaint.strokeWidth = if (hovered) 7f else if (highlighted) 6f else 4.5f
        strokePaint.pathEffect = if (hovered) null else dashEffect
        canvas.drawRoundRect(r.left + 3f, r.top + 3f, r.right - 3f, r.bottom - 3f, 22f, 22f, strokePaint)
        strokePaint.pathEffect = null

        if (hint.isNotEmpty()) {
            val hintColor = ColorUtils.setAlphaComponent(borderCol, if (highlighted) 190 else 105)
            drawTextCentered(canvas, hint, r.centerX(), r.centerY() + 14f, if (isOperator) 32f else 44f, hintColor)
        }
        canvas.restore()
    }

    private fun drawCard(
        canvas: Canvas,
        r: RectF,
        label: String,
        isOperator: Boolean,
        elevated: Boolean,
        dimmed: Boolean = false
    ) {
        val baseFill = if (isOperator) opCardFill else numCardFill
        val topHighlight = if (isOperator) opCardHighlight else numCardHighlight
        val fill = if (dimmed) ColorUtils.blendARGB(baseFill, 0xFF283E4F.toInt(), 0.45f) else baseFill

        val shadowDx = if (elevated) 10f else 5f
        val shadowDy = if (elevated) 16f else 9f
        val shadowColor = if (elevated) 0x770D1322 else ink
        rect(canvas, r.left + shadowDx, r.top + shadowDy, r.right + shadowDx, r.bottom + shadowDy, 24f, shadowColor)

        rect(canvas, r.left, r.top, r.right, r.bottom, 24f, ink)
        rect(canvas, r.left + 6f, r.top + 6f, r.right - 6f, r.bottom - 6f, 19f, fill)

        if (!dimmed) {
            rect(canvas, r.left + 16f, r.top + 13f, r.right - 16f, r.top + 28f, 8f, ColorUtils.setAlphaComponent(topHighlight, 185))
        }

        val textSize = when {
            isOperator -> 74f
            label.length >= 2 -> 64f
            else -> 74f
        }
        val textColor = if (dimmed) ColorUtils.setAlphaComponent(ink, 140) else ink
        drawTextCentered(canvas, label, r.centerX(), r.centerY() + textSize * 0.34f, textSize, textColor)
    }

    private fun drawTextCentered(canvas: Canvas, text: String, x: Float, y: Float, size: Float, color: Int) {
        textPaint.textSize = size
        textPaint.color = color
        canvas.drawText(text, x, y, textPaint)
    }

    private fun popScale(popAt: Float): Float {
        val dt = elapsed - popAt
        if (dt !in 0f..0.24f) return 1f
        val p = dt / 0.24f
        return 1f + 0.14f * sin(p * PI.toFloat()) * (1f - p)
    }

    private fun winWaveScale(delay: Float): Float {
        if (!game.won) return 1f
        val dt = endTime - delay
        if (dt !in 0f..0.42f) return 1f
        val p = dt / 0.42f
        return 1f + 0.13f * sin(p * PI.toFloat())
    }
}
