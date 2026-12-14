package com.scanflow.app.data

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.scanflow.app.util.PdfUtil
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/** Armazena tudo em arquivos simples dentro de filesDir/docs/<id>/. Sem banco de dados: leve e rápido. */
class DocRepository(private val ctx: Context) {
    private val root = File(ctx.filesDir, "docs").apply { mkdirs() }

    fun dir(id: String) = File(root, id)
    fun page(id: String, i: Int) = File(dir(id), "p$i.jpg")
    fun pdf(id: String) = File(dir(id), "doc.pdf")
    private fun textF(id: String) = File(dir(id), "text.txt")
    private fun ocrF(id: String, i: Int) = File(dir(id), "ocr$i.json")
    private fun metaF(id: String) = File(dir(id), "meta.json")

    fun list(): List<ScanDoc> =
        (root.listFiles() ?: emptyArray()).mapNotNull { loadMeta(it.name) }.sortedByDescending { it.updatedAt }

    fun loadMeta(id: String): ScanDoc? = runCatching {
        val j = JSONObject(metaF(id).readText())
        ScanDoc(
            j.getString("id"), j.getString("title"), j.getLong("createdAt"),
            j.optLong("updatedAt", j.getLong("createdAt")), j.getInt("pageCount")
        )
    }.getOrNull()

    fun saveMeta(d: ScanDoc) {
        dir(d.id).mkdirs()
        metaF(d.id).writeText(
            JSONObject().put("id", d.id).put("title", d.title).put("createdAt", d.createdAt)
                .put("updatedAt", d.updatedAt).put("pageCount", d.pageCount).toString()
        )
    }

    /** Cria um documento novo ou acrescenta páginas a um existente. Chamar fora da thread principal. */
    fun addScan(pages: List<Uri>, pdfUri: Uri?, appendTo: String?): ScanDoc {
        val now = System.currentTimeMillis()
        val existing = appendTo?.let { loadMeta(it) }
        val id = existing?.id ?: newId()
        dir(id).mkdirs()
        var n = existing?.pageCount ?: 0
        for (u in pages) {
            copy(u, page(id, n))
            n++
        }
        if (existing == null && pdfUri != null) copy(pdfUri, pdf(id)) else rebuildPdf(id, n)
        val doc = ScanDoc(id, existing?.title ?: defaultTitle(now), existing?.createdAt ?: now, now, n)
        saveMeta(doc)
        return doc
    }

    fun importPdf(uri: Uri): ScanDoc {
        val now = System.currentTimeMillis()
        val id = newId()
        dir(id).mkdirs()
        val n = PdfUtil.pdfToJpegs(ctx, uri, 60) { page(id, it) }
        if (n == 0) {
            dir(id).deleteRecursively()
            error("PDF vazio")
        }
        copy(uri, pdf(id))
        val name = displayName(uri)?.replace(Regex("(?i)\\.pdf$"), "")
        val doc = ScanDoc(id, name?.ifBlank { null } ?: defaultTitle(now), now, now, n)
        saveMeta(doc)
        return doc
    }

    fun deletePage(id: String, idx: Int) {
        val doc = loadMeta(id) ?: return
        // remove do texto as linhas desta página
        loadOcr(id, idx)?.let { o ->
            var txt = loadText(id)
            for (l in o.lines) if (l.text.isNotBlank()) txt = txt.replaceFirst(l.text, "")
            saveText(id, txt.replace(Regex("\n{3,}"), "\n\n").trim())
        }
        page(id, idx).delete()
        ocrF(id, idx).delete()
        for (j in idx + 1 until doc.pageCount) {
            page(id, j).renameTo(page(id, j - 1))
            val src = ocrF(id, j)
            if (src.exists()) src.renameTo(ocrF(id, j - 1))
        }
        val n = doc.pageCount - 1
        rebuildPdf(id, n)
        saveMeta(doc.copy(pageCount = n, updatedAt = System.currentTimeMillis()))
    }

    fun delete(id: String) {
        dir(id).deleteRecursively()
    }

    fun loadText(id: String): String = runCatching { textF(id).readText() }.getOrDefault("")

    fun saveText(id: String, text: String) {
        if (!dir(id).exists()) return
        textF(id).writeText(text)
    }

    fun backupText(id: String) {
        runCatching { if (textF(id).exists()) textF(id).copyTo(File(dir(id), "text_prev.txt"), overwrite = true) }
    }

    fun loadOcr(id: String, i: Int): OcrPage? = runCatching {
        val j = JSONObject(ocrF(id, i).readText())
        val arr = j.getJSONArray("lines")
        val lines = (0 until arr.length()).map {
            val o = arr.getJSONObject(it)
            OcrLine(o.getString("x"), o.getInt("l"), o.getInt("t"), o.getInt("r"), o.getInt("b"))
        }
        OcrPage(j.getInt("w"), j.getInt("h"), lines)
    }.getOrNull()

    fun saveOcr(id: String, i: Int, p: OcrPage) {
        if (!dir(id).exists()) return
        val arr = JSONArray()
        p.lines.forEach {
            arr.put(JSONObject().put("x", it.text).put("l", it.l).put("t", it.t).put("r", it.r).put("b", it.b))
        }
        ocrF(id, i).writeText(JSONObject().put("w", p.w).put("h", p.h).put("lines", arr).toString())
    }

    private fun rebuildPdf(id: String, n: Int) {
        PdfUtil.imagesToPdf((0 until n).map { page(id, it) }, pdf(id))
    }

    private fun copy(from: Uri, to: File) {
        val input = ctx.contentResolver.openInputStream(from) ?: error("Não consegui ler o arquivo")
        input.use { i -> to.outputStream().use { o -> i.copyTo(o) } }
    }

    private fun displayName(uri: Uri): String? = runCatching {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun newId() = UUID.randomUUID().toString().replace("-", "").take(12)

    private fun defaultTitle(ms: Long) =
        "Scan " + SimpleDateFormat("dd MMM HH:mm", Locale("pt", "BR")).format(Date(ms))
}
