package com.ryan.minigames.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.ScaleGestureDetector
import android.view.View

class CropImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var sourceBitmap: Bitmap? = null

    private val imageMatrix = Matrix()
    private val inverseMatrix = Matrix()

    private val cropRect = RectF()

    // Paints
    private val overlayPaint = Paint().apply {
        color = 0xFF231E1A.toInt()
        alpha = 180
        style = Paint.Style.FILL
    }

    private val borderOuterPaint = Paint().apply {
        color = 0xFF231E1A.toInt()
        strokeWidth = 6f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val borderInnerPaint = Paint().apply {
        color = Color.parseColor("#D9A64C")
        strokeWidth = 3f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val gridPaint = Paint().apply {
        color = 0xFFF9F4EA.toInt()
        alpha = 85
        strokeWidth = 2f
        style = Paint.Style.STROKE
        isAntiAlias = true
    }

    private val bitmapPaint = Paint().apply {
        isFilterBitmap = true
        isAntiAlias = true
    }

    // Gesture tracking
    private var lastTouchX = 0f
    private var lastTouchY = 0f
    private var isDragging = false

    private val scaleDetector = ScaleGestureDetector(context, object : ScaleGestureDetector.SimpleOnScaleGestureListener() {
        override fun onScale(detector: ScaleGestureDetector): Boolean {
            val scaleFactor = detector.scaleFactor
            if (sourceBitmap == null || scaleFactor.isNaN() || scaleFactor.isInfinite()) return true

            imageMatrix.postScale(scaleFactor, scaleFactor, detector.focusX, detector.focusY)
            clampTranslation()
            invalidate()
            return true
        }
    })

    fun setSourceBitmap(bitmap: Bitmap) {
        sourceBitmap = bitmap
        if (width > 0 && height > 0) {
            setupInitialImageFit()
        }
        invalidate()
    }

    fun rotate90() {
        val bmp = sourceBitmap ?: return
        val rotMatrix = Matrix().apply { postRotate(90f) }
        val rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, rotMatrix, true)
        sourceBitmap = rotated
        setupInitialImageFit()
        invalidate()
    }

    fun reset() {
        setupInitialImageFit()
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        calculateCropRect(w, h)
        if (sourceBitmap != null) {
            setupInitialImageFit()
        }
    }

    private fun calculateCropRect(w: Int, h: Int) {
        val padding = 32f * resources.displayMetrics.density
        val availableSize = minOf(w - padding * 2, h - padding * 2).coerceAtLeast(100f)
        val left = (w - availableSize) / 2f
        val top = (h - availableSize) / 2f
        cropRect.set(left, top, left + availableSize, top + availableSize)
    }

    private fun setupInitialImageFit() {
        val bmp = sourceBitmap ?: return
        if (cropRect.width() <= 0 || cropRect.height() <= 0) return

        imageMatrix.reset()

        // Scale image to cover the crop box completely
        val scaleX = cropRect.width() / bmp.width.toFloat()
        val scaleY = cropRect.height() / bmp.height.toFloat()
        val baseScale = maxOf(scaleX, scaleY)

        imageMatrix.postScale(baseScale, baseScale)

        // Center within cropRect
        val scaledW = bmp.width * baseScale
        val scaledH = bmp.height * baseScale
        val dx = cropRect.left + (cropRect.width() - scaledW) / 2f
        val dy = cropRect.top + (cropRect.height() - scaledH) / 2f

        imageMatrix.postTranslate(dx, dy)
        clampTranslation()
    }

    private fun clampTranslation() {
        val bmp = sourceBitmap ?: return
        if (cropRect.width() <= 0) return

        val mappedBounds = RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
        imageMatrix.mapRect(mappedBounds)

        var adjustX = 0f
        var adjustY = 0f

        // Keep cropRect inside or near mappedBounds
        if (mappedBounds.width() >= cropRect.width()) {
            if (mappedBounds.left > cropRect.left) {
                adjustX = cropRect.left - mappedBounds.left
            } else if (mappedBounds.right < cropRect.right) {
                adjustX = cropRect.right - mappedBounds.right
            }
        } else {
            adjustX = cropRect.centerX() - mappedBounds.centerX()
        }

        if (mappedBounds.height() >= cropRect.height()) {
            if (mappedBounds.top > cropRect.top) {
                adjustY = cropRect.top - mappedBounds.top
            } else if (mappedBounds.bottom < cropRect.bottom) {
                adjustY = cropRect.bottom - mappedBounds.bottom
            }
        } else {
            adjustY = cropRect.centerY() - mappedBounds.centerY()
        }

        if (adjustX != 0f || adjustY != 0f) {
            imageMatrix.postTranslate(adjustX, adjustY)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        scaleDetector.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                lastTouchX = event.x
                lastTouchY = event.y
                isDragging = true
            }
            MotionEvent.ACTION_MOVE -> {
                if (isDragging && !scaleDetector.isInProgress) {
                    val dx = event.x - lastTouchX
                    val dy = event.y - lastTouchY
                    imageMatrix.postTranslate(dx, dy)
                    clampTranslation()
                    invalidate()
                }
                lastTouchX = event.x
                lastTouchY = event.y
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                isDragging = false
            }
            MotionEvent.ACTION_POINTER_DOWN -> {
                isDragging = false
            }
        }
        return true
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        // 1. Draw source bitmap
        sourceBitmap?.let { bmp ->
            if (!bmp.isRecycled) {
                canvas.drawBitmap(bmp, imageMatrix, bitmapPaint)
            }
        }

        // 2. Draw overlay mask with hole at cropRect
        val path = Path().apply {
            addRect(0f, 0f, width.toFloat(), height.toFloat(), Path.Direction.CW)
            addRect(cropRect, Path.Direction.CCW)
        }
        canvas.drawPath(path, overlayPaint)

        // 3. Draw grid lines (Rule of thirds)
        val oneThirdW = cropRect.width() / 3f
        val oneThirdH = cropRect.height() / 3f

        canvas.drawLine(cropRect.left + oneThirdW, cropRect.top, cropRect.left + oneThirdW, cropRect.bottom, gridPaint)
        canvas.drawLine(cropRect.left + oneThirdW * 2, cropRect.top, cropRect.left + oneThirdW * 2, cropRect.bottom, gridPaint)
        canvas.drawLine(cropRect.left, cropRect.top + oneThirdH, cropRect.right, cropRect.top + oneThirdH, gridPaint)
        canvas.drawLine(cropRect.left, cropRect.top + oneThirdH * 2, cropRect.right, cropRect.top + oneThirdH * 2, gridPaint)

        // 4. Draw outer and inner borders (Neobrutalism high contrast)
        canvas.drawRect(cropRect, borderOuterPaint)
        canvas.drawRect(cropRect, borderInnerPaint)
    }

    /**
     * Extracts the cropped region from the source bitmap and scales it to [targetSize] x [targetSize].
     */
    fun getCroppedBitmap(targetSize: Int = 256): Bitmap? {
        val bmp = sourceBitmap ?: return null
        if (bmp.isRecycled || cropRect.width() <= 0) return null

        if (!imageMatrix.invert(inverseMatrix)) {
            return null
        }

        val mappedCropRect = RectF()
        inverseMatrix.mapRect(mappedCropRect, cropRect)

        // Clamp to bitmap boundaries
        val left = mappedCropRect.left.coerceIn(0f, bmp.width.toFloat()).toInt()
        val top = mappedCropRect.top.coerceIn(0f, bmp.height.toFloat()).toInt()
        val right = mappedCropRect.right.coerceIn(0f, bmp.width.toFloat()).toInt()
        val bottom = mappedCropRect.bottom.coerceIn(0f, bmp.height.toFloat()).toInt()

        val cropW = (right - left).coerceAtLeast(1)
        val cropH = (bottom - top).coerceAtLeast(1)

        val cropped = try {
            Bitmap.createBitmap(bmp, left, top, cropW, cropH)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        }

        return if (cropW != targetSize || cropH != targetSize) {
            Bitmap.createScaledBitmap(cropped, targetSize, targetSize, true)
        } else {
            cropped
        }
    }
}

