package space.jacksonmonteiro.ourspace.features.lists.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.presentation.components.*
import space.jacksonmonteiro.ourspace.common.time.todayIn
import space.jacksonmonteiro.ourspace.features.lists.domain.*

/** Lista as listas de um espaço e permite abrir, criar ou retomar uma exclusão. */
@Composable
internal fun ListsScreen(spaceId: String, timeZone: String, model: ListsViewModel, onOpen: (String) -> Unit) {
    val repository = model.repository
    val lists by remember(spaceId) { repository.lists(spaceId) }.read()
    val pending by remember(spaceId) { repository.pendingListDeletions(spaceId) }.read()
    val operation by model.operations.collectAsStateWithLifecycle()
    var today by remember(spaceId, timeZone) { mutableStateOf(todayIn(timeZone)) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(spaceId, timeZone) {
        while (true) {
            delay(60_000)
            today = todayIn(timeZone)
        }
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Box(Modifier.widthIn(max = 800.dp).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, top = 16.dp, end = 20.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    Text("Listas", style = MaterialTheme.typography.titleMedium)
                    ReadMessage(lists)
                    ReadMessage(pending)
                }
                val deletions = (pending as? ReadState.Ready)?.value.orEmpty()
                if (deletions.isNotEmpty()) {
                    item { Text("Exclusões pendentes", style = MaterialTheme.typography.titleSmall) }
                    items(deletions, key = { "deleting-${it.id}" }) { deletion ->
                        OutlinedCard(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Row(
                                Modifier.fillMaxWidth().padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(deletion.title, Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
                                androidx.compose.material3.TextButton(
                                    enabled = !operation.busy,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                    onClick = { model.resumeListDeletion(spaceId, deletion.id) },
                                ) { Text("Retomar") }
                            }
                        }
                    }
                }
                val available = (lists as? ReadState.Ready)?.value
                if (available != null) {
                    if (available.isEmpty()) item { EmptyStateCard("Ainda não há listas neste espaço.") }
                    items(available, key = { it.id }) { list ->
                        ListSummaryCard(list, spaceId, today, repository) { onOpen(list.id) }
                    }
                }
            }
            AppCreateButton(
                label = "Criar lista",
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp),
            ) {
                model.clearError()
                creating = true
            }
        }
    }

    if (creating) FormDialog(
        title = "Criar lista",
        fields = listOf("Título" to ""),
        operation = operation,
        onDismiss = { creating = false },
    ) { fields ->
        model.createList(spaceId, fields[0]) { id ->
            creating = false
            onOpen(id)
        }
    }
}

/** Resume uma lista com a contagem de tarefas pendentes na data do espaço. */
@Composable
private fun ListSummaryCard(
    list: SpaceList,
    spaceId: String,
    today: String,
    repository: space.jacksonmonteiro.ourspace.features.lists.domain.ListRepository,
    onOpen: () -> Unit,
) {
    val tasks by remember(spaceId, list.id, repository) { repository.tasks(spaceId, list.id) }.read()
    val subtitle = when (tasks) {
        ReadState.Loading -> "Carregando itens…"
        ReadState.Offline -> "Itens indisponíveis sem conexão"
        ReadState.Denied -> "Acesso aos itens indisponível"
        ReadState.Failed -> "Não foi possível carregar os itens"
        is ReadState.Ready -> {
            val count = (tasks as ReadState.Ready).value.count { !it.isCompletedOn(today) }
            "$count ${if (count == 1) "pendente" else "pendentes"}"
        }
    }
    OutlinedCard(
        onClick = onOpen,
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CardMark("≡")
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                Text(list.title, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 26.sp)
        }
    }
}
