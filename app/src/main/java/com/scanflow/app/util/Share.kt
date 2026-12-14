package com.scanflow.app.util

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

object Share {
    /** Copia o arquivo para o cache com um nome amigável e abre a folha de compartilhamento. */
    fun file(ctx: Context, src: File, displayName: String, mime: String) {
        if (!src.exists()) return
        val dir = File(ctx.cacheDir, "share").apply { mkdirs() }
        val dot = displayName.lastIndexOf('.')
        val base = (if (dot > 0) displayName.substring(0, dot) else displayName)
            .replace(Regex("[^\\p{L}\\p{N} _-]"), "_").trim().take(60).ifBlank { "documento" }
        val ext = if (dot > 0) displayName.substring(dot) else ""
        val out = File(dir, base + ext)
        src.copyTo(out, overwrite = true)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", out)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = mime
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Compartilhar"))
    }

    fun text(ctx: Context, content: String, displayName: String) {
        val tmp = File(ctx.cacheDir, "tmp_share.txt")
        tmp.writeText(content)
        file(ctx, tmp, displayName, "text/plain")
    }
}
