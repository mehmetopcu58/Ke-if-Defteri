package com.example.data

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ExportResult(
    val zipFile: File,
    val shareUri: Uri,
    val fileCount: Int,
    val sizeBytes: Long,
)

object ExportService {
    private val turkishLocale = Locale.forLanguageTag("tr-TR")
    private val dayFmt = SimpleDateFormat("dd.MM.yyyy", turkishLocale)
    private val dateTimeFmt = SimpleDateFormat("dd.MM.yyyy HH:mm", turkishLocale)

    fun formatValue(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            String.format(turkishLocale, "%.2f", value).trimEnd('0').trimEnd(',')
        }
    }

    fun buildCsv(measures: List<MeasurementEntity>, includeNote: Boolean = true): String {
        val sb = StringBuilder()
        if (includeNote) {
            sb.appendLine("Etiket,Değer,Birim,Not")
        } else {
            sb.appendLine("Etiket,Değer,Birim")
        }
        fun esc(s: String): String {
            val needsQuote = s.contains(',') || s.contains('"') || s.contains('\n')
            return if (needsQuote) "\"${s.replace("\"", "\"\"")}\"" else s
        }
        for (m in measures) {
            val valueStr = m.valueNum.toString()
            if (includeNote) {
                sb.appendLine("${esc(m.label)},$valueStr,${esc(m.unit)},${esc(m.note)}")
            } else {
                sb.appendLine("${esc(m.label)},$valueStr,${esc(m.unit)}")
            }
        }
        return sb.toString()
    }

    fun buildSummary(
        project: ProjectEntity,
        media: List<MediaItemEntity>,
        measures: List<MeasurementEntity>,
        notes: List<NoteEntity>,
        sketches: List<SketchEntity>,
    ): String {
        val statusText = if (project.status == "done") "Tamamlandı" else "Keşif devam ediyor"
        val sb = StringBuilder()
        sb.appendLine("KEŞİF ÖZETİ — ${project.name}")
        sb.appendLine(
            "Tarih: ${dayFmt.format(Date())} | Müşteri: ${project.clientName.ifBlank { "-" }} | Durum: $statusText"
        )
        sb.appendLine()
        sb.appendLine("1. ÖLÇÜ & KAPASİTE VERİLERİ")
        if (measures.isEmpty()) {
            sb.appendLine("- Henüz ölçü girilmedi.")
        } else {
            for (m in measures) {
                val noteSuffix = if (m.note.isNotBlank()) " (${m.note})" else ""
                sb.appendLine("- ${m.label}: ${formatValue(m.valueNum)} ${m.unit}$noteSuffix")
            }
        }
        sb.appendLine()
        sb.appendLine("2. KROKİ & GÖRSEL ENVANTER")
        val annotatedCount = media.count { it.sourceMediaId != null }
        sb.appendLine("- Aktif Fotoğraf: ${media.size} kare (${annotatedCount} işaretli)")
        sb.appendLine("- Kroki: ${sketches.size} adet")
        sb.appendLine("- Ses Notu: ${notes.count { it.kind == "audio" }} kayıt")
        sb.appendLine()
        sb.appendLine("3. SAHA & TOPLANTI NOTLARI")
        val textNotes = notes.filter { it.kind == "text" && !it.bodyText.isNullOrBlank() }
        if (textNotes.isEmpty()) {
            sb.appendLine("- Yazılı not bulunmuyor.")
        } else {
            for (n in textNotes) {
                sb.appendLine("- ${n.bodyText}")
            }
        }
        sb.appendLine()
        sb.appendLine("4. TEKLİF İSKELETİ (İNSAN KONTROLÜ GEREKTİRİR)")
        sb.appendLine("- Kapsam: [Saha verisine göre ana kalem]")
        sb.appendLine("- Opsiyonlar / Revizyonlar: [Teyit edilecek]")
        sb.appendLine("- Açık Kalanlar: [Eksik ölçü ve montaj şartları]")
        sb.appendLine("- Hariçler: Vinç/forklift/manlift, vergi/harç ve müşteri tarafı hazırlıklar ayrıca teyit edilir.")
        return sb.toString()
    }

    suspend fun exportProjectZip(
        context: Context,
        project: ProjectEntity,
        media: List<MediaItemEntity>,
        measures: List<MeasurementEntity>,
        notes: List<NoteEntity>,
        sketches: List<SketchEntity>,
    ): ExportResult = withContext(Dispatchers.IO) {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = project.name
            .replace(Regex("[^a-zA-Z0-9çÇğĞıİöÖşŞüÜ_-]"), "_")
            .trim('_')
            .ifBlank { "kesif_paketi" }
        val zipFile = File(exportDir, "${safeName}.zip")

        val summaryText = buildSummary(project, media, measures, notes, sketches)
        val csvText = "\uFEFF" + buildCsv(measures, includeNote = true)
        val pdfBytes = generateReportPdf(project, media, measures, notes, sketches)

        var fileCount = 0
        ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
            fun putBytes(entryName: String, bytes: ByteArray) {
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(bytes)
                zos.closeEntry()
                fileCount++
            }

            fun putFile(entryName: String, file: File) {
                if (!file.exists() || !file.isFile) return
                zos.putNextEntry(ZipEntry(entryName))
                FileInputStream(file).use { it.copyTo(zos) }
                zos.closeEntry()
                fileCount++
            }

            putBytes("ozet_teklif.txt", summaryText.toByteArray(Charsets.UTF_8))
            putBytes("olculer.csv", csvText.toByteArray(Charsets.UTF_8))
            putBytes("rapor.pdf", pdfBytes)

            media.forEachIndexed { idx, m ->
                val f = File(m.filePath)
                if (f.exists()) {
                    val tag = if (m.sourceMediaId != null) "_isaretli" else ""
                    putFile("fotograflar/${String.format(Locale.US, "%02d", idx + 1)}${tag}_${f.name}", f)
                }
            }
            sketches.forEachIndexed { idx, s ->
                val f = File(s.previewPath)
                if (f.exists()) {
                    putFile("krokiler/${String.format(Locale.US, "%02d", idx + 1)}_${f.name}", f)
                }
            }
            notes.filter { it.kind == "audio" && !it.audioPath.isNullOrBlank() }
                .forEachIndexed { idx, n ->
                    val f = File(n.audioPath!!)
                    if (f.exists()) {
                        putFile("ses_notlari/${String.format(Locale.US, "%02d", idx + 1)}_${f.name}", f)
                    }
                }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            zipFile,
        )
        ExportResult(
            zipFile = zipFile,
            shareUri = uri,
            fileCount = fileCount,
            sizeBytes = zipFile.length(),
        )
    }

    private fun generateReportPdf(
        project: ProjectEntity,
        media: List<MediaItemEntity>,
        measures: List<MeasurementEntity>,
        notes: List<NoteEntity>,
        sketches: List<SketchEntity>,
    ): ByteArray {
        val pageWidth = 595 // A4 width in pt
        val pageHeight = 842 // A4 height in pt
        val margin = 40f
        val contentWidth = pageWidth - margin * 2

        val doc = PdfDocument()
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas
        var y = margin

        val headerBgPaint = Paint().apply { color = Color.parseColor("#17365D") }
        val accentPaint = Paint().apply { color = Color.parseColor("#1769E0") }
        val amberPaint = Paint().apply { color = Color.parseColor("#E8871E") }
        val linePaint = Paint().apply {
            color = Color.parseColor("#D5DCE6")
            strokeWidth = 1f
        }
        val altRowPaint = Paint().apply { color = Color.parseColor("#F4F6FA") }
        val borderPaint = Paint().apply {
            color = Color.parseColor("#CBD5E1")
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        val photoFrameBg = Paint().apply { color = Color.parseColor("#F8FAFC") }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#DCE6F5")
            textSize = 10f
        }
        val sectionPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#17365D")
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            textSize = 10f
        }
        val boldBodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#0F172A")
            textSize = 10f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 8.5f
        }
        val badgeTextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 7.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun finishAndStartNewPage() {
            canvas.drawText(
                "Keşif Defteri — ${project.name.take(36)}  |  Sayfa $pageNum",
                margin,
                pageHeight - 20f,
                mutedPaint,
            )
            doc.finishPage(page)
            pageNum++
            page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
            canvas = page.canvas
            y = margin
        }

        fun ensureSpace(needed: Float) {
            if (y + needed > pageHeight - 48f) {
                finishAndStartNewPage()
            }
        }

        fun drawWrappedText(text: String, x: Float, width: Int, paint: TextPaint): Float {
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, width.coerceAtLeast(20))
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setIncludePad(false)
                .build()
            ensureSpace(layout.height.toFloat() + 6f)
            canvas.save()
            canvas.translate(x, y)
            layout.draw(canvas)
            canvas.restore()
            return layout.height.toFloat()
        }

        // Top Navy Banner
        canvas.drawRoundRect(RectF(margin, y, pageWidth - margin, y + 76f), 8f, 8f, headerBgPaint)
        canvas.drawRect(margin, y + 68f, pageWidth - margin, y + 76f, accentPaint)
        canvas.drawText("KEŞİF ÖZET RAPORU", margin + 16f, y + 24f, subtitlePaint)
        val headerTitle = project.name.take(42)
        canvas.drawText(headerTitle, margin + 16f, y + 46f, titlePaint)
        val meta = "Tarih: ${dayFmt.format(Date())}   |   Müşteri: ${project.clientName.ifBlank { "-" }}   |   Fotoğraf: ${media.size} • Kroki: ${sketches.size} • Ses: ${notes.count { it.kind == "audio" }}"
        canvas.drawText(meta, margin + 16f, y + 62f, subtitlePaint)
        y += 96f

        // Section 1: Measurements Table
        canvas.drawText("1. ÖLÇÜ & KAPASİTE VERİLERİ", margin, y, sectionPaint)
        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, accentPaint)
        y += 12f

        if (measures.isEmpty()) {
            y += drawWrappedText("Henüz ölçü kaydı girilmemiştir.", margin, contentWidth.toInt(), mutedPaint) + 12f
        } else {
            canvas.drawRect(margin, y, pageWidth - margin, y + 20f, altRowPaint)
            canvas.drawText("Etiket", margin + 6f, y + 14f, boldBodyPaint)
            canvas.drawText("Değer", margin + 190f, y + 14f, boldBodyPaint)
            canvas.drawText("Birim", margin + 265f, y + 14f, boldBodyPaint)
            canvas.drawText("Not", margin + 320f, y + 14f, boldBodyPaint)
            y += 20f

            measures.forEachIndexed { idx, m ->
                ensureSpace(22f)
                if (idx % 2 == 1) {
                    canvas.drawRect(margin, y, pageWidth - margin, y + 20f, altRowPaint)
                }
                canvas.drawText(m.label.take(30), margin + 6f, y + 14f, bodyPaint)
                canvas.drawText(formatValue(m.valueNum), margin + 190f, y + 14f, boldBodyPaint)
                canvas.drawText(m.unit, margin + 265f, y + 14f, bodyPaint)
                canvas.drawText(m.note.take(34), margin + 320f, y + 14f, mutedPaint)
                y += 20f
                canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
            }
            y += 16f
        }

        // Section 2: Notes
        ensureSpace(50f)
        canvas.drawText("2. SAHA & TOPLANTI NOTLARI", margin, y, sectionPaint)
        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, accentPaint)
        y += 12f

        val textNotes = notes.filter { it.kind == "text" && !it.bodyText.isNullOrBlank() }
        if (textNotes.isEmpty()) {
            y += drawWrappedText("Yazılı saha notu bulunmuyor.", margin, contentWidth.toInt(), mutedPaint) + 8f
        } else {
            textNotes.forEach { n ->
                val dateLabel = dateTimeFmt.format(Date(n.createdAt))
                y += drawWrappedText("• ${n.bodyText}", margin + 4f, (contentWidth - 8f).toInt(), bodyPaint) + 2f
                y += drawWrappedText("   ($dateLabel)", margin + 4f, (contentWidth - 8f).toInt(), mutedPaint) + 8f
            }
        }
        val audioCount = notes.count { it.kind == "audio" }
        if (audioCount > 0) {
            y += drawWrappedText(
                "Ekli Ses Kaydı: $audioCount adet (ZIP paketindeki ses_notlari/ klasöründe yer alır).",
                margin + 4f,
                (contentWidth - 8f).toInt(),
                mutedPaint,
            ) + 14f
        } else {
            y += 12f
        }

        // Section 3: Embedded Photos (2-column grid with upright EXIF decoding)
        var sectionIndex = 3
        if (media.isNotEmpty()) {
            val colGap = 14f
            val cardW = (contentWidth - colGap) / 2f
            val imgH = 165f
            val captionH = 22f
            val rowH = imgH + captionH + 14f

            ensureSpace(rowH + 34f)
            canvas.drawText("$sectionIndex. SAHA FOTOĞRAFLARI (${media.size} kare)", margin, y, sectionPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, accentPaint)
            y += 12f

            val rows = media.chunked(2)
            var photoCounter = 0
            for (rowItems in rows) {
                ensureSpace(rowH)
                rowItems.forEachIndexed { colIdx, item ->
                    photoCounter++
                    val x = margin + colIdx * (cardW + colGap)
                    val cardRect = RectF(x, y, x + cardW, y + imgH + captionH)
                    canvas.drawRect(cardRect, photoFrameBg)
                    canvas.drawRect(cardRect, borderPaint)

                    val imgFile = File(item.filePath)
                    val bmp = PhotoProcessingHelper.decodeUprightBitmap(imgFile, maxDimensionPx = 760)
                    if (bmp != null) {
                        val destRect = RectF(x + 2f, y + 2f, x + cardW - 2f, y + imgH - 2f)
                        val srcRect = centerFitOrCropRect(
                            srcW = bmp.width,
                            srcH = bmp.height,
                            dstW = destRect.width(),
                            dstH = destRect.height(),
                        )
                        canvas.drawBitmap(bmp, srcRect, destRect, null)
                        bmp.recycle()
                    } else {
                        canvas.drawText("Görsel yüklenemedi", x + 12f, y + imgH / 2f, mutedPaint)
                    }

                    // Annotated badge in top-left of card
                    if (item.sourceMediaId != null) {
                        val badgeRect = RectF(x + 8f, y + 8f, x + 56f, y + 22f)
                        canvas.drawRoundRect(badgeRect, 4f, 4f, amberPaint)
                        canvas.drawText("İŞARETLİ", x + 13f, y + 18f, badgeTextPaint)
                    }

                    val cap = "Fotoğraf #$photoCounter  •  ${dateTimeFmt.format(Date(item.capturedAt))}"
                    canvas.drawText(cap, x + 6f, y + imgH + 14f, mutedPaint)
                }
                y += rowH
            }
            y += 6f
            sectionIndex++
        }

        // Section 4: Sketches preview
        if (sketches.isNotEmpty()) {
            ensureSpace(170f)
            canvas.drawText("$sectionIndex. KROKİLER (${sketches.size} adet)", margin, y, sectionPaint)
            y += 8f
            canvas.drawLine(margin, y, pageWidth - margin, y, accentPaint)
            y += 12f

            sketches.forEach { sketch ->
                val file = File(sketch.previewPath)
                if (file.exists()) {
                    val bmp = PhotoProcessingHelper.decodeUprightBitmap(file, maxDimensionPx = 900)
                    if (bmp != null) {
                        val targetW = contentWidth.coerceAtMost(420f)
                        val ratio = bmp.height.toFloat() / bmp.width.coerceAtLeast(1).toFloat()
                        val targetH = (targetW * ratio).coerceAtMost(240f)
                        ensureSpace(targetH + 34f)
                        canvas.drawText(sketch.title, margin, y + 10f, boldBodyPaint)
                        y += 14f
                        val dest = RectF(margin, y, margin + targetW, y + targetH)
                        canvas.drawBitmap(bmp, null, dest, null)
                        canvas.drawRect(dest, borderPaint)
                        bmp.recycle()
                        y += targetH + 16f
                    }
                }
            }
            sectionIndex++
        }

        // Final section: Inventory note
        ensureSpace(50f)
        canvas.drawText("$sectionIndex. ENVANTER ÖZETİ", margin, y, sectionPaint)
        y += 8f
        canvas.drawLine(margin, y, pageWidth - margin, y, accentPaint)
        y += 12f
        val annotatedTotal = media.count { it.sourceMediaId != null }
        y += drawWrappedText(
            "Fotoğraf: ${media.size} kare (${annotatedTotal} işaretli)  |  Kroki: ${sketches.size} adet  |  Ses Kaydı: $audioCount kayıt\n" +
                "Not: Vinç/forklift/manlift, vergi/harç ve müşteri tarafı hazırlıklar teklifte ayrıca teyit edilmelidir.",
            margin,
            contentWidth.toInt(),
            bodyPaint,
        )

        canvas.drawText(
            "Keşif Defteri — ${project.name.take(36)}  |  Sayfa $pageNum",
            margin,
            pageHeight - 20f,
            mutedPaint,
        )
        doc.finishPage(page)

        val out = java.io.ByteArrayOutputStream()
        doc.writeTo(out)
        doc.close()
        return out.toByteArray()
    }

    private fun centerFitOrCropRect(srcW: Int, srcH: Int, dstW: Float, dstH: Float): Rect {
        val srcRatio = srcW.toFloat() / srcH.coerceAtLeast(1).toFloat()
        val dstRatio = dstW / dstH.coerceAtLeast(1f)
        return if (srcRatio > dstRatio) {
            val cropW = (srcH * dstRatio).toInt().coerceAtMost(srcW)
            val left = (srcW - cropW) / 2
            Rect(left, 0, left + cropW, srcH)
        } else {
            val cropH = (srcW / dstRatio).toInt().coerceAtMost(srcH)
            val top = (srcH - cropH) / 2
            Rect(0, top, srcW, top + cropH)
        }
    }

    fun formatFileSize(bytes: Long): String {
        return when {
            bytes < 1024 -> "$bytes B"
            bytes < 1024 * 1024 -> String.format(turkishLocale, "%.1f KB", bytes / 1024.0)
            else -> String.format(turkishLocale, "%.1f MB", bytes / (1024.0 * 1024.0))
        }
    }
}
