package com.example.data

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.media.ExifInterface
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

object PhotoProcessingHelper {
    private val turkishLocale = Locale.forLanguageTag("tr-TR")
    private val watermarkDateFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", turkishLocale)

    /**
     * Decodes a local image file respecting EXIF orientation and capping max dimension
     * so large camera captures stay crisp while avoiding OutOfMemoryError.
     */
    fun decodeUprightBitmap(file: File, maxDimensionPx: Int = 1920): Bitmap? {
        if (!file.exists()) return null
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val rawW = bounds.outWidth
            val rawH = bounds.outHeight
            if (rawW <= 0 || rawH <= 0) return@runCatching null

            var sampleSize = 1
            while (max(rawW, rawH) / sampleSize > maxDimensionPx * 2) {
                sampleSize *= 2
            }

            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return@runCatching null

            val rotationDeg = readExifRotationDegrees(file)
            val scale = if (max(decoded.width, decoded.height) > maxDimensionPx) {
                maxDimensionPx.toFloat() / max(decoded.width, decoded.height).toFloat()
            } else {
                1f
            }

            if (rotationDeg == 0 && scale == 1f) {
                decoded
            } else {
                val matrix = Matrix().apply {
                    if (scale != 1f) postScale(scale, scale)
                    if (rotationDeg != 0) postRotate(rotationDeg.toFloat())
                }
                val transformed = Bitmap.createBitmap(
                    decoded,
                    0,
                    0,
                    decoded.width,
                    decoded.height,
                    matrix,
                    true,
                )
                if (transformed !== decoded) decoded.recycle()
                transformed
            }
        }.getOrNull()
    }

    private fun readExifRotationDegrees(file: File): Int {
        return runCatching {
            val exif = ExifInterface(file.absolutePath)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        }.getOrDefault(0)
    }

    /**
     * Composites a clean engineering blueprint watermark bar (project name, client name, timestamp)
     * onto the bottom-left of a bitmap.
     */
    fun applyWatermark(
        source: Bitmap,
        projectName: String,
        clientName: String,
        timestampMs: Long,
    ): Bitmap {
        val result = source.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(result)
        val w = result.width.toFloat()
        val h = result.height.toFloat()
        val minDim = minOf(w, h).coerceAtLeast(360f)

        val pad = (minDim * 0.028f).coerceIn(14f, 44f)
        val titleSize = (minDim * 0.036f).coerceIn(18f, 52f)
        val subSize = (minDim * 0.027f).coerceIn(14f, 38f)
        val innerPadH = pad * 0.85f
        val innerPadV = pad * 0.58f
        val lineGap = subSize * 0.35f

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = titleSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE7F7")
            textSize = subSize
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }

        val maxTextWidth = (w - pad * 2f - innerPadH * 2f - 10f).coerceAtLeast(160f)
        val line1 = ellipsize(projectName.ifBlank { "Keşif Defteri" }, titlePaint, maxTextWidth)
        val dateStr = watermarkDateFmt.format(Date(timestampMs))
        val rawLine2 = if (clientName.isNotBlank()) "$clientName  •  $dateStr" else dateStr
        val line2 = ellipsize(rawLine2, subPaint, maxTextWidth)

        val boxTextW = max(titlePaint.measureText(line1), subPaint.measureText(line2))
        val accentBarW = (minDim * 0.008f).coerceIn(5f, 12f)
        val boxW = (boxTextW + innerPadH * 2f + accentBarW).coerceAtMost(w - pad * 2f)
        val boxH = innerPadV * 2f + titleSize + lineGap + subSize

        val rect = RectF(pad, h - pad - boxH, pad + boxW, h - pad)
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(198, 16, 40, 70) // Deep navy translucent badge
        }
        val corner = (minDim * 0.014f).coerceIn(8f, 20f)
        canvas.drawRoundRect(rect, corner, corner, bgPaint)

        // Amber engineering accent stripe on the left edge
        val stripePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8871E")
        }
        canvas.drawRoundRect(
            RectF(rect.left, rect.top, rect.left + accentBarW, rect.bottom),
            corner * 0.5f,
            corner * 0.5f,
            stripePaint,
        )

        val textX = rect.left + accentBarW + innerPadH
        val line1Y = rect.top + innerPadV + titleSize * 0.88f
        val line2Y = line1Y + lineGap + subSize * 0.90f
        canvas.drawText(line1, textX, line1Y, titlePaint)
        canvas.drawText(line2, textX, line2Y, subPaint)

        return result
    }

    private fun ellipsize(text: String, paint: Paint, maxWidth: Float): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "…") > maxWidth) {
            end--
        }
        return text.substring(0, end).trimEnd() + "…"
    }

    fun saveJpeg(bitmap: Bitmap, destFile: File, quality: Int = 88): Pair<Int, Int> {
        destFile.parentFile?.mkdirs()
        FileOutputStream(destFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
        }
        return bitmap.width.roundToIntOrSelf() to bitmap.height.roundToIntOrSelf()
    }

    private fun Int.roundToIntOrSelf(): Int = this.toFloat().roundToInt()
}
