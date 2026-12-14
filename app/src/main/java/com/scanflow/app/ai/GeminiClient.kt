package com.scanflow.app.ai

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class GeminiException(message: String) : Exception(message)

/** role = "user" | "model"; images = JPEGs em base64. */
data class Turn(val role: String, val text: String, val images: List<String> = emptyList())

/** Cliente mínimo da API REST do Gemini (sem dependências extras, não pesa no APK). */
class GeminiClient(private val apiKey: String, private val model: String) {

    suspend fun generate(system: String, turns: List<Turn>): String = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        for (t in merge(turns)) {
            val parts = JSONArray().put(JSONObject().put("text", t.text))
            t.images.forEach {
                parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", it)))
            }
            contents.put(JSONObject().put("role", t.role).put("parts", parts))
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${model.trim()}:generateContent")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20_000
            conn.readTimeout = 150_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("x-goog-api-key", apiKey.trim())
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val raw = stream?.bufferedReader()?.use { it.readText() } ?: ""
            if (code !in 200..299) {
                val msg = runCatching { JSONObject(raw).getJSONObject("error").getString("message") }.getOrDefault("HTTP $code")
                throw GeminiException(friendly(code, msg))
            }
            val json = JSONObject(raw)
            val cand = json.optJSONArray("candidates")?.optJSONObject(0)
            val parts = cand?.optJSONObject("content")?.optJSONArray("parts")
            val sb = StringBuilder()
            if (parts != null) for (i in 0 until parts.length()) sb.append(parts.getJSONObject(i).optString("text"))
            if (sb.isBlank()) {
                val why = cand?.optString("finishReason").takeUnless { it.isNullOrBlank() }
                    ?: json.optJSONObject("promptFeedback")?.optString("blockReason").takeUnless { it.isNullOrBlank() }
                    ?: "sem motivo informado"
                throw GeminiException("O Gemini devolveu uma resposta vazia ($why).")
            }
            sb.toString().trim()
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Mesma chamada, mas em streaming (SSE): [onChunk] recebe só o texto novo de cada pedaço,
     * então a resposta aparece na tela enquanto o Gemini ainda está gerando (muito mais rápido
     * na percepção, principalmente em respostas longas). Retorna o texto completo ao final.
     */
    suspend fun generateStream(system: String, turns: List<Turn>, onChunk: (String) -> Unit): String = withContext(Dispatchers.IO) {
        val contents = JSONArray()
        for (t in merge(turns)) {
            val parts = JSONArray().put(JSONObject().put("text", t.text))
            t.images.forEach {
                parts.put(JSONObject().put("inline_data", JSONObject().put("mime_type", "image/jpeg").put("data", it)))
            }
            contents.put(JSONObject().put("role", t.role).put("parts", parts))
        }
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents)

        val url = URL("https://generativelanguage.googleapis.com/v1beta/models/${model.trim()}:streamGenerateContent?alt=sse")
        val conn = url.openConnection() as HttpURLConnection
        try {
            conn.requestMethod = "POST"
            conn.connectTimeout = 20_000
            conn.readTimeout = 150_000
            conn.doOutput = true
            conn.setRequestProperty("Content-Type", "application/json")
            conn.setRequestProperty("Accept", "text/event-stream")
            conn.setRequestProperty("x-goog-api-key", apiKey.trim())
            conn.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }

            val code = conn.responseCode
            if (code !in 200..299) {
                val raw = conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() } ?: ""
                val msg = runCatching { JSONObject(raw).getJSONObject("error").getString("message") }.getOrDefault("HTTP $code")
                throw GeminiException(friendly(code, msg))
            }

            val full = StringBuilder()
            var finishReason: String? = null
            var blockReason: String? = null
            conn.inputStream.bufferedReader(Charsets.UTF_8).forEachLine { raw ->
                val line = raw.trim()
                if (!line.startsWith("data:")) return@forEachLine
                val payload = line.removePrefix("data:").trim()
                if (payload.isEmpty()) return@forEachLine
                val json = runCatching { JSONObject(payload) }.getOrNull() ?: return@forEachLine
                val cand = json.optJSONArray("candidates")?.optJSONObject(0)
                cand?.optString("finishReason")?.takeIf { it.isNotBlank() }?.let { finishReason = it }
                json.optJSONObject("promptFeedback")?.optString("blockReason")?.takeIf { it.isNotBlank() }?.let { blockReason = it }
                val parts = cand?.optJSONObject("content")?.optJSONArray("parts") ?: return@forEachLine
                val delta = StringBuilder()
                for (i in 0 until parts.length()) delta.append(parts.getJSONObject(i).optString("text"))
                if (delta.isNotEmpty()) {
                    full.append(delta)
                    onChunk(delta.toString())
                }
            }
            if (full.isEmpty()) {
                val why = finishReason ?: blockReason ?: "sem motivo informado"
                throw GeminiException("O Gemini devolveu uma resposta vazia ($why).")
            }
            full.toString().trim()
        } finally {
            conn.disconnect()
        }
    }

    private fun merge(turns: List<Turn>): List<Turn> {
        val out = ArrayList<Turn>()
        for (t in turns) {
            val last = out.lastOrNull()
            if (last != null && last.role == t.role) {
                out[out.lastIndex] = Turn(t.role, last.text + "\n\n" + t.text, last.images + t.images)
            } else out += t
        }
        return out
    }

    private fun friendly(code: Int, msg: String): String = when {
        code == 400 && msg.contains("API key", true) -> "Chave de API inválida. Confira em Configurações."
        code == 401 || code == 403 -> "Chave sem permissão para este modelo. Confira em Configurações."
        code == 404 -> "Modelo não encontrado. Confira o nome do modelo em Configurações."
        code == 429 -> "Limite de uso do Gemini atingido. Aguarde um pouco e tente de novo."
        code >= 500 -> "O Gemini está instável no momento. Tente novamente."
        else -> msg
    }
}
