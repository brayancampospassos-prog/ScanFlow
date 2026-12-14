package com.scanflow.app

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.scanflow.app.ai.GeminiClient
import com.scanflow.app.ai.SYSTEM_PROMPT
import com.scanflow.app.ai.Turn
import com.scanflow.app.data.ChatMsg
import com.scanflow.app.data.DocRepository
import com.scanflow.app.data.Prefs
import com.scanflow.app.data.ScanDoc
import com.scanflow.app.util.Img
import com.scanflow.app.util.Ocr
import com.scanflow.app.util.PdfUtil
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

sealed interface Screen {
    data object Home : Screen
    data class Doc(val id: String) : Screen
    data class Ai(val id: String, val seed: String? = null) : Screen
    data class TextEdit(val id: String) : Screen
    data object Settings : Screen
}

class MainViewModel(app: Application) : AndroidViewModel(app) {
    val repo = DocRepository(app)
    val prefs = Prefs(app)

    val stack = mutableStateListOf<Screen>(Screen.Home)
    var docs by mutableStateOf<List<ScanDoc>>(emptyList())
        private set
    var busy by mutableStateOf<String?>(null)
        private set
    var toast by mutableStateOf<String?>(null)
    var ocrVersion by mutableIntStateOf(0)
        private set
    var aiLoading by mutableStateOf(false)
        private set

    private val chats = mutableMapOf<String, SnapshotStateList<ChatMsg>>()

    // Um mutex por documento (não um só global): o OCR de um documento nunca espera o de outro,
    // só evita duas corridas de OCR simultâneas no MESMO documento.
    private val ocrMutexes = mutableMapOf<String, Mutex>()
    private val ocrMutexesLock = Any()
    private fun ocrMutexFor(id: String): Mutex =
        synchronized(ocrMutexesLock) { ocrMutexes.getOrPut(id) { Mutex() } }

    private var ctxCache: Pair<String, Turn>? = null

    init {
        viewModelScope.launch { reload() }
    }

    // ---------- navegação ----------
    fun push(s: Screen) {
        if (stack.lastOrNull() != s) stack.add(s)
    }

    fun pop() {
        if (stack.size > 1) stack.removeAt(stack.lastIndex)
    }

    private suspend fun reload() {
        docs = withContext(Dispatchers.IO) { repo.list() }
    }

    // ---------- documentos ----------
    fun onScan(pages: List<Uri>, pdf: Uri?, appendTo: String?) {
        if (pages.isEmpty()) return
        viewModelScope.launch {
            try {
                busy = "Salvando páginas…"
                val doc = withContext(Dispatchers.IO) { repo.addScan(pages, pdf, appendTo) }
                reload()
                if (appendTo == null) push(Screen.Doc(doc.id))
                busy = "Lendo texto…"
                ensureOcr(doc.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast = "Erro ao salvar o scan: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    fun importPdf(uri: Uri) {
        viewModelScope.launch {
            try {
                busy = "Importando PDF…"
                val doc = withContext(Dispatchers.IO) { repo.importPdf(uri) }
                reload()
                push(Screen.Doc(doc.id))
                busy = "Lendo texto…"
                ensureOcr(doc.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast = "Não consegui abrir o PDF: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    fun rename(id: String, title: String) {
        val t = title.trim()
        if (t.isEmpty()) return
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.loadMeta(id)?.let { repo.saveMeta(it.copy(title = t)) } }
            reload()
        }
    }

    fun deleteDoc(id: String) {
        pop()
        viewModelScope.launch {
            withContext(Dispatchers.IO) { repo.delete(id) }
            chats.remove(id)
            synchronized(ocrMutexesLock) { ocrMutexes.remove(id) }
            reload()
        }
    }

    fun deletePage(id: String, idx: Int) {
        val doc = docs.firstOrNull { it.id == id } ?: return
        if (doc.pageCount <= 1) {
            deleteDoc(id)
            return
        }
        viewModelScope.launch {
            try {
                busy = "Atualizando PDF…"
                withContext(Dispatchers.IO) { repo.deletePage(id, idx) }
                reload()
                ocrVersion++
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast = "Erro ao excluir a página: ${e.message}"
            } finally {
                busy = null
            }
        }
    }

    // ---------- OCR ----------
    /** Garante que todas as páginas tenham OCR e que o texto do documento exista. */
    suspend fun ensureOcr(id: String) {
        ocrMutexFor(id).withLock {
            withContext(Dispatchers.IO) {
                val doc = repo.loadMeta(id) ?: return@withContext
                val missing = (0 until doc.pageCount).filter { repo.loadOcr(id, it) == null }
                if (missing.isEmpty()) return@withContext
                // Processa várias páginas em paralelo (limitado aos núcleos da CPU) para ler o texto mais rápido.
                val parallelism = Runtime.getRuntime().availableProcessors().coerceIn(2, 4)
                val done = ArrayList<Pair<Int, com.scanflow.app.data.OcrPage>>()
                for (chunk in missing.chunked(parallelism)) {
                    val res = chunk.map { i ->
                        async { i to runCatching { Ocr.recognize(repo.page(id, i)) }.getOrNull() }
                    }.awaitAll()
                    for ((i, p) in res) if (p != null) done += i to p
                }
                val sb = StringBuilder(repo.loadText(id))
                for ((i, p) in done.sortedBy { it.first }) {
                    repo.saveOcr(id, i, p)
                    val t = p.lines.joinToString("\n") { it.text }
                    if (t.isNotBlank()) {
                        if (sb.isNotEmpty()) sb.append("\n\n")
                        sb.append(t)
                    }
                }
                repo.saveText(id, sb.toString())
            }
        }
        ocrVersion++
    }

    fun editLines(id: String, page: Int, idx: List<Int>, newText: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val ocr = repo.loadOcr(id, page) ?: return@withContext
                val parts = newText.split("\n")
                val oneToOne = parts.size == idx.size
                var txt = repo.loadText(id)
                val lines = ocr.lines.toMutableList()
                idx.forEachIndexed { k, i ->
                    if (i !in lines.indices) return@forEachIndexed
                    val old = lines[i].text
                    val nw = if (oneToOne) parts[k] else if (k == 0) newText else ""
                    if (old.isNotEmpty()) txt = txt.replaceFirst(old, nw)
                    lines[i] = lines[i].copy(text = nw)
                }
                repo.saveOcr(id, page, ocr.copy(lines = lines))
                repo.saveText(id, txt)
            }
            ocrVersion++
        }
    }

    fun replaceText(id: String, text: String) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                repo.backupText(id)
                repo.saveText(id, text)
            }
            ocrVersion++
            toast = "Texto do documento atualizado"
        }
    }

    fun exportPdf(text: String, onReady: (File) -> Unit) {
        viewModelScope.launch {
            try {
                val f = withContext(Dispatchers.IO) {
                    File(getApplication<Application>().cacheDir, "export.pdf").also { PdfUtil.textToPdf(text, it) }
                }
                onReady(f)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast = "Erro ao gerar o PDF: ${e.message}"
            }
        }
    }

    // ---------- Gemini ----------
    fun chat(id: String): SnapshotStateList<ChatMsg> = chats.getOrPut(id) { mutableStateListOf() }

    fun ask(id: String, label: String, prompt: String, onReply: ((String) -> Unit)? = null) {
        if (aiLoading) return
        val key = prefs.apiKey
        if (key.isBlank()) {
            toast = "Adicione sua chave do Gemini em Configurações"
            return
        }
        val list = chat(id)
        val history = list.filter { it.role == "user" || it.role == "model" }.takeLast(12).map { Turn(it.role, it.text) }
        list += ChatMsg("user", label)
        aiLoading = true
        viewModelScope.launch {
            // Índice da bolha de resposta do Gemini, criada assim que o primeiro pedaço chega.
            var replyAt = -1
            try {
                val context = buildContext(id)
                val turns = listOf(context, Turn("model", "Documento recebido. Como posso ajudar?")) + history + Turn("user", prompt)
                val acc = StringBuilder()
                val reply = GeminiClient(key, prefs.model).generateStream(SYSTEM_PROMPT, turns) { chunk ->
                    acc.append(chunk)
                    if (replyAt == -1) {
                        replyAt = list.size
                        list += ChatMsg("model", acc.toString())
                    } else if (replyAt in list.indices) {
                        // Se o chat foi limpo durante o streaming, não há mais bolha para atualizar: ignora.
                        list[replyAt] = list[replyAt].copy(text = acc.toString())
                    }
                }
                if (replyAt == -1) list += ChatMsg("model", reply)
                else if (replyAt in list.indices && list[replyAt].text != reply) list[replyAt] = list[replyAt].copy(text = reply)
                onReply?.invoke(reply)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (replyAt in list.indices) list.removeAt(replyAt)
                list += ChatMsg("error", e.message ?: "Erro desconhecido")
            } finally {
                aiLoading = false
            }
        }
    }

    fun clearChat(id: String) {
        chat(id).clear()
    }

    fun testKey(key: String, model: String) {
        if (key.isBlank()) {
            toast = "Cole a chave primeiro"
            return
        }
        viewModelScope.launch {
            try {
                busy = "Testando conexão…"
                GeminiClient(key, model.ifBlank { Prefs.DEFAULT_MODEL })
                    .generate("Responda de forma curtíssima.", listOf(Turn("user", "Responda apenas: ok")))
                toast = "Conexão com o Gemini OK ✓"
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                toast = e.message ?: "Falha na conexão"
            } finally {
                busy = null
            }
        }
    }

    private suspend fun buildContext(id: String): Turn = withContext(Dispatchers.IO) {
        val doc = repo.loadMeta(id) ?: error("Documento não encontrado")
        val useImages = prefs.useImages
        val key = "$id|${doc.updatedAt}|$useImages|${if (useImages) 0 else repo.loadText(id).length}"
        ctxCache?.let { if (it.first == key) return@withContext it.second }
        val turn = if (useImages) {
            val n = minOf(doc.pageCount, 10)
            val imgs = (0 until n).mapNotNull { Img.jpegBase64(repo.page(id, it), 1600, 80) }
            val extra = if (doc.pageCount > n) " Enviei apenas as $n primeiras páginas." else ""
            Turn("user", "Este é o documento \"${doc.title}\" (${doc.pageCount} páginas).$extra As imagens seguem em ordem.", imgs)
        } else {
            ensureOcr(id)
            val t = repo.loadText(id).take(60_000)
            Turn("user", "Este é o texto extraído (OCR) do documento \"${doc.title}\":\n\n$t")
        }
        ctxCache = key to turn
        turn
    }
}
