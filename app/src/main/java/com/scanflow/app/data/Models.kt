package com.scanflow.app.data

data class ScanDoc(
    val id: String,
    val title: String,
    val createdAt: Long,
    val updatedAt: Long,
    val pageCount: Int,
)

/** Uma linha de texto reconhecida, com a caixa (em pixels da imagem usada no OCR). */
data class OcrLine(val text: String, val l: Int, val t: Int, val r: Int, val b: Int)

data class OcrPage(val w: Int, val h: Int, val lines: List<OcrLine>)

data class ChatMsg(val role: String, val text: String, val id: Long = System.nanoTime())
