package com.scanflow.app.data

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

class Prefs(ctx: Context) {
    private val sp = ctx.getSharedPreferences("scanflow", Context.MODE_PRIVATE)

    var apiKey by mutableStateOf(sp.getString("key", "") ?: "")
        private set
    var model by mutableStateOf(sp.getString("model", DEFAULT_MODEL) ?: DEFAULT_MODEL)
        private set
    var useImages by mutableStateOf(sp.getBoolean("images", true))
        private set

    fun save(key: String, model: String, useImages: Boolean) {
        val m = model.trim().ifBlank { DEFAULT_MODEL }
        sp.edit().putString("key", key.trim()).putString("model", m).putBoolean("images", useImages).apply()
        this.apiKey = key.trim()
        this.model = m
        this.useImages = useImages
    }

    companion object {
        const val DEFAULT_MODEL = "gemini-flash-latest"
    }
}
