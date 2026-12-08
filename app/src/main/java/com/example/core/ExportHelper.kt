package com.example.core

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

object ExportHelper {

    fun copyToClipboard(context: Context, label: String, text: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    fun writeTxtToUri(context: Context, uri: Uri, content: String): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            stream.write(content.toByteArray(Charsets.UTF_8))
        } ?: error("Unable to open output stream for TXT export.")
    }

    fun writePdfToUri(context: Context, uri: Uri, title: String, body: String): Result<Unit> = runCatching {
        val pdfDocument = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        val margin = 44f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(20, 24, 48)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(40, 44, 65)
            textSize = 11.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.GRAY
            textSize = 9f
        }

        val fullText = "$title\n\n$body"
        val staticLayout = StaticLayout.Builder
            .obtain(fullText, 0, fullText.length, bodyPaint, contentWidth)
            .setAlignment(Layout.Alignment.ALIGN_NORMAL)
            .setLineSpacing(4f, 1.15f)
            .build()

        val totalLines = staticLayout.lineCount
        var currentLine = 0
        var pageNumber = 1
        val maxContentHeight = (pageHeight - margin * 2 - 48f).toInt()

        while (currentLine < totalLines) {
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            val page = pdfDocument.startPage(pageInfo)
            val canvas = page.canvas

            var topOffset = margin
            if (pageNumber == 1) {
                canvas.drawText("Nexa AI Studio Export", margin, topOffset, titlePaint)
                topOffset += 24f
            }

            val startLineTop = staticLayout.getLineTop(currentLine)
            var lastLineOnPage = currentLine
            while (lastLineOnPage < totalLines &&
                staticLayout.getLineBottom(lastLineOnPage) - startLineTop <= maxContentHeight
            ) {
                lastLineOnPage++
            }
            if (lastLineOnPage == currentLine) {
                lastLineOnPage = currentLine + 1
            }

            canvas.save()
            canvas.translate(margin, topOffset)
            for (line in currentLine until lastLineOnPage) {
                val lineStart = staticLayout.getLineStart(line)
                val lineEnd = staticLayout.getLineEnd(line)
                val baseline = (staticLayout.getLineBaseline(line) - startLineTop).toFloat()
                canvas.drawText(fullText, lineStart, lineEnd, 0f, baseline, bodyPaint)
            }
            canvas.restore()

            canvas.drawText("Page $pageNumber", margin, pageHeight - 22f, footerPaint)
            pdfDocument.finishPage(page)
            currentLine = lastLineOnPage
            pageNumber++
        }

        context.contentResolver.openOutputStream(uri)?.use { stream ->
            pdfDocument.writeTo(stream)
        } ?: error("Unable to open output stream for PDF export.")
        pdfDocument.close()
    }

    fun writeBitmapPngToUri(context: Context, uri: Uri, bitmap: Bitmap): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { stream ->
            if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                error("Failed to compress PNG image.")
            }
        } ?: error("Unable to open output stream for PNG export.")
    }

    fun copyFileToUri(context: Context, source: File, uri: Uri): Result<Unit> = runCatching {
        context.contentResolver.openOutputStream(uri)?.use { out ->
            source.inputStream().use { input ->
                input.copyTo(out)
            }
        } ?: error("Unable to open destination stream.")
    }

    fun shareText(context: Context, subject: String, text: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share with"))
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val exportDir = File(context.cacheDir, "shared").apply { mkdirs() }
        val shareTarget = File(exportDir, file.name)
        file.copyTo(shareTarget, overwrite = true)
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            shareTarget
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun saveBitmapToTempFile(context: Context, bitmap: Bitmap, fileName: String): File {
        val dir = File(context.filesDir, "exports").apply { mkdirs() }
        val outFile = File(dir, fileName)
        FileOutputStream(outFile).use { stream ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        }
        return outFile
    }
}
