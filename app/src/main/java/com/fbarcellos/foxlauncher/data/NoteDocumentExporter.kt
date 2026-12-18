package com.fbarcellos.foxlauncher.data

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.fbarcellos.foxlauncher.data.model.QuickNote
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class NoteExportFormat(val extension: String, val mimeType: String) {
    TXT("txt", "text/plain"),
    DOC("doc", "application/msword"),
    PDF("pdf", "application/pdf"),
}

/**
 * Exportação e impressão 100% nativas do Android (TXT, DOC compatível com Word/Docs,
 * PDF multipágina via PdfDocument e impressão direta via PrintManager) sem libs externas.
 */
object NoteDocumentExporter {

    fun suggestedFileName(note: QuickNote, format: NoteExportFormat): String {
        val base = note.title.trim()
            .ifBlank { "nota_fox" }
            .replace(Regex("[^\\p{L}\\p{N}_ -]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(40)
            .ifBlank { "nota_fox" }
        return "$base.${format.extension}"
    }

    fun toPlainText(note: QuickNote): String = buildString {
        if (note.title.isNotBlank()) {
            appendLine(note.title.trim())
            appendLine("=".repeat(note.title.trim().length.coerceAtMost(48)))
            appendLine()
        }
        if (note.content.isNotBlank()) {
            appendLine(note.content)
            appendLine()
        }
        if (note.tasks.isNotEmpty()) {
            appendLine("Tarefas:")
            for (task in note.tasks) {
                val mark = if (task.done) "[x]" else "[ ]"
                appendLine("$mark ${task.text}")
            }
            appendLine()
        }
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
        append("Atualizado em ${fmt.format(Date(note.updatedAt))} — Fox Launcher")
    }

    fun toWordHtmlDocument(note: QuickNote): String {
        val fmt = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.forLanguageTag("pt-BR"))
        val safeTitle = escapeHtml(note.title.ifBlank { "Nota - Fox Launcher" })
        val safeBody = escapeHtml(note.content).replace("\n", "<br/>")
        val tasksHtml = if (note.tasks.isEmpty()) {
            ""
        } else {
            buildString {
                append("<h3>Tarefas</h3><ul style='list-style:none;padding-left:0;'>")
                for (task in note.tasks) {
                    val box = if (task.done) "&#9745;" else "&#9744;"
                    val style = if (task.done) "text-decoration:line-through;color:#666;" else ""
                    append("<li style='margin:6px 0;$style'>$box ${escapeHtml(task.text)}</li>")
                }
                append("</ul>")
            }
        }
        return """
            <!DOCTYPE html>
            <html xmlns:o="urn:schemas-microsoft-com:office:office"
                  xmlns:w="urn:schemas-microsoft-com:office:word"
                  xmlns="http://www.w3.org/TR/REC-html40">
            <head>
              <meta charset="UTF-8" />
              <title>$safeTitle</title>
              <style>
                body { font-family: Arial, sans-serif; font-size: 12pt; color: #1b1b1b; line-height: 1.5; margin: 28px; }
                h1 { font-size: 18pt; margin-bottom: 6px; }
                .meta { font-size: 9pt; color: #666; margin-bottom: 18px; }
                .content { white-space: pre-wrap; margin-bottom: 16px; }
              </style>
            </head>
            <body>
              <h1>$safeTitle</h1>
              <div class="meta">Atualizado em ${fmt.format(Date(note.updatedAt))} • Fox Launcher</div>
              ${if (note.content.isNotBlank()) "<div class=\"content\">$safeBody</div>" else ""}
              $tasksHtml
            </body>
            </html>
        """.trimIndent()
    }

    fun writeToStream(note: QuickNote, format: NoteExportFormat, out: OutputStream) {
        when (format) {
            NoteExportFormat.TXT -> out.write(toPlainText(note).toByteArray(Charsets.UTF_8))
            NoteExportFormat.DOC -> out.write(toWordHtmlDocument(note).toByteArray(Charsets.UTF_8))
            NoteExportFormat.PDF -> writePdf(note, out)
        }
    }

    private fun writePdf(note: QuickNote, out: OutputStream) {
        val doc = PdfDocument()
        try {
            val pageW = 595 // A4 em pontos (72 dpi)
            val pageH = 842
            val margin = 44
            val contentW = pageW - margin * 2
            val pages = paginateLines(toPlainText(note), contentW, pageH - margin * 2)

            pages.forEachIndexed { idx, lines ->
                val pageInfo = PdfDocument.PageInfo.Builder(pageW, pageH, idx + 1).create()
                val page = doc.startPage(pageInfo)
                drawPageText(page.canvas, lines, margin.toFloat(), margin.toFloat())
                doc.finishPage(page)
            }
            doc.writeTo(out)
        } finally {
            doc.close()
        }
    }

    fun printNote(context: Context, note: QuickNote): Boolean {
        val printManager = context.getSystemService(PrintManager::class.java) ?: return false
        val jobName = note.title.trim().ifBlank { "Nota Fox Launcher" }
        val adapter = NotePrintAdapter(context.applicationContext, note)
        printManager.print(jobName, adapter, PrintAttributes.Builder().build())
        return true
    }

    private fun buildTextPaint(): TextPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.BLACK
        textSize = 12f
    }

    private fun paginateLines(fullText: String, widthPx: Int, maxHeightPx: Int): List<List<String>> {
        val paint = buildTextPaint()
        val layout = StaticLayout.Builder.obtain(fullText, 0, fullText.length, paint, widthPx.coerceAtLeast(100))
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        val result = mutableListOf<List<String>>()
        var current = mutableListOf<String>()
        var pageStartY = 0

        for (i in 0 until layout.lineCount) {
            val lineBottom = layout.getLineBottom(i)
            if (current.isNotEmpty() && lineBottom - pageStartY > maxHeightPx) {
                result.add(current)
                current = mutableListOf()
                pageStartY = layout.getLineTop(i)
            }
            val start = layout.getLineStart(i)
            val end = layout.getLineEnd(i)
            current.add(fullText.substring(start, end).trimEnd('\n', '\r'))
        }
        if (current.isNotEmpty() || result.isEmpty()) {
            result.add(current)
        }
        return result
    }

    private fun drawPageText(canvas: Canvas, lines: List<String>, left: Float, top: Float) {
        val paint = buildTextPaint()
        val lineStep = paint.fontSpacing * 1.15f
        var y = top + paint.textSize
        for (line in lines) {
            canvas.drawText(line, left, y, paint)
            y += lineStep
        }
    }

    private fun escapeHtml(raw: String): String {
        return raw
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
    }

    private class NotePrintAdapter(
        private val context: Context,
        private val note: QuickNote,
    ) : PrintDocumentAdapter() {

        private var pdfDocument: PrintedPdfDocument? = null
        private var pagesContent: List<List<String>> = emptyList()
        private var marginPt = 42

        override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
        ) {
            if (cancellationSignal?.isCanceled == true) {
                callback.onLayoutCancelled()
                return
            }

            pdfDocument = PrintedPdfDocument(context, newAttributes)
            val media = newAttributes.mediaSize ?: PrintAttributes.MediaSize.ISO_A4
            val pageW = (media.widthMils * 72f / 1000f).toInt().coerceAtLeast(300)
            val pageH = (media.heightMils * 72f / 1000f).toInt().coerceAtLeast(400)

            pagesContent = paginateLines(
                fullText = toPlainText(note),
                widthPx = pageW - marginPt * 2,
                maxHeightPx = pageH - marginPt * 2,
            )

            val info = PrintDocumentInfo.Builder(suggestedFileName(note, NoteExportFormat.PDF))
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(pagesContent.size)
                .build()
            callback.onLayoutFinished(info, true)
        }

        override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
        ) {
            val doc = pdfDocument ?: run {
                callback.onWriteFailed("Documento de impressão indisponível.")
                return
            }
            try {
                pagesContent.forEachIndexed { idx, lines ->
                    if (cancellationSignal?.isCanceled == true) {
                        callback.onWriteCancelled()
                        return
                    }
                    val page = doc.startPage(idx)
                    drawPageText(page.canvas, lines, marginPt.toFloat(), marginPt.toFloat())
                    doc.finishPage(page)
                }
                FileOutputStream(destination.fileDescriptor).use { out ->
                    doc.writeTo(out)
                }
                callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
                callback.onWriteFailed(e.localizedMessage ?: "Erro ao gerar impressão.")
            } finally {
                doc.close()
                pdfDocument = null
            }
        }
    }
}
