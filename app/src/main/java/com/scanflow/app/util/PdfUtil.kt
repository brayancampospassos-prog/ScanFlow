package com.scanflow.app.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.text.StaticLayout
import android.text.TextPaint
import java.io.File
import java.io.FileOutputStream
import kotlin.math.min
import kotlin.math.roundToInt

object PdfUtil {

    fun imagesToPdf(images: List<File>, out: File) {
        val doc = PdfDocument()
        var n = 0
        for (f in images) {
            val bmp = Img.decode(f, 2000) ?: continue
            n++
            val w = 595
            val h = (595f * bmp.height / bmp.width).roundToInt().coerceAtLeast(1)
            val page = doc.startPage(PdfDocument.PageInfo.Builder(w, h, n).create())
            page.canvas.drawBitmap(bmp, null, Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG))
            doc.finishPage(page)
            bmp.recycle()
        }
        if (n > 0) FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
    }

    /** Renderiza as páginas de um PDF como JPEG. Retorna quantas páginas foram importadas. */
    fun pdfToJpegs(ctx: Context, uri: Uri, maxPages: Int, outFile: (Int) -> File): Int {
        val pfd = ctx.contentResolver.openFileDescriptor(uri, "r") ?: return 0
        pfd.use { fd ->
            val renderer = PdfRenderer(fd)
            try {
                val count = min(renderer.pageCount, maxPages)
                for (i in 0 until count) {
                    val p = renderer.openPage(i)
                    try {
                        val scale = 1600f / p.width
                        val bmp = Bitmap.createBitmap(1600, (p.height * scale).roundToInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        p.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(outFile(i)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
                        bmp.recycle()
                    } finally {
                        p.close()
                    }
                }
                return count
            } finally {
                renderer.close()
            }
        }
    }

    /** Gera um PDF A4 só com texto (editável/pesquisável), paginando automaticamente. */
    fun textToPdf(markdown: String, out: File) {
        val text = stripMd(markdown).ifBlank { " " }
        val pw = 595
        val ph = 842
        val m = 48
        val width = pw - 2 * m
        val avail = ph - 2 * m
        val paint = TextPaint().apply {
            color = Color.BLACK
            textSize = 12f
            isAntiAlias = true
        }
        val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
            .setLineSpacing(0f, 1.25f).build()
        val doc = PdfDocument()
        var line = 0
        var pageNo = 1
        while (line < layout.lineCount) {
            val top = layout.getLineTop(line)
            var end = line
            while (end < layout.lineCount && layout.getLineBottom(end) - top <= avail) end++
            if (end == line) end = line + 1
            val page = doc.startPage(PdfDocument.PageInfo.Builder(pw, ph, pageNo).create())
            val c = page.canvas
            c.save()
            c.translate(m.toFloat(), m.toFloat())
            c.clipRect(0f, 0f, width.toFloat(), (layout.getLineBottom(end - 1) - top).toFloat())
            c.translate(0f, -top.toFloat())
            layout.draw(c)
            c.restore()
            doc.finishPage(page)
            line = end
            pageNo++
        }
        FileOutputStream(out).use { doc.writeTo(it) }
        doc.close()
    }

    private fun stripMd(s: String): String = s
        .replace("**", "")
        .replace("`", "")
        .lines()
        .joinToString("\n") { l ->
            val h = Regex("^#{1,6}\\s+(.*)$").find(l)
            when {
                h != null -> h.groupValues[1].uppercase()
                Regex("^\\s*[-*]\\s+.*").matches(l) -> l.replaceFirst(Regex("^(\\s*)[-*]\\s+"), "$1• ")
                else -> l
            }
        }
}
