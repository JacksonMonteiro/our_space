package space.jacksonmonteiro.ourspace.features.spaces.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.presentation.OperationState
import space.jacksonmonteiro.ourspace.common.presentation.components.*
import space.jacksonmonteiro.ourspace.common.time.deviceTimeZone
import space.jacksonmonteiro.ourspace.features.spaces.domain.*


/** Apresenta os espaços da sessão, seus totais de listas e o fluxo de convites. */
@Composable
internal fun SpacesScreen(
    uid: String, model: SpaceViewModel, onOpen: (String) -> Unit,
    onInvite: (String) -> Unit, onLogout: () -> Unit,
    pendingInvite: String?, clearInvite: () -> Unit,
    listCount: (String) -> Flow<ReadState<Int>>,
) {
    val repository = model.repository
    val spaces by remember(uid) { repository.spaces(uid) }.read()
    val operation by model.operations.collectAsStateWithLifecycle()
    var pinDialog by remember(pendingInvite) { mutableStateOf(false) }
    var creating by remember { mutableStateOf(false) }
    var enteringInvite by remember { mutableStateOf(false) }
    var invalidInvite by remember { mutableStateOf(false) }
    val inviteFlow = remember(pendingInvite, repository) { pendingInvite?.let(repository::invite) }
    val inviteStatus = inviteFlow?.read()?.value
    val invite = (inviteStatus as? ReadState.Ready)?.value
    val existingSpace = (spaces as? ReadState.Ready)?.value?.firstOrNull { it.id == invite?.spaceId }
    val canEnter = existingSpace != null || invite?.available == true

    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier
                .widthIn(max = 680.dp)
                .fillMaxHeight()
                .align(Alignment.TopCenter),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 112.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                item {
                    DashboardHeader(onLogout)
                    Text("Meus espaços", Modifier.padding(top = 24.dp), style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "Escolha um espaço para ver suas listas.",
                        Modifier.padding(top = 4.dp),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        "Seus espaços",
                        Modifier.padding(top = 24.dp, bottom = 4.dp),
                        style = MaterialTheme.typography.titleMedium,
                    )
                    ReadMessage(spaces)
                }
                if (pendingInvite != null) item {
                    InviteSummaryCard(
                        existingSpace = existingSpace,
                        inviteStatus = inviteStatus,
                        canEnter = canEnter,
                        busy = operation.busy,
                        onEnter = {
                            if (existingSpace != null) {
                                clearInvite()
                                onOpen(existingSpace.id)
                            } else {
                                model.clearError()
                                pinDialog = true
                            }
                        },
                        onDismiss = clearInvite,
                    )
                }
                val available = (spaces as? ReadState.Ready)?.value
                if (available != null) {
                    if (available.isEmpty()) item {
                        EmptyStateCard("Você ainda não participa de nenhum espaço.")
                    }
                    items(available, key = { it.id }) { space ->
                        SpaceSummaryCard(space, listCount) { onOpen(space.id) }
                    }
                    item {
                        OutlinedButton(
                            onClick = { enteringInvite = true; invalidInvite = false },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Text("↗", Modifier.padding(end = 12.dp), color = MaterialTheme.colorScheme.primary)
                            Text("Usar link de convite")
                        }
                    }
                }
            }
            AppCreateButton(
                label = "Criar espaço",
                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp),
            ) { model.clearError(); creating = true }
        }
    }

    if (pinDialog && pendingInvite != null) {
        InviteDialog(operation, onDismiss = { pinDialog = false }) { pin ->
            model.acceptInvite(uid, pendingInvite, pin) { id ->
                clearInvite()
                onOpen(id)
            }
        }
    }
    if (enteringInvite) {
        FormDialog("Usar convite", listOf("Link" to ""), OperationState(
            error = if (invalidInvite) "Informe um link de convite válido." else null,
        ), onDismiss = { enteringInvite = false }) { values ->
            val link = values[0].trim()
            val token = link.removePrefix("ourspace://invite/")
            if (token == link || !Regex("[A-Za-z0-9_-]{43}").matches(token)) invalidInvite = true
            else {
                enteringInvite = false
                onInvite(token)
            }
        }
    }
    if (creating) {
        val zone = remember { deviceTimeZone() }
        FormDialog("Criar espaço", listOf("Nome" to "", "PIN de seis dígitos" to ""), operation,
            onDismiss = { creating = false }, secretField = 1) { fields ->
            model.createSpace(uid, fields[0], fields[1], zone) { id ->
                creating = false
                onOpen(id)
            }
        }
    }
}

/** Identifica o produto e mantém a saída da sessão acessível no cabeçalho. */
@Composable
private fun DashboardHeader(onLogout: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            modifier = Modifier.size(36.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text("M", color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold)
            }
        }
        Text(
            "Meu Espaço",
            Modifier.padding(start = 12.dp).weight(1f),
            style = MaterialTheme.typography.titleMedium,
        )
        TextButton(onClick = onLogout) { Text("Sair") }
    }
}

/** Exibe um espaço com a quantidade de listas ativas confirmada pelo repositório. */
@Composable
private fun SpaceSummaryCard(space: Space, listCount: (String) -> Flow<ReadState<Int>>, onOpen: () -> Unit) {
    val lists by remember(space.id, listCount) { listCount(space.id) }.read()
    val subtitle = when (lists) {
        ReadState.Loading -> "Carregando listas…"
        ReadState.Offline -> "Listas indisponíveis sem conexão"
        ReadState.Denied -> "Acesso às listas indisponível"
        ReadState.Failed -> "Não foi possível carregar as listas"
        is ReadState.Ready -> {
            val count = (lists as ReadState.Ready).value
            "$count ${if (count == 1) "lista" else "listas"}"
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
            CardMark("⌂")
            Column(Modifier.weight(1f).padding(start = 16.dp, end = 8.dp)) {
                Text(space.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 26.sp)
        }
    }
}

/** Apresenta um convite pendente com seus estados de leitura e ações existentes. */
@Composable
private fun InviteSummaryCard(
    existingSpace: Space?, inviteStatus: ReadState<SpaceInvite>?, canEnter: Boolean,
    busy: Boolean, onEnter: () -> Unit, onDismiss: () -> Unit,
) {
    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Convite pendente", style = MaterialTheme.typography.titleMedium)
            when {
                existingSpace != null -> Text(existingSpace.name)
                inviteStatus == ReadState.Loading -> LinearProgressIndicator(Modifier.fillMaxWidth())
                inviteStatus == ReadState.Offline -> Text("Conecte-se para conferir o convite.")
                !canEnter -> Text("Este convite está indisponível.")
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(enabled = canEnter && !busy, onClick = onEnter) { Text("Entrar") }
                TextButton(enabled = !busy, onClick = onDismiss) { Text("Dispensar") }
            }
        }
    }
}

/** Recolhe o PIN sem armazená-lo no estado da navegação. */
@Composable
internal fun InviteDialog(operation: OperationState, onDismiss: () -> Unit, onAccept: (String) -> Unit) {
    FormDialog("Entrar no espaço", listOf("PIN do espaço" to ""), operation, onDismiss, secretField = 0) {
        onAccept(it[0])
    }
}
