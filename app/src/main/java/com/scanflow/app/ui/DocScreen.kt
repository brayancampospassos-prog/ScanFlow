package com.scanflow.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scanflow.app.MainViewModel
import com.scanflow.app.Screen
import com.scanflow.app.data.OcrPage
import com.scanflow.app.util.Share
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DocScreen(vm: MainViewModel, id: String) {
    val doc = vm.docs.firstOrNull { it.id == id }
    if (doc == null) {
        LaunchedEffect(Unit) { vm.pop() }
        return
    }
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val pager = rememberPagerState(pageCount = { doc.pageCount })

    var overlay by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf(setOf<Int>()) }
    var menu by remember { mutableStateOf(false) }
    var showRename by remember { mutableStateOf(false) }
    var showDeleteDoc by remember { mutableStateOf(false) }
    var showDeletePage by remember { mutableStateOf(false) }
    var showEdit by remember { mutableStateOf(false) }

    LaunchedEffect(pager.currentPage) { selected = emptySet() }
    LaunchedEffect(id, doc.pageCount) { vm.ensureOcr(id) }

    val ocr by produceState<OcrPage?>(null, id, pager.currentPage, vm.ocrVersion, doc.updatedAt) {
        value = withContext(Dispatchers.IO) { vm.repo.loadOcr(id, pager.currentPage) }
    }

    val scanMore = rememberScanLauncher(
        onResult = { pages, pdf -> vm.onScan(pages, pdf, id) },
        onError = { vm.toast = it },
    )

    fun selectedText(): String {
        val o = ocr ?: return ""
        return selected.sorted().filter { it in o.lines.indices }.joinToString("\n") { o.lines[it].text }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
                title = {
                    Text(
                        doc.title,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.clickable { showRename = true },
                    )
                },
                actions = {
                    IconButton(onClick = { scanMore() }) { Icon(Icons.Default.Add, "Adicionar páginas") }
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "Mais") }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Renomear") }, onClick = { menu = false; showRename = true })
                            DropdownMenuItem(text = { Text("Compartilhar PDF") }, onClick = {
                                menu = false
                                Share.file(ctx, vm.repo.pdf(id), "${doc.title}.pdf", "application/pdf")
                            })
                            DropdownMenuItem(text = { Text("Compartilhar texto (.txt)") }, onClick = {
                                menu = false
                                Share.text(ctx, vm.repo.loadText(id), "${doc.title}.txt")
                            })
                            DropdownMenuItem(text = { Text("Exportar texto em PDF") }, onClick = {
                                menu = false
                                vm.exportPdf(vm.repo.loadText(id)) { f ->
                                    Share.file(ctx, f, "${doc.title} (texto).pdf", "application/pdf")
                                }
                            })
                            DropdownMenuItem(
                                text = { Text("Excluir página ${pager.currentPage + 1}") },
                                onClick = { menu = false; showDeletePage = true },
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir documento", color = MaterialTheme.colorScheme.error) },
                                onClick = { menu = false; showDeleteDoc = true },
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                Column(Modifier.navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp)) {
                    AnimatedVisibility(
                        visible = selected.isNotEmpty(),
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Row(
                            Modifier.fillMaxWidth().padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            AssistChip(onClick = {
                                clipboard.setText(AnnotatedString(selectedText()))
                                vm.toast = "Texto copiado"
                            }, label = { Text("Copiar (${selected.size})") })
                            AssistChip(onClick = { showEdit = true }, label = { Text("Editar") })
                            AssistChip(onClick = { vm.push(Screen.Ai(id, selectedText())) }, label = { Text("Perguntar à IA") })
                            AssistChip(onClick = { selected = emptySet() }, label = { Text("Limpar") })
                        }
                    }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        BottomAction("Selecionar", Icons.Default.Create, overlay) { overlay = !overlay; selected = emptySet() }
                        BottomAction("Texto", Icons.Default.Edit, false) { vm.push(Screen.TextEdit(id)) }
                        BottomAction("PDF", Icons.Default.Share, false) {
                            Share.file(ctx, vm.repo.pdf(id), "${doc.title}.pdf", "application/pdf")
                        }
                        BottomAction("Gemini", Icons.Default.Star, false) { vm.push(Screen.Ai(id)) }
                    }
                }
            }
        },
    ) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            HorizontalPager(state = pager, modifier = Modifier.weight(1f).fillMaxWidth()) { p ->
                PageView(
                    file = vm.repo.page(id, p),
                    stamp = doc.updatedAt,
                    ocr = if (p == pager.currentPage) ocr else null,
                    overlay = overlay,
                    selected = if (p == pager.currentPage) selected else emptySet(),
                    onToggle = { i -> selected = if (i in selected) selected - i else selected + i },
                )
            }
            Text(
                text = "Página ${pager.currentPage + 1} de ${doc.pageCount}" +
                    if (overlay) (if (ocr == null) " · lendo texto…" else " · toque nas linhas para selecionar") else "",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 6.dp),
            )
        }
    }

    if (showRename) {
        var t by remember { mutableStateOf(doc.title) }
        AlertDialog(
            onDismissRequest = { showRename = false },
            title = { Text("Renomear") },
            text = { OutlinedTextField(value = t, onValueChange = { t = it }, singleLine = true, modifier = Modifier.fillMaxWidth()) },
            confirmButton = { TextButton(onClick = { vm.rename(id, t); showRename = false }) { Text("Salvar") } },
            dismissButton = { TextButton(onClick = { showRename = false }) { Text("Cancelar") } },
        )
    }
    if (showDeleteDoc) {
        AlertDialog(
            onDismissRequest = { showDeleteDoc = false },
            title = { Text("Excluir documento?") },
            text = { Text("Todas as páginas, o PDF e o texto serão apagados do aparelho.") },
            confirmButton = { TextButton(onClick = { showDeleteDoc = false; vm.deleteDoc(id) }) { Text("Excluir") } },
            dismissButton = { TextButton(onClick = { showDeleteDoc = false }) { Text("Cancelar") } },
        )
    }
    if (showDeletePage) {
        AlertDialog(
            onDismissRequest = { showDeletePage = false },
            title = { Text("Excluir página ${pager.currentPage + 1}?") },
            text = { Text("O PDF será refeito sem esta página.") },
            confirmButton = {
                TextButton(onClick = { showDeletePage = false; vm.deletePage(id, pager.currentPage) }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { showDeletePage = false }) { Text("Cancelar") } },
        )
    }
    if (showEdit) {
        var t by remember { mutableStateOf(selectedText()) }
        AlertDialog(
            onDismissRequest = { showEdit = false },
            title = { Text("Editar texto selecionado") },
            text = {
                OutlinedTextField(value = t, onValueChange = { t = it }, minLines = 3, maxLines = 10, modifier = Modifier.fillMaxWidth())
            },
            confirmButton = {
                TextButton(onClick = {
                    vm.editLines(id, pager.currentPage, selected.sorted(), t)
                    selected = emptySet()
                    showEdit = false
                }) { Text("Aplicar") }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        clipboard.setText(AnnotatedString(t))
                        vm.toast = "Texto copiado"
                    }) { Text("Copiar") }
                    TextButton(onClick = { showEdit = false }) { Text("Cancelar") }
                }
            },
        )
    }
}

@Composable
private fun BottomAction(label: String, icon: ImageVector, active: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(
        if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        label = "tint",
    )
    Column(
        Modifier.clip(RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = tint)
        Spacer(Modifier.height(2.dp))
        Text(label, style = MaterialTheme.typography.labelSmall, color = tint)
    }
}

@Composable
private fun PageView(
    file: File,
    stamp: Any,
    ocr: OcrPage?,
    overlay: Boolean,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
) {
    val bmp = rememberBitmap(file, 1600, stamp)
    val toggle by rememberUpdatedState(onToggle)
    val primary = MaterialTheme.colorScheme.primary
    Box(Modifier.fillMaxSize().padding(12.dp), contentAlignment = Alignment.Center) {
        if (bmp == null) {
            CircularProgressIndicator()
        } else {
            Box(
                Modifier.aspectRatio(bmp.width.toFloat() / bmp.height.toFloat())
                    .shadow(6.dp, RoundedCornerShape(6.dp))
                    .clip(RoundedCornerShape(6.dp)),
            ) {
                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
                if (overlay && ocr != null && ocr.w > 0) {
                    Canvas(
                        Modifier.fillMaxSize().pointerInput(ocr) {
                            detectTapGestures { pos ->
                                val s = size.width.toFloat() / ocr.w
                                var best = -1
                                var bestArea = Float.MAX_VALUE
                                ocr.lines.forEachIndexed { i, l ->
                                    val slop = 8f
                                    if (pos.x >= l.l * s - slop && pos.x <= l.r * s + slop &&
                                        pos.y >= l.t * s - slop && pos.y <= l.b * s + slop
                                    ) {
                                        val area = (l.r - l.l).toFloat() * (l.b - l.t)
                                        if (area < bestArea) {
                                            bestArea = area
                                            best = i
                                        }
                                    }
                                }
                                if (best >= 0) toggle(best)
                            }
                        },
                    ) {
                        val s = size.width / ocr.w
                        ocr.lines.forEachIndexed { i, l ->
                            if (l.text.isBlank()) return@forEachIndexed
                            val tl = Offset(l.l * s, l.t * s)
                            val sz = Size((l.r - l.l) * s, (l.b - l.t) * s)
                            if (i in selected) {
                                drawRect(primary.copy(alpha = 0.35f), tl, sz)
                                drawRect(primary, tl, sz, style = Stroke(width = 3f))
                            } else {
                                drawRect(primary.copy(alpha = 0.55f), tl, sz, style = Stroke(width = 1.5f))
                            }
                        }
                    }
                }
            }
        }
    }
}
