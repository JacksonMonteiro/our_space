package space.jacksonmonteiro.ourspace.features.timers.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import space.jacksonmonteiro.ourspace.features.timers.domain.*
import space.jacksonmonteiro.ourspace.common.presentation.components.HomeSymbol

/** Exibe a lista aprovada no Penpot usando as durações e estados da sessão. */
@Composable
internal fun TimersScreen(
    state: TimersUiState,
    onAction: (ITimerAction) -> Unit,
    onGrant: (TimerAccessEnum) -> Unit,
    onCreate: () -> Unit,
    onLogout: () -> Unit,
) {
    var deleting by remember { mutableStateOf<Timer?>(null) }
    val colors = MaterialTheme.colorScheme
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { onAction(ITimerAction.Refresh) }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
        ) {
            item {
                Row(Modifier.fillMaxWidth().heightIn(min = 48.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(shape = RoundedCornerShape(10.dp), color = colors.primaryContainer) {
                        Box(Modifier.size(32.dp), contentAlignment = Alignment.Center) { HomeSymbol(colors.primary) }
                    }
                    Text("Meu Espaço", Modifier.padding(start = 12.dp).weight(1f),
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    TextButton(onClick = onLogout) { Text("Sair") }
                }
                Spacer(Modifier.height(12.dp))
                Text("Temporizadores", fontSize = 30.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(12.dp))
                Text("Contagens salvas neste aparelho.", color = colors.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(22.dp))
                Button(
                    onClick = onCreate,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                    shape = RoundedCornerShape(16.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.align(Alignment.CenterStart).size(24.dp)) {
                            val inset = 5.dp.toPx()
                            drawLine(colors.onPrimary, Offset(inset, center.y), Offset(size.width - inset, center.y), 2.dp.toPx())
                            drawLine(colors.onPrimary, Offset(center.x, inset), Offset(center.x, size.height - inset), 2.dp.toPx())
                        }
                        Text("Criar temporizador", Modifier.padding(horizontal = 28.dp), fontWeight = FontWeight.Bold)
                    }
                }
            }
            if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
            state.error?.let { error ->
                item {
                    Text(error, color = colors.error)
                    TextButton(onClick = { onAction(ITimerAction.Refresh) }) { Text("Tentar novamente") }
                }
            }
            if (state.access != TimerAccessEnum.Ready) item {
                Text(
                    if (state.access == TimerAccessEnum.ExactAlarms) "Permita alarmes e lembretes para iniciar a contagem."
                    else "Permita notificações para receber e parar o alarme.",
                )
                TextButton(onClick = { onGrant(state.access) }) { Text("Abrir configurações") }
            }
            if (state.ringingIds.isNotEmpty()) item {
                Text("Alarme de temporizador")
                Button(onClick = { onAction(ITimerAction.StopSound) }) { Text("Parar") }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Seus temporizadores", Modifier.weight(1f),
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    TimerBadge(state.timers.size.toString(), emphasized = true, minWidth = 40.dp)
                }
                if (!state.loading && state.timers.isEmpty()) {
                    Text("Nenhum temporizador salvo.", Modifier.padding(top = 12.dp), color = colors.onSurfaceVariant)
                }
            }
            items(state.timers, key = { it.id }) { timer ->
                TimerCard(timer, state.nowMs, timer.id in state.ringingIds, onAction) { deleting = timer }
            }
        }
    }
    deleting?.let { timer ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Excluir temporizador?") },
            text = { Text(timer.name.ifBlank { timerTime(timer.durationMs) }) },
            confirmButton = {
                TextButton(onClick = { onAction(ITimerAction.Delete(timer.id)); deleting = null }) { Text("Excluir") }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancelar") } },
        )
    }
}

/** Mostra saldo, progresso e a ação disponível para a fase atual da contagem. */
@Composable
private fun TimerCard(timer: Timer, nowMs: Long, ringing: Boolean, onAction: (ITimerAction) -> Unit, onDelete: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val remaining = timer.remainingAt(nowMs)
    val complete = ringing || remaining <= 0
    val running = timer.deadlineMs != null && !complete
    val paused = !complete && !running && remaining < timer.durationMs
    val progress = (remaining.toFloat() / timer.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    val status = when {
        complete -> "CONCLUÍDO"
        running -> "EM ANDAMENTO"
        paused -> "PAUSADO"
        else -> "PRONTO"
    }
    val shape = RoundedCornerShape(12.dp)
    OutlinedCard(
        Modifier.fillMaxWidth(), shape = shape,
        colors = CardDefaults.outlinedCardColors(containerColor = colors.surfaceContainer),
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(timer.name.ifBlank { "Temporizador de ${timerTime(timer.durationMs)}" }, Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                TimerBadge(status, emphasized = running, minWidth = if (running) 118.dp else 78.dp)
            }
            Text(timerTime(remaining), Modifier.padding(top = 4.dp), fontSize = 42.sp,
                lineHeight = 52.sp, fontWeight = FontWeight.Medium)
            Spacer(Modifier.height(6.dp))
            Box(Modifier.fillMaxWidth().height(4.dp).background(Color(0xFF3B3B47), RoundedCornerShape(2.dp))
                .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) }) {
                Box(Modifier.fillMaxWidth(progress).fillMaxHeight().background(
                    if (running) colors.primary else colors.outline, RoundedCornerShape(2.dp),
                ))
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { onAction(if (running) ITimerAction.Pause(timer.id) else ITimerAction.Start(timer.id)) },
                    enabled = timer.deadlineMs == null || running,
                    modifier = Modifier.weight(110f).heightIn(min = 48.dp), shape = shape,
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                ) { Text(if (running) "Pausar" else if (paused) "Retomar" else "Iniciar", fontWeight = FontWeight.Bold) }
                OutlinedButton(
                    onClick = { onAction(ITimerAction.Reset(timer.id)) },
                    modifier = Modifier.weight(132f).heightIn(min = 48.dp), shape = shape,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 8.dp),
                ) { Text("Reiniciar", color = colors.onSurface, fontSize = 13.sp) }
                OutlinedButton(
                    onClick = onDelete, modifier = Modifier.width(60.dp).heightIn(min = 48.dp), shape = shape,
                    border = BorderStroke(1.dp, colors.outlineVariant),
                    contentPadding = PaddingValues(horizontal = 2.dp, vertical = 8.dp),
                ) { Text("Excluir", color = Color(0xFFFFA8B8), fontSize = 12.sp) }
            }
        }
    }
}

/** Identifica estados e totais com rótulos visíveis em cápsulas. */
@Composable
private fun TimerBadge(label: String, emphasized: Boolean, minWidth: Dp) {
    val colors = MaterialTheme.colorScheme
    Surface(shape = RoundedCornerShape(50), color = if (emphasized) colors.primaryContainer else colors.secondaryContainer) {
        Box(Modifier.widthIn(min = minWidth).heightIn(min = 24.dp).padding(horizontal = 8.dp),
            contentAlignment = Alignment.Center) {
            Text(label, color = if (emphasized) colors.primary else colors.onSurfaceVariant,
                fontSize = if (minWidth == 40.dp) 12.sp else 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

/** Converte milissegundos em horas, minutos e segundos visíveis. */
private fun timerTime(ms: Long): String {
    val seconds = (ms + 999) / 1000
    return listOf(seconds / 3600, seconds / 60 % 60, seconds % 60)
        .joinToString(":") { it.toString().padStart(2, '0') }
}
