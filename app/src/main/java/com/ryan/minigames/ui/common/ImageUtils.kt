package com.ryan.minigames.ui.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import java.io.InputStream

object ImageUtils {

    /**
     * Decodes a downsampled, properly oriented bitmap from a content URI.
     * Prevents OutOfMemoryError for high-resolution camera photos.
     */
    fun decodeSampledBitmapFromUri(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1280
    ): Bitmap? {
        val contentResolver = context.contentResolver

        // 1. Read bounds
        var inputStream: InputStream? = null
        val options = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        try {
            inputStream = contentResolver.openInputStream(uri)
            BitmapFactory.decodeStream(inputStream, null, options)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        } finally {
            inputStream?.close()
        }

        val origWidth = options.outWidth
        val origHeight = options.outHeight
        if (origWidth <= 0 || origHeight <= 0) return null

        // 2. Calculate inSampleSize
        var inSampleSize = 1
        val maxOrigDim = maxOf(origWidth, origHeight)
        while (maxOrigDim / (inSampleSize * 2) >= maxDimension) {
            inSampleSize *= 2
        }

        // 3. Decode scaled bitmap
        options.inJustDecodeBounds = false
        options.inSampleSize = inSampleSize
        options.inPreferredConfig = Bitmap.Config.ARGB_8888

        var decodedBitmap: Bitmap? = null
        try {
            inputStream = contentResolver.openInputStream(uri)
            decodedBitmap = BitmapFactory.decodeStream(inputStream, null, options)
        } catch (e: Exception) {
            e.printStackTrace()
            return null
        } finally {
            inputStream?.close()
        }

        if (decodedBitmap == null) return null

        // 4. Handle EXIF rotation
        var orientationDegrees = 0
        try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val orientation = exif.getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )
                orientationDegrees = when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270
                    else -> 0
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }

        if (orientationDegrees != 0) {
            val matrix = Matrix().apply { postRotate(orientationDegrees.toFloat()) }
            val rotated = Bitmap.createBitmap(
                decodedBitmap,
                0,
                0,
                decodedBitmap.width,
                decodedBitmap.height,
                matrix,
                true
            )
            if (rotated != decodedBitmap) {
                decodedBitmap.recycle()
            }
            return rotated
        }

        return decodedBitmap
    }
}

