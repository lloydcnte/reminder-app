package com.rica.medtracker

import android.content.ContentValues
import android.content.Context
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint

object Pdf {
    fun save(context: Context, name: String, title: String, rows: List<List<String>>): Uri? {
        val doc = PdfDocument()
        val text = TextPaint().apply { textSize = 11f; isAntiAlias = true }
        val line = Paint().apply { style = Paint.Style.STROKE }
        val widths = if (rows[0][2] == "Stocks") listOf(130, 320, 65) else listOf(110, 285, 120)
        var number = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
        page.canvas.drawText(title, 40f, 50f, TextPaint(text).apply { textSize = 18f })
        var y = 70f
        rows.forEach { row ->
            val cells = row.mapIndexed { i, s ->
                StaticLayout.Builder.obtain(s, 0, s.length, text, widths[i] - 12).build()
            }
            val height = cells.maxOf { it.height } + 12f
            if (y + height > 800f) {
                doc.finishPage(page)
                number++
                page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, number).create())
                y = 40f
            }
            var x = 40f
            cells.forEachIndexed { i, cell ->
                page.canvas.drawRect(x, y, x + widths[i], y + height, line)
                page.canvas.save()
                page.canvas.translate(x + 6, y + 6)
                cell.draw(page.canvas)
                page.canvas.restore()
                x += widths[i]
            }
            y += height
        }
        doc.finishPage(page)
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, name)
            put(MediaStore.Downloads.MIME_TYPE, "application/pdf")
        }
        val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
        if (uri != null) context.contentResolver.openOutputStream(uri)?.use { doc.writeTo(it) }
        doc.close()
        return uri
    }
}
