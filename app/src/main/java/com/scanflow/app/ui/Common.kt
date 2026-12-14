package com.scanflow.app.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import com.scanflow.app.util.Img
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Context.findActivity(): Activity? {
    var c: Context = this
    while (c is ContextWrapper) {
        if (c is Activity) return c
        c = c.baseContext
    }
    return null
}

fun fmtDate(ms: Long): String = SimpleDateFormat("dd MMM yyyy · HH:mm", Locale("pt", "BR")).format(Date(ms))

@Composable
fun rememberBitmap(file: File, maxSide: Int, stamp: Any? = null): ImageBitmap? {
    val state = produceState<ImageBitmap?>(null, file.path, maxSide, stamp) {
        value = withContext(Dispatchers.IO) { Img.decode(file, maxSide)?.asImageBitmap() }
    }
    return state.value
}

/**
 * Scanner de documentos do Google (via Play Services): detecção automática de bordas, recorte,
 * correção de perspectiva, filtros, várias páginas e importação da galeria. Retorna () -> Unit para abrir.
 */
@Composable
fun rememberScanLauncher(onResult: (List<Uri>, Uri?) -> Unit, onError: (String) -> Unit): () -> Unit {
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { res ->
        if (res.resultCode == Activity.RESULT_OK) {
            val r = GmsDocumentScanningResult.fromActivityResultIntent(res.data)
            if (r != null) {
                val pages = r.pages?.map { it.imageUri } ?: emptyList()
                onResult(pages, r.pdf?.uri)
            }
        }
    }
    return {
        val activity = ctx.findActivity()
        if (activity == null) {
            onError("Não consegui abrir o scanner")
        } else {
            val options = GmsDocumentScannerOptions.Builder()
                .setGalleryImportAllowed(true)
                .setPageLimit(60)
                .setResultFormats(GmsDocumentScannerOptions.RESULT_FORMAT_JPEG, GmsDocumentScannerOptions.RESULT_FORMAT_PDF)
                .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
                .build()
            GmsDocumentScanning.getClient(options).getStartScanIntent(activity)
                .addOnSuccessListener { launcher.launch(IntentSenderRequest.Builder(it).build()) }
                .addOnFailureListener { onError(it.message ?: "Falha ao abrir o scanner (precisa dos Serviços do Google Play)") }
        }
    }
}

/** Markdown mínimo para as respostas do Gemini: títulos, listas e negrito. */
fun markdownToAnnotated(src: String): AnnotatedString = buildAnnotatedString {
    val lines = src.replace("\r", "").split("\n")
    lines.forEachIndexed { idx, raw ->
        var line = raw
        var heading = 0
        val h = Regex("^(#{1,6})\\s+(.*)$").find(line)
        if (h != null) {
            heading = h.groupValues[1].length
            line = h.groupValues[2]
        } else {
            val b = Regex("^(\\s*)[-*]\\s+(.*)$").find(line)
            if (b != null) line = b.groupValues[1] + "• " + b.groupValues[2]
        }
        val start = length
        val parts = line.replace("`", "").split("**")
        parts.forEachIndexed { i, p ->
            if (i % 2 == 1) withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(p) } else append(p)
        }
        if (heading > 0) {
            addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = if (heading <= 2) 18.sp else 16.sp), start, length)
        }
        if (idx < lines.lastIndex) append("\n")
    }
}

/** Logotipo desenhado em código (folha + feixo do scanner). */
@Composable
fun LogoGlyph(modifier: Modifier = Modifier, sweep: Float = 0.62f) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        val dw = w * 0.6f
        val dh = h * 0.78f
        val l = (w - dw) / 2f
        val t = (h - dh) / 2f
        drawRoundRect(Color.White, Offset(l, t), Size(dw, dh), CornerRadius(w * 0.09f))
        for (i in 0 until 4) {
            val y = t + dh * (0.2f + i * 0.13f)
            drawLine(
                Indigo.copy(alpha = 0.6f),
                Offset(l + dw * 0.14f, y),
                Offset(l + dw * (if (i == 3) 0.5f else 0.86f), y),
                strokeWidth = w * 0.03f,
                cap = StrokeCap.Round,
            )
        }
        val sy = t + dh * sweep
        drawLine(
            Teal,
            Offset(l - w * 0.08f, sy),
            Offset(l + dw + w * 0.08f, sy),
            strokeWidth = w * 0.04f,
            cap = StrokeCap.Round,
        )
    }
}
