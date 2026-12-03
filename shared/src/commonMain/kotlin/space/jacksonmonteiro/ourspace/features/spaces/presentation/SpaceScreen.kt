package space.jacksonmonteiro.ourspace.features.spaces.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.presentation.OperationState
import space.jacksonmonteiro.ourspace.common.presentation.components.*
import space.jacksonmonteiro.ourspace.features.spaces.domain.*

/** Apresenta um espaço, suas configurações e seus membros.
 *
 * A tela recebe o conteúdo de listas como slot para manter as features independentes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SpaceScreen(
    space: Space,
    uid: String,
    model: SpaceViewModel,
    onBack: () -> Unit,
    shareInvite: (String) -> Unit,
    listsContent: @Composable () -> Unit,
) {
    val members by remember(space.id) { model.repository.members(space.id) }.read()
    val operation by model.operations.collectAsStateWithLifecycle()
    val memberList = (members as? ReadState.Ready)?.value.orEmpty()
    val admin = memberList.any { it.uid == uid && it.admin }
    var tab by rememberSaveable(space.id) { mutableIntStateOf(0) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var inviteLink by remember { mutableStateOf<String?>(null) }
    val fields = mapOf("spaceId" to space.id)

    Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.widthIn(max = 800.dp).fillMaxWidth().padding(horizontal = 20.dp)) {
            BackHeader("Meus espaços", onBack)
            Text(space.name, Modifier.padding(top = 12.dp, bottom = 12.dp), style = MaterialTheme.typography.headlineMedium)
        }
        PrimaryTabRow(selectedTabIndex = tab) {
            listOf("Listas", "Configurações", "Membros").forEachIndexed { index, label ->
                Tab(selected = tab == index, onClick = { tab = index }, text = { Text(label) })
            }
        }
        OperationMessage(operation)
        when (tab) {
            0 -> Box(
                Modifier.widthIn(max = 800.dp).fillMaxWidth().weight(1f).align(Alignment.CenterHorizontally),
            ) {
                listsContent()
            }
            1 -> Column(
                Modifier.widthIn(max = 800.dp).fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("Nome do espaço", style = MaterialTheme.typography.titleMedium)
                Text(space.name, style = MaterialTheme.typography.bodyLarge)
                if (admin) {
                    Button(onClick = { dialog = "renameSpace" }) { Text("Alterar nome") }
                    TextButton(onClick = { dialog = "deleteSpace" }) {
                        Text("Excluir espaço", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            2 -> LazyColumn(
                modifier = Modifier.widthIn(max = 800.dp).fillMaxWidth(),
                contentPadding = PaddingValues(20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                item {
                    ReadMessage(members)
                    if (admin) {
                        Button(enabled = !operation.busy, onClick = {
                            model.createInvite(uid, space.id) { token -> inviteLink = "ourspace://invite/$token" }
                        }) { Text("Gerar link de convite") }
                        TextButton(onClick = { dialog = "revoke" }) { Text("Revogar link") }
                    }
                }
                items(memberList, key = { it.uid }) { member ->
                    OutlinedCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        ListItem(
                            headlineContent = { Text(if (member.uid == uid) "Você" else member.name ?: member.uid) },
                            supportingContent = { Text(if (member.admin) "Administrador" else "Membro") },
                            trailingContent = {
                                if (admin && !member.admin) TextButton(
                                    enabled = !operation.busy,
                                    onClick = { model.submit("promote", fields + ("memberUid" to member.uid)) },
                                ) { Text("Promover") }
                            },
                        )
                    }
                }
            }
        }
    }

    when (dialog) {
        "renameSpace", "revoke" -> {
            val action = checkNotNull(dialog)
            val (title, label, initial) = when (action) {
                "renameSpace" -> Triple("Alterar nome", "Nome", space.name)
                else -> Triple("Revogar convite", "Link de convite", "")
            }
            FormDialog(title, listOf(label to initial), operation, onDismiss = { dialog = null }) { values ->
                if (action == "revoke") {
                    val token = values[0].trim().removePrefix("ourspace://invite/")
                    model.revokeInvite(space.id, token) { dialog = null }
                } else {
                    model.submit(action, fields + ("name" to values[0])) { dialog = null }
                }
            }
        }
        "deleteSpace" -> ConfirmDelete(
            "Excluir espaço?",
            "As listas e o acesso dos membros serão removidos.",
            operation,
            onDismiss = { dialog = null },
        ) { model.submit("deleteSpace", fields) { onBack() } }
    }
    inviteLink?.let { link ->
        AlertDialog(
            onDismissRequest = { inviteLink = null },
            title = { Text("Convite de uso único") },
            text = {
                Column {
                    Text("O link vale por até 24 horas. Informe o PIN do espaço separadamente.")
                    androidx.compose.foundation.text.selection.SelectionContainer { Text(link) }
                }
            },
            confirmButton = { TextButton(onClick = { shareInvite(link); inviteLink = null }) { Text("Compartilhar link") } },
            dismissButton = { TextButton(onClick = { inviteLink = null }) { Text("Fechar") } },
        )
    }
}
