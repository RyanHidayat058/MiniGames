package com.ryan.minigames.game.blockblast

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import kotlin.random.Random

enum class BlockBlastTheme(val displayName: String) {
    MARBLE("Marmer"),
    MOSS("Lumut"),
    CHEESE("Keju"),
    WOOD("Kayu"),
    CRYSTAL("Kristal"),
    JELLY("Jelly"),
    GALAXY("Galaksi");

    companion object {
        const val SCORE_STEP = 10_000

        fun fromNameOrDefault(name: String?): BlockBlastTheme {
            if (name.isNullOrBlank()) return MARBLE
            return entries.firstOrNull { it.name == name } ?: MARBLE
        }

        fun randomDifferentFrom(previous: BlockBlastTheme, rng: Random = Random.Default): BlockBlastTheme {
            val candidates = entries.filter { it != previous }
            return candidates[rng.nextInt(candidates.size)]
        }
    }
}

/**
 * Shared procedural material block renderer for Block Blast (Board, Dock, DragOverlay).
 * Draws crisp, zero-allocation material textures clipped neatly inside each block's rounded rect.
 */
class BlockBlastTileRenderer {

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val detailStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 3f
        color = 0xFF231E1A.toInt()
    }
    private val clipPath = Path()
    private val veinPath = Path()
    private val facetPath = Path()

    fun drawBlock(
        canvas: Canvas,
        rect: RectF,
        cornerRadius: Float,
        baseColor: Int,
        theme: BlockBlastTheme,
        seedKey: Int,
        alpha: Int = 255
    ) {
        val w = rect.width()
        val h = rect.height()
        if (w <= 0f || h <= 0f) return

        val themedBase = resolveThemedBaseColor(baseColor, theme)
        fillPaint.color = themedBase
        fillPaint.alpha = alpha
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, fillPaint)

        // Clip interior material details inside the rounded rectangle
        clipPath.reset()
        clipPath.addRoundRect(rect, cornerRadius, cornerRadius, Path.Direction.CW)
        canvas.save()
        canvas.clipPath(clipPath)

        when (theme) {
            BlockBlastTheme.MARBLE -> drawMarbleDetails(canvas, rect, themedBase, seedKey, alpha)
            BlockBlastTheme.MOSS -> drawMossDetails(canvas, rect, themedBase, seedKey, alpha)
            BlockBlastTheme.CHEESE -> drawCheeseDetails(canvas, rect, themedBase, seedKey, alpha)
            BlockBlastTheme.WOOD -> drawWoodDetails(canvas, rect, themedBase, seedKey, alpha)
            BlockBlastTheme.CRYSTAL -> drawCrystalDetails(canvas, rect, themedBase, alpha)
            BlockBlastTheme.JELLY -> drawJellyDetails(canvas, rect, themedBase, alpha)
            BlockBlastTheme.GALAXY -> drawGalaxyDetails(canvas, rect, baseColor, seedKey, alpha)
        }

        canvas.restore()

        // Crisp Neobrutalism black outline
        borderPaint.color = 0xFF231E1A.toInt()
        borderPaint.alpha = alpha
        canvas.drawRoundRect(rect, cornerRadius, cornerRadius, borderPaint)
    }

    private fun resolveThemedBaseColor(baseColor: Int, theme: BlockBlastTheme): Int {
        return when (theme) {
            BlockBlastTheme.MARBLE -> blend(baseColor, Color.rgb(245, 247, 250), 0.34f)
            BlockBlastTheme.MOSS -> blend(baseColor, Color.rgb(74, 175, 86), 0.72f)
            BlockBlastTheme.CHEESE -> blend(baseColor, Color.rgb(252, 206, 46), 0.80f)
            BlockBlastTheme.WOOD -> blend(baseColor, Color.rgb(186, 122, 62), 0.74f)
            BlockBlastTheme.CRYSTAL -> blend(baseColor, Color.rgb(215, 244, 255), 0.30f)
            BlockBlastTheme.JELLY -> baseColor
            BlockBlastTheme.GALAXY -> blend(darken(baseColor, 0.38f), Color.rgb(30, 27, 75), 0.62f)
        }
    }

    private fun drawMarbleDetails(canvas: Canvas, r: RectF, base: Int, seed: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()
        val shift = ((seed and 7) - 3) * 0.06f

        // Dark vein
        veinPath.reset()
        veinPath.moveTo(r.left - w * 0.1f, r.top + h * (0.25f + shift))
        veinPath.cubicTo(
            r.left + w * 0.35f, r.top + h * (0.55f - shift),
            r.left + w * 0.65f, r.top + h * (0.15f + shift),
            r.right + w * 0.1f, r.top + h * (0.72f - shift)
        )
        detailStrokePaint.color = darken(base, 0.72f)
        detailStrokePaint.alpha = (alpha * 0.45f).toInt()
        detailStrokePaint.strokeWidth = (w * 0.09f).coerceAtLeast(1.5f)
        canvas.drawPath(veinPath, detailStrokePaint)

        // Bright white marble vein
        veinPath.reset()
        veinPath.moveTo(r.left - w * 0.05f, r.top + h * (0.78f - shift))
        veinPath.cubicTo(
            r.left + w * 0.30f, r.top + h * (0.40f + shift),
            r.left + w * 0.70f, r.top + h * (0.82f - shift),
            r.right + w * 0.08f, r.top + h * (0.24f + shift)
        )
        detailStrokePaint.color = 0xFFF9F4EA.toInt()
        detailStrokePaint.alpha = (alpha * 0.65f).toInt()
        detailStrokePaint.strokeWidth = (w * 0.065f).coerceAtLeast(1.2f)
        canvas.drawPath(veinPath, detailStrokePaint)

        // Glossy top-left sheen
        detailPaint.color = 0xFFF9F4EA.toInt()
        detailPaint.alpha = (alpha * 0.35f).toInt()
        canvas.drawOval(r.left + w * 0.08f, r.top + h * 0.06f, r.left + w * 0.56f, r.top + h * 0.28f, detailPaint)
    }

    private fun drawMossDetails(canvas: Canvas, r: RectF, base: Int, seed: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()
        // Organic darker & lighter moss patches
        val darkMoss = darken(base, 0.68f)
        val lightMoss = lighten(base, 0.36f)
        val spots = arrayOf(
            floatArrayOf(0.22f, 0.26f, 0.14f, 0f),
            floatArrayOf(0.74f, 0.22f, 0.12f, 1f),
            floatArrayOf(0.50f, 0.54f, 0.16f, 0f),
            floatArrayOf(0.24f, 0.74f, 0.13f, 1f),
            floatArrayOf(0.78f, 0.72f, 0.15f, 0f),
            floatArrayOf(0.46f, 0.24f, 0.09f, 1f),
            floatArrayOf(0.62f, 0.80f, 0.09f, 1f)
        )
        val rot = seed and 3
        for (i in spots.indices) {
            val s = spots[(i + rot) % spots.size]
            val sx = if ((seed and 1) == 0) s[0] else (1f - s[0])
            val sy = if ((seed and 2) == 0) s[1] else (1f - s[1])
            detailPaint.color = if (s[3] == 0f) darkMoss else lightMoss
            detailPaint.alpha = (alpha * 0.58f).toInt()
            canvas.drawCircle(r.left + w * sx, r.top + h * sy, w * s[2], detailPaint)
        }
        // Soft sunlit top edge
        detailPaint.color = Color.rgb(217, 249, 157)
        detailPaint.alpha = (alpha * 0.32f).toInt()
        canvas.drawRect(r.left, r.top, r.right, r.top + h * 0.16f, detailPaint)
    }

    private fun drawCheeseDetails(canvas: Canvas, r: RectF, base: Int, seed: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()
        val poreColor = darken(base, 0.68f)
        val poreRim = lighten(base, 0.42f)

        // Subtle warm shading on bottom/right edge
        detailPaint.color = darken(base, 0.86f)
        detailPaint.alpha = (alpha * 0.45f).toInt()
        canvas.drawRect(r.left, r.bottom - h * 0.16f, r.right, r.bottom, detailPaint)

        // Classic swiss-cheese pores (indented circles with rim highlight)
        val pores = when (seed % 3) {
            0 -> arrayOf(
                floatArrayOf(0.30f, 0.32f, 0.145f),
                floatArrayOf(0.72f, 0.64f, 0.165f),
                floatArrayOf(0.28f, 0.74f, 0.085f),
                floatArrayOf(0.74f, 0.25f, 0.08f)
            )
            1 -> arrayOf(
                floatArrayOf(0.66f, 0.32f, 0.155f),
                floatArrayOf(0.30f, 0.66f, 0.14f),
                floatArrayOf(0.70f, 0.76f, 0.085f)
            )
            else -> arrayOf(
                floatArrayOf(0.42f, 0.36f, 0.16f),
                floatArrayOf(0.74f, 0.70f, 0.125f),
                floatArrayOf(0.24f, 0.72f, 0.10f)
            )
        }

        for (p in pores) {
            val cx = r.left + w * p[0]
            val cy = r.top + h * p[1]
            val rad = w * p[2]
            // Bright bottom-right lip
            detailPaint.color = poreRim
            detailPaint.alpha = (alpha * 0.75f).toInt()
            canvas.drawCircle(cx + w * 0.02f, cy + h * 0.02f, rad, detailPaint)
            // Deep amber pore center
            detailPaint.color = poreColor
            detailPaint.alpha = (alpha * 0.85f).toInt()
            canvas.drawCircle(cx, cy, rad * 0.92f, detailPaint)
        }
    }

    private fun drawWoodDetails(canvas: Canvas, r: RectF, base: Int, seed: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()
        detailStrokePaint.color = darken(base, 0.66f)
        detailStrokePaint.alpha = (alpha * 0.55f).toInt()
        detailStrokePaint.strokeWidth = (h * 0.055f).coerceAtLeast(1.2f)

        val offset = ((seed % 3) - 1) * 0.05f
        for (line in 0..3) {
            val y = r.top + h * (0.18f + line * 0.21f + offset)
            veinPath.reset()
            veinPath.moveTo(r.left, y)
            veinPath.quadTo(r.left + w * 0.5f, y + h * (if (line % 2 == 0) 0.06f else -0.06f), r.right, y)
            canvas.drawPath(veinPath, detailStrokePaint)
        }
        // Subtle bevel highlight top-left
        detailPaint.color = lighten(base, 0.30f)
        detailPaint.alpha = (alpha * 0.38f).toInt()
        canvas.drawRect(r.left, r.top, r.right, r.top + h * 0.14f, detailPaint)
    }

    private fun drawCrystalDetails(canvas: Canvas, r: RectF, base: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()

        // Top-left bright triangular facet
        facetPath.reset()
        facetPath.moveTo(r.left, r.top)
        facetPath.lineTo(r.right, r.top)
        facetPath.lineTo(r.left, r.bottom)
        facetPath.close()
        detailPaint.color = 0xFFF9F4EA.toInt()
        detailPaint.alpha = (alpha * 0.30f).toInt()
        canvas.drawPath(facetPath, detailPaint)

        // Bottom-right deep facet
        facetPath.reset()
        facetPath.moveTo(r.right, r.bottom)
        facetPath.lineTo(r.right, r.top + h * 0.35f)
        facetPath.lineTo(r.left + w * 0.35f, r.bottom)
        facetPath.close()
        detailPaint.color = darken(base, 0.72f)
        detailPaint.alpha = (alpha * 0.35f).toInt()
        canvas.drawPath(facetPath, detailPaint)

        // Inner diamond highlight
        facetPath.reset()
        facetPath.moveTo(r.centerX(), r.top + h * 0.18f)
        facetPath.lineTo(r.right - w * 0.18f, r.centerY())
        facetPath.lineTo(r.centerX(), r.bottom - h * 0.18f)
        facetPath.lineTo(r.left + w * 0.18f, r.centerY())
        facetPath.close()
        detailStrokePaint.color = 0xFFF9F4EA.toInt()
        detailStrokePaint.alpha = (alpha * 0.65f).toInt()
        detailStrokePaint.strokeWidth = (w * 0.045f).coerceAtLeast(1.1f)
        canvas.drawPath(facetPath, detailStrokePaint)
    }

    private fun drawJellyDetails(canvas: Canvas, r: RectF, base: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()
        // Inner soft lower bounce glow
        detailPaint.color = lighten(base, 0.35f)
        detailPaint.alpha = (alpha * 0.42f).toInt()
        canvas.drawOval(r.left + w * 0.14f, r.top + h * 0.54f, r.right - w * 0.14f, r.bottom - h * 0.08f, detailPaint)

        // Plump glossy white reflection pill top-left
        detailPaint.color = 0xFFF9F4EA.toInt()
        detailPaint.alpha = (alpha * 0.72f).toInt()
        canvas.drawOval(r.left + w * 0.14f, r.top + h * 0.12f, r.left + w * 0.56f, r.top + h * 0.32f, detailPaint)
        canvas.drawCircle(r.left + w * 0.68f, r.top + h * 0.22f, w * 0.055f, detailPaint)
    }

    private fun drawGalaxyDetails(canvas: Canvas, r: RectF, accentColor: Int, seed: Int, alpha: Int) {
        val w = r.width()
        val h = r.height()
        // Nebula splash in piece's accent color
        detailPaint.color = lighten(accentColor, 0.25f)
        detailPaint.alpha = (alpha * 0.40f).toInt()
        canvas.drawCircle(r.left + w * 0.35f, r.top + h * 0.40f, w * 0.34f, detailPaint)
        canvas.drawCircle(r.left + w * 0.70f, r.top + h * 0.68f, w * 0.28f, detailPaint)

        // Crisp starlight dots
        val stars = arrayOf(
            floatArrayOf(0.24f, 0.24f, 0.055f),
            floatArrayOf(0.76f, 0.28f, 0.045f),
            floatArrayOf(0.52f, 0.56f, 0.06f),
            floatArrayOf(0.28f, 0.76f, 0.04f),
            floatArrayOf(0.78f, 0.78f, 0.05f)
        )
        for (i in stars.indices) {
            val st = stars[(i + seed) % stars.size]
            detailPaint.color = if (i % 2 == 0) 0xFFF9F4EA.toInt() else Color.rgb(254, 240, 138)
            detailPaint.alpha = (alpha * 0.90f).toInt()
            canvas.drawCircle(r.left + w * st[0], r.top + h * st[1], w * st[2], detailPaint)
        }
    }

    private fun blend(c1: Int, c2: Int, ratio: Float): Int {
        val inv = 1f - ratio
        val r = (Color.red(c1) * inv + Color.red(c2) * ratio).toInt().coerceIn(0, 255)
        val g = (Color.green(c1) * inv + Color.green(c2) * ratio).toInt().coerceIn(0, 255)
        val b = (Color.blue(c1) * inv + Color.blue(c2) * ratio).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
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
}
