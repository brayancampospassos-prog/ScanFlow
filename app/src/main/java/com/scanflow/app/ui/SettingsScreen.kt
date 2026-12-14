package com.scanflow.app.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.scanflow.app.MainViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(vm: MainViewModel) {
    val ctx = LocalContext.current
    var key by remember { mutableStateOf(vm.prefs.apiKey) }
    var model by remember { mutableStateOf(vm.prefs.model) }
    var useImages by remember { mutableStateOf(vm.prefs.useImages) }
    var show by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = {
                    IconButton(onClick = { vm.pop() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Voltar") }
                },
                title = { Text("Configurações") },
            )
        },
    ) { pad ->
        Column(
            Modifier.padding(pad).imePadding().fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("Gemini (opcional)", style = MaterialTheme.typography.titleMedium)
            Text(
                "Sem chave, o scanner, o OCR, a seleção de texto e os PDFs funcionam normalmente. A chave só ativa as ferramentas de IA e o chat.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            OutlinedTextField(
                value = key,
                onValueChange = { key = it },
                label = { Text("Chave de API do Gemini") },
                singleLine = true,
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                trailingIcon = { TextButton(onClick = { show = !show }) { Text(if (show) "Ocultar" else "Mostrar") } },
                modifier = Modifier.fillMaxWidth(),
            )
            TextButton(onClick = {
                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://aistudio.google.com/apikey")))
            }) { Text("Criar chave grátis no Google AI Studio") }

            OutlinedTextField(
                value = model,
                onValueChange = { model = it },
                label = { Text("Modelo") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { model = "gemini-flash-latest" }, label = { Text("Rápido (flash)") })
                AssistChip(onClick = { model = "gemini-pro-latest" }, label = { Text("Mais preciso (pro)") })
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Enviar imagens das páginas", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        "Mais preciso para tabelas e layouts. Desligado, envia só o texto do OCR (mais rápido e leve).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = useImages, onCheckedChange = { useImages = it })
            }

            Spacer(Modifier.height(4.dp))
            Button(
                onClick = {
                    vm.prefs.save(key, model, useImages)
                    vm.toast = "Configurações salvas"
                },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Salvar") }
            OutlinedButton(onClick = { vm.testKey(key, model) }, modifier = Modifier.fillMaxWidth()) { Text("Testar conexão") }

            Spacer(Modifier.height(8.dp))
            Text("Privacidade", style = MaterialTheme.typography.titleMedium)
            Text(
                "Seus documentos ficam só neste aparelho. Ao usar o Gemini, as páginas (ou o texto) são enviadas à API do Google com a sua chave. A chave fica guardada apenas aqui.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
