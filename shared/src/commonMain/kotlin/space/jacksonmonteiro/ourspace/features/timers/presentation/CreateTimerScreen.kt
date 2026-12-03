package space.jacksonmonteiro.ourspace.features.timers.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

/** Apresenta o formulário de duração digitável e preserva o rascunho ao recriar a tela. */
@Composable
internal fun CreateTimerScreen(
    saving: Boolean,
    saveError: String?,
    onBack: () -> Unit,
    onSave: (String, Int) -> Unit,
) {
    var hours by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    var seconds by rememberSaveable { mutableStateOf("") }
    var name by rememberSaveable { mutableStateOf("") }
    val h = hours.toIntOrNull() ?: 0
    val m = minutes.toIntOrNull() ?: 0
    val s = seconds.toIntOrNull() ?: 0
    val total = h * 3600 + m * 60 + s
    val rangeError = h > 23 || m > 59 || s > 59
    val focusManager = LocalFocusManager.current

    Box(Modifier.fillMaxSize().imePadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 480.dp).fillMaxSize().padding(horizontal = 20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onBack,
                    enabled = !saving,
                    modifier = Modifier.semantics { contentDescription = "Voltar" },
                ) { Text("‹", style = MaterialTheme.typography.headlineMedium) }
                Text("Criar temporizador", style = MaterialTheme.typography.headlineSmall)
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 32.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Duração", style = MaterialTheme.typography.titleLarge)
                Text("Toque em um campo e digite o tempo.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(
                    Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.Bottom,
                ) {
                    TimerDigits("Horas", hours, { hours = it }, h > 23, saving, Modifier.weight(1f))
                    TimerSeparator()
                    TimerDigits("Minutos", minutes, { minutes = it }, m > 59, saving, Modifier.weight(1f))
                    TimerSeparator()
                    TimerDigits("Segundos", seconds, { seconds = it }, s > 59, saving, Modifier.weight(1f))
                }
                Text(
                    if (rangeError) "Use horas de 00 a 23 e minutos e segundos de 00 a 59."
                    else "De 00:00:01 a 23:59:59",
                    style = MaterialTheme.typography.bodySmall,
                    color = if (rangeError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text("Nome (opcional)", Modifier.padding(top = 12.dp), style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    name, { name = it }, Modifier.fillMaxWidth().semantics { contentDescription = "Nome opcional" },
                    enabled = !saving,
                    placeholder = { Text("Ex.: Pão no forno") },
                    singleLine = true, shape = RoundedCornerShape(12.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                )
                saveError?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
            Button(
                onClick = { focusManager.clearFocus(); onSave(name, total) },
                enabled = !saving && !rangeError && total > 0,
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
                shape = RoundedCornerShape(16.dp),
            ) { Text(if (saving) "Salvando…" else "Salvar temporizador") }
        }
    }
}

/** Campo de duas posições com teclado numérico e rótulo anunciado separadamente do valor. */
@Composable
private fun TimerDigits(label: String, value: String, update: (String) -> Unit, error: Boolean, saving: Boolean, modifier: Modifier) {
    val digits = MaterialTheme.typography.headlineLarge.copy(textAlign = TextAlign.Center)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(label, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(bottom = 8.dp))
        OutlinedTextField(
            value, { input -> if (input.length <= 2 && input.all { it in '0'..'9' }) update(input) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp).semantics { contentDescription = label },
            placeholder = { Text("00", Modifier.fillMaxWidth(), style = digits) },
            textStyle = digits, singleLine = true, enabled = !saving, isError = error,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
            ),
        )
    }
}

/** Separa visualmente as unidades do relógio sem ocupar a área dos campos. */
@Composable
private fun TimerSeparator() {
    Text(":", Modifier.width(12.dp).padding(bottom = 20.dp),
        style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
}
