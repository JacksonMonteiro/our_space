package space.jacksonmonteiro.ourspace.common.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import space.jacksonmonteiro.ourspace.common.presentation.OperationState

/** Exibe progresso e falha da operação em andamento. */
@Composable
internal fun OperationMessage(state: OperationState) {
    if (state.busy) androidx.compose.material3.LinearProgressIndicator()
    state.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
}

/** Exibe campos genéricos e mantém o envio bloqueado durante uma operação ativa. */
@Composable
internal fun FormDialog(
    title: String,
    fields: List<Pair<String, String>>,
    operation: OperationState,
    onDismiss: () -> Unit,
    secretField: Int = -1,
    onSubmit: (List<String>) -> Unit,
) {
    val values = remember { mutableStateListOf(*fields.map { it.second }.toTypedArray()) }
    AlertDialog(
        onDismissRequest = { if (!operation.busy) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                fields.forEachIndexed { index, (label, _) ->
                    OutlinedTextField(
                        value = values[index],
                        onValueChange = { values[index] = it },
                        label = { Text(label) },
                        singleLine = true,
                        enabled = !operation.busy,
                        visualTransformation = if (secretField == index) PasswordVisualTransformation()
                        else androidx.compose.ui.text.input.VisualTransformation.None,
                    )
                }
                OperationMessage(operation)
            }
        },
        confirmButton = {
            TextButton(
                enabled = !operation.busy && values.all(String::isNotBlank),
                onClick = { onSubmit(values.toList()) },
            ) { Text("Confirmar") }
        },
        dismissButton = {
            TextButton(enabled = !operation.busy, onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

/** Confirma uma ação destrutiva e apresenta seu estado de execução. */
@Composable
internal fun ConfirmDelete(
    title: String,
    description: String,
    operation: OperationState,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { if (!operation.busy) onDismiss() },
        title = { Text(title) },
        text = { Column { Text(description); OperationMessage(operation) } },
        confirmButton = {
            TextButton(enabled = !operation.busy, onClick = onConfirm) { Text("Excluir") }
        },
        dismissButton = {
            TextButton(enabled = !operation.busy, onClick = onDismiss) { Text("Cancelar") }
        },
    )
}
