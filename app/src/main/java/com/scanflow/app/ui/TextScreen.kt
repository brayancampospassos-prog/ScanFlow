package com.scanflow.app.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import com.scanflow.app.MainViewModel
import com.scanflow.app.Screen
import com.scanflow.app.util.Share

/** Texto completo do documento (OCR), editável. Salva automaticamente ao sair. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextScreen(vm: MainViewModel, id: String) {
    val doc = vm.docs.firstOrNull { it.id == id }
    if (doc == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current

    LaunchedEffect(id) { vm.ensureOcr(id) }

    var text by remember(id, vm.ocrVersion) { mutableStateOf(vm.repo.loadText(id)) }
    val latest by rememberUpdatedState(text)
    DisposableEffect(id) {
        onDispose { vm.repo.saveText(id, latest) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
                title = { Text("Texto · ${doc.title}", maxLines = 1) },
                actions = {
                    TextButton(onClick = { vm.repo.saveText(id, text); vm.toast = "Texto salvo" }) { Text("Salvar") }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize().padding(12.dp)) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                placeholder = { Text(if (vm.busy != null) "Lendo texto…" else "Nenhum texto reconhecido neste documento.") },
            )
            Row(
                Modifier.fillMaxWidth().padding(top = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(onClick = {
                    clipboard.setText(AnnotatedString(text))
                    vm.toast = "Texto copiado"
                }) { Text("Copiar") }
                FilledTonalButton(onClick = { Share.text(ctx, text, "${doc.title}.txt") }) { Text("TXT") }
                FilledTonalButton(onClick = {
                    vm.exportPdf(text) { f -> Share.file(ctx, f, "${doc.title} (texto).pdf", "application/pdf") }
                }) { Text("PDF") }
                FilledTonalButton(onClick = {
                    vm.repo.saveText(id, text)
                    vm.push(Screen.Ai(id))
                }) { Text("Gemini") }
            }
        }
    }
}
