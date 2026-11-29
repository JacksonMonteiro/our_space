package space.jacksonmonteiro.ourspace.features.space.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import space.jacksonmonteiro.ourspace.features.space.domain.Space
import space.jacksonmonteiro.ourspace.features.space.domain.SpaceList

/** Mostra as listas do espaço e permite abrir cada uma delas. */
@Composable
internal fun SpaceScreen(space: Space, onOpenList: (String) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Meu espaço", color = MaterialTheme.colorScheme.tertiary, style = MaterialTheme.typography.labelLarge)
            Text(space.title, style = MaterialTheme.typography.headlineLarge)
            Text("Listas", style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 24.dp))
        }
        items(space.lists, key = { it.id }) { list ->
            Card(onClick = { onOpenList(list.id) }, modifier = Modifier.fillMaxWidth()) {
                ListItem(
                    headlineContent = { Text(list.title) },
                    supportingContent = {
                        val completed = list.tasks.count { it.completed }
                        Text("$completed de ${list.tasks.size} concluídos")
                    },
                )
            }
        }
    }
}

/** Mostra os itens e permite concluir ou reabrir uma tarefa pela linha inteira. */
@Composable
internal fun SpaceListScreen(list: SpaceList?, onBack: () -> Unit, onAction: (SpaceAction) -> Unit) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item {
            TextButton(onClick = onBack) { Text("Voltar às listas") }
            Text(list?.title ?: "Lista indisponível", style = MaterialTheme.typography.headlineLarge)
        }
        if (list != null) {
            items(list.tasks, key = { it.id }) { task ->
                ListItem(
                    headlineContent = { Text(task.title) },
                    leadingContent = { Checkbox(checked = task.completed, onCheckedChange = null) },
                    modifier = Modifier.toggleable(
                        value = task.completed,
                        role = Role.Checkbox,
                        onValueChange = { onAction(SpaceAction.ToggleTask(list.id, task.id)) },
                    ),
                )
            }
        }
    }
}
