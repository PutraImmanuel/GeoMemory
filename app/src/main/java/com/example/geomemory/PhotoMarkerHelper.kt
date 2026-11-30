package com.example.geomemory

import android.content.Context
import android.graphics.*
import android.net.Uri

object PhotoMarkerHelper {

    fun createFramedMarker(context: Context, photoUriString: String, badgeText: String): Bitmap {
        val size = 160
        val border = 8f
        val radius = 24f

        val output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // 1. Gambar bingkai putih luar
        paint.color = Color.WHITE
        val outerRect = RectF(0f, 0f, size.toFloat(), size.toFloat())
        canvas.drawRoundRect(outerRect, radius, radius, paint)

        // 2. Decode & crop foto bagian tengah (center crop)
        val rawBitmap = decodeSampledBitmap(context, Uri.parse(photoUriString), size, size)
        if (rawBitmap != null) {
            val innerRect = RectF(border, border, size - border, size - border)
            val path = Path().apply {
                addRoundRect(innerRect, radius - 4f, radius - 4f, Path.Direction.CW)
            }
            canvas.save()
            canvas.clipPath(path)

            val scaled = Bitmap.createScaledBitmap(rawBitmap, size, size, true)
            canvas.drawBitmap(scaled, 0f, 0f, paint)
            canvas.restore()
        }

        // 3. Gambar badge angka di pojok kiri bawah
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setShadowLayer(4f, 0f, 2f, Color.BLACK)
        }
        canvas.drawText(badgeText, border + 12f, size - border - 12f, textPaint)

        return output
    }

    private fun decodeSampledBitmap(context: Context, uri: Uri, reqW: Int, reqH: Int): Bitmap? {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val options = BitmapFactory.Options().apply { inSampleSize = 4 }
                BitmapFactory.decodeStream(stream, null, options)
            }
        } catch (e: Exception) {
            null
        }
    }
}