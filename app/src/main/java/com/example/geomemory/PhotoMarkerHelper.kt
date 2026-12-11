package com.example.geomemory

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import android.net.Uri

object PhotoMarkerHelper {

    fun createFramedMarker(context: Context, photoUriString: String, badgeText: String): Bitmap {
        val maxSide = 180
        val minSide = 110
        val border = 8f
        val radius = 24f

        val rawBitmap = decodeOrientedBitmap(context, Uri.parse(photoUriString), maxSide)

        // Hitung dimensi bingkai sesuai rasio asli foto
        val (markerW, markerH) = if (rawBitmap != null) {
            val ratio = rawBitmap.width.toFloat() / rawBitmap.height.toFloat()
            if (ratio >= 1f) {
                maxSide to (maxSide / ratio).toInt().coerceAtLeast(minSide)
            } else {
                (maxSide * ratio).toInt().coerceAtLeast(minSide) to maxSide
            }
        } else {
            160 to 160
        }

        val output = Bitmap.createBitmap(markerW, markerH, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        // 1. Gambar bingkai putih luar
        paint.color = Color.WHITE
        canvas.drawRoundRect(RectF(0f, 0f, markerW.toFloat(), markerH.toFloat()), radius, radius, paint)

        // 2. Gambar foto secara proporsional di dalam bingkai
        if (rawBitmap != null) {
            val innerRect = RectF(border, border, markerW - border, markerH - border)
            val path = Path().apply {
                addRoundRect(innerRect, radius - 4f, radius - 4f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)

            val innerW = markerW - (border * 2)
            val innerH = markerH - (border * 2)
            val scale = maxOf(innerW / rawBitmap.width.toFloat(), innerH / rawBitmap.height.toFloat())
            val scaledW = rawBitmap.width * scale
            val scaledH = rawBitmap.height * scale
            val left = (markerW - scaledW) / 2f
            val top = (markerH - scaledH) / 2f

            canvas.drawBitmap(rawBitmap, null, RectF(left, top, left + scaledW, top + scaledH), paint)
            canvas.restore()
        }

        // 3. Gambar badge angka di pojok kiri bawah
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        canvas.drawText(badgeText, border + 12f, markerH - border - 12f, textPaint)

        return output
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri, reqSize: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, bounds)
            }

            var sampleSize = 1
            while (bounds.outWidth / (sampleSize * 2) >= reqSize &&
                bounds.outHeight / (sampleSize * 2) >= reqSize
            ) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val bitmap = context.contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, decodeOpts)
            } ?: return null

            val rotation = context.contentResolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL
                )) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            if (rotation != 0f) {
                val matrix = Matrix().apply { postRotate(rotation) }
                Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
            } else {
                bitmap
            }
        } catch (e: Exception) {
            null
        }
    }
}