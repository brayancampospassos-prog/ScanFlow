package com.scanflow.app.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.scanflow.app.MainViewModel
import com.scanflow.app.Screen
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun ScanFlowApp(vm: MainViewModel) {
    var splash by rememberSaveable { mutableStateOf(true) }
    val snack = remember { SnackbarHostState() }
    val screen = vm.stack.last()

    BackHandler(enabled = vm.stack.size > 1) { vm.pop() }
    LaunchedEffect(vm.toast) {
        val m = vm.toast
        if (m != null) {
            snack.showSnackbar(m)
            vm.toast = null
        }
    }

    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        AnimatedContent(
            targetState = screen,
            transitionSpec = {
                (fadeIn(tween(220)) + slideInHorizontally(tween(260)) { it / 12 }) togetherWith fadeOut(tween(140))
            },
            label = "nav",
        ) { s ->
            when (s) {
                Screen.Home -> HomeScreen(vm)
                is Screen.Doc -> DocScreen(vm, s.id)
                is Screen.Ai -> AiScreen(vm, s.id, s.seed)
                is Screen.TextEdit -> TextScreen(vm, s.id)
                Screen.Settings -> SettingsScreen(vm)
            }
        }

        // Indicador flutuante de progresso (salvando, lendo texto, etc.)
        AnimatedVisibility(
            visible = vm.busy != null,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 8.dp),
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
        ) {
            Surface(shape = CircleShape, tonalElevation = 6.dp, shadowElevation = 6.dp) {
                Row(Modifier.padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(vm.busy ?: "", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        SnackbarHost(snack, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 88.dp))

        if (splash) Splash { splash = false }
    }
}

@Composable
private fun Splash(onDone: () -> Unit) {
    val scale = remember { Animatable(0.55f) }
    val sweep = remember { Animatable(0.05f) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        launch { scale.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 220f)) }
        sweep.animateTo(0.95f, tween(750, easing = FastOutSlowInEasing))
        delay(120)
        fade.animateTo(0f, tween(320))
        onDone()
    }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer { alpha = fade.value }
            .background(Brush.linearGradient(listOf(Color(0xFF6C63FF), Color(0xFF19C3A6))))
            .pointerInput(Unit) {},
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            LogoGlyph(Modifier.size(132.dp).scale(scale.value), sweep.value)
            Spacer(Modifier.height(16.dp))
            Text("ScanFlow", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.ExtraBold)
            Text("Scanner inteligente com Gemini", color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
        }
    }
}
