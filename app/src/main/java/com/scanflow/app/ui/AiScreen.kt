package com.scanflow.app.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scanflow.app.MainViewModel
import com.scanflow.app.Screen
import com.scanflow.app.ai.AI_TOOLS
import com.scanflow.app.data.ChatMsg
import com.scanflow.app.util.Share

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiScreen(vm: MainViewModel, id: String, seed: String?) {
    val doc = vm.docs.firstOrNull { it.id == id }
    if (doc == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val msgs = vm.chat(id)
    var input by remember { mutableStateOf(if (seed.isNullOrBlank()) "" else "Sobre este trecho: \"$seed\"\n") }
    val list = rememberLazyListState()

    // Enquanto a resposta chega aos poucos (streaming), a bolha de "digitando" só aparece
    // até o primeiro pedaço de texto; depois disso o texto já vai crescendo na própria bolha.
    val lastMsg = msgs.lastOrNull()
    val showDots = vm.aiLoading && lastMsg?.role != "model"

    LaunchedEffect(msgs.size, showDots, lastMsg?.text) {
        val last = msgs.size - 1 + (if (showDots) 1 else 0)
        if (last >= 0) list.scrollToItem(last)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
                title = { Text("Gemini · ${doc.title}", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                actions = {
                    if (msgs.isNotEmpty()) {
                        TextButton(onClick = { vm.clearChat(id) }, enabled = !vm.aiLoading) { Text("Limpar") }
                    }
                },
            )
        },
    ) { pad ->
        Column(Modifier.padding(pad).consumeWindowInsets(pad).imePadding().fillMaxSize()) {
            if (vm.prefs.apiKey.isBlank()) {
                Card(
                    Modifier.fillMaxWidth().padding(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Column(Modifier.padding(16.dp)) {
                        Text("A IA é opcional", style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(4.dp))
                        Text("Para usar o Gemini, cole a sua chave de API nas configurações. Todo o resto do app funciona sem ela.")
                        Spacer(Modifier.height(8.dp))
                        Button(onClick = { vm.push(Screen.Settings) }) { Text("Abrir configurações") }
                    }
                }
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(AI_TOOLS) { tool ->
                    AssistChip(
                        onClick = {
                            if (tool.kind == "title") {
                                vm.ask(id, tool.label, tool.prompt) { r ->
                                    vm.rename(id, r.trim().trim('"', '*', '#', ' ').lines().first().take(60))
                                }
                            } else {
                                vm.ask(id, tool.label, tool.prompt)
                            }
                        },
                        label = { Text(tool.label) },
                        enabled = !vm.aiLoading,
                    )
                }
            }

            if (msgs.isEmpty() && !vm.aiLoading) {
                Box(Modifier.weight(1f).fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Text(
                        "Escolha uma ferramenta acima ou pergunte qualquer coisa sobre o documento.",
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    state = list,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    items(msgs, key = { it.id }) { m ->
                        Bubble(
                            m,
                            Modifier.animateItem(),
                            onCopy = {
                                clipboard.setText(AnnotatedString(m.text))
                                vm.toast = "Copiado"
                            },
                            onSave = { vm.replaceText(id, m.text) },
                            onPdf = {
                                vm.exportPdf(m.text) { f -> Share.file(ctx, f, "${doc.title} - IA.pdf", "application/pdf") }
                            },
                        )
                    }
                    if (showDots) item(key = "loading") { TypingDots(Modifier.animateItem()) }
                }
            }

            Row(
                Modifier.fillMaxWidth().padding(12.dp),
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("Pergunte sobre o documento…") },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                )
                FilledIconButton(
                    onClick = {
                        val q = input.trim()
                        if (q.isNotEmpty()) {
                            vm.ask(id, q, q)
                            input = ""
                        }
                    },
                    enabled = input.isNotBlank() && !vm.aiLoading,
                    modifier = Modifier.size(52.dp),
                ) { Icon(Icons.AutoMirrored.Filled.Send, "Enviar") }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg, modifier: Modifier, onCopy: () -> Unit, onSave: () -> Unit, onPdf: () -> Unit) {
    val mine = m.role == "user"
    val err = m.role == "error"
    val scheme = MaterialTheme.colorScheme
    Column(modifier.fillMaxWidth(), horizontalAlignment = if (mine) Alignment.End else Alignment.Start) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 18.dp, topEnd = 18.dp,
                bottomStart = if (mine) 18.dp else 4.dp,
                bottomEnd = if (mine) 4.dp else 18.dp,
            ),
            color = when {
                mine -> scheme.primary
                err -> scheme.errorContainer
                else -> scheme.surface
            },
            contentColor = when {
                mine -> scheme.onPrimary
                err -> scheme.onErrorContainer
                else -> scheme.onSurface
            },
            tonalElevation = if (mine || err) 0.dp else 2.dp,
            modifier = Modifier.widthIn(max = 330.dp),
        ) {
            SelectionContainer {
                Text(
                    if (m.role == "model") markdownToAnnotated(m.text) else AnnotatedString(m.text),
                    Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                )
            }
        }
        if (m.role == "model") {
            Row {
                TextButton(onClick = onCopy) { Text("Copiar") }
                TextButton(onClick = onSave) { Text("Usar como texto") }
                TextButton(onClick = onPdf) { Text("PDF") }
            }
        }
    }
}

@Composable
private fun TypingDots(modifier: Modifier) {
    val t = rememberInfiniteTransition(label = "dots")
    Surface(shape = RoundedCornerShape(18.dp), tonalElevation = 2.dp, modifier = modifier) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (i in 0 until 3) {
                val a by t.animateFloat(
                    initialValue = 0.25f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        tween(600, delayMillis = i * 150, easing = LinearEasing),
                        RepeatMode.Reverse,
                    ),
                    label = "dot$i",
                )
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = a),
                    modifier = Modifier.size(8.dp),
                ) {}
            }
        }
    }
}
