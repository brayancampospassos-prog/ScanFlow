package com.scanflow.app.util

import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.scanflow.app.data.OcrLine
import com.scanflow.app.data.OcrPage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** OCR 100% no aparelho (ML Kit). Gratuito, funciona offline depois que o modelo é baixado. */
object Ocr {
    private val recognizer by lazy { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) }

    suspend fun recognize(file: File): OcrPage? {
        val bmp = withContext(Dispatchers.IO) { Img.decode(file, 2000) } ?: return null
        try {
            val text: Text = suspendCancellableCoroutine { c ->
                recognizer.process(InputImage.fromBitmap(bmp, 0))
                    .addOnSuccessListener { c.resume(it) }
                    .addOnFailureListener { c.resumeWithException(it) }
            }
            val lines = ArrayList<OcrLine>()
            for (block in text.textBlocks) for (line in block.lines) {
                val r = line.boundingBox ?: continue
                lines += OcrLine(line.text, r.left, r.top, r.right, r.bottom)
            }
            return OcrPage(bmp.width, bmp.height, lines)
        } finally {
            bmp.recycle()
        }
    }
}
