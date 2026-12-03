package space.jacksonmonteiro.ourspace.features.lists.presentation

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.presentation.components.*
import space.jacksonmonteiro.ourspace.features.lists.domain.*

/** Opções oferecidas tanto na criação quanto ao reprogramar um item. */
internal val recurrenceOptions = listOf(
    "once" to "Avulso", "weekly" to "Semanal", "every30Days" to "A cada 30 dias",
    "every60Days" to "A cada 60 dias", "custom" to "Personalizada",
)

/** Confere se a entrada numérica cabe no intervalo suportado pelo domínio. */
internal fun validInterval(value: String): Boolean = value.toIntOrNull()?.let { it in 1..365 } == true

/** Campo compartilhado para a quantidade de dias da recorrência personalizada. */
@Composable
internal fun IntervalField(value: String, onChange: (String) -> Unit, busy: Boolean, error: Boolean = false) {
    OutlinedTextField(
        value, { if (it.length <= 3 && it.all { digit -> digit in '0'..'9' }) onChange(it) },
        label = { Text("Repetir a cada (dias) *") },
        supportingText = { Text("Informe de 1 a 365 dias.") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(), enabled = !busy, isError = error, singleLine = true,
    )
}

/** Mantém o rascunho da tarefa até confirmar a gravação ou sair da tela. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CreateTaskScreen(
    spaceId: String, list: SpaceList, model: ListsViewModel, onBack: () -> Unit, onSaved: () -> Unit,
) {
    val categories by remember(spaceId, list.id) { model.repository.categories(spaceId, list.id) }.read()
    val operation by model.operations.collectAsStateWithLifecycle()
    var title by rememberSaveable { mutableStateOf("") }
    var category by rememberSaveable { mutableStateOf("") }
    var recurrence by rememberSaveable { mutableStateOf("once") }
    var date by rememberSaveable { mutableStateOf("") }
    var interval by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var calendar by rememberSaveable { mutableStateOf(false) }
    val requiresDate = recurrence != "once"
    val custom = recurrence == "custom"
    val titleError = submitted && title.isBlank()
    val dateError = submitted && requiresDate && date.isBlank()
    val intervalError = submitted && custom && !validInterval(interval)
    val options = (categories as? ReadState.Ready)?.value.orEmpty()
    val categoryName = options.firstOrNull { it.id == category }?.name
    val categoryError = submitted && category.isNotEmpty() && categories is ReadState.Ready && categoryName == null

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 680.dp).fillMaxSize().padding(horizontal = 20.dp)) {
            BackHeader(list.title, onBack)
            Text("Criar item", style = MaterialTheme.typography.headlineMedium)
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedTextField(title, { title = it }, Modifier.fillMaxWidth(), label = { Text("Título *") },
                    supportingText = { if (titleError) Text("Informe o título.") },
                    isError = titleError, enabled = !operation.busy, singleLine = true)
                TaskOption("Categoria", categoryName ?: if (category.isEmpty()) "Sem categoria" else "Categoria indisponível",
                    listOf("" to "Sem categoria") + options.map { it.id to it.name }, !operation.busy) { category = it }
                if (categoryError) Text("Escolha outra categoria ou selecione Sem categoria.", color = MaterialTheme.colorScheme.error)
                ReadMessage(categories)
                TaskOption("Recorrência", recurrenceOptions.first { it.first == recurrence }.second,
                    recurrenceOptions, !operation.busy) { recurrence = it }
                if (custom) IntervalField(interval, { interval = it }, operation.busy, intervalError)
                OutlinedTextField(
                    date.takeIf { it.isNotEmpty() }?.let(::formatDateForDisplay).orEmpty(), {}, Modifier.fillMaxWidth(),
                    label = { Text(if (requiresDate) "Primeiro vencimento *" else "Prazo (opcional)") },
                    isError = dateError, readOnly = true, enabled = !operation.busy,
                    supportingText = { if (dateError) Text("Escolha a data do primeiro vencimento.") },
                    trailingIcon = { TextButton(onClick = { calendar = true }, enabled = !operation.busy) { Text("Escolher") } },
                )
                if (date.isNotEmpty() && !requiresDate) TextButton(onClick = { date = "" }, enabled = !operation.busy) {
                    Text("Remover prazo")
                }
                OperationMessage(operation)
            }
            Button(
                onClick = {
                    submitted = true
                    if (title.isNotBlank() && (!requiresDate || date.isNotEmpty()) &&
                        (!custom || validInterval(interval)) && (category.isEmpty() || categoryName != null)
                    ) {
                        val schedule = ScheduleInput(Recurrence.fromWire(recurrence), date.ifEmpty { null },
                            interval.toIntOrNull().takeIf { custom })
                        model.saveTask(spaceId, list.id, null, TaskInput(title, category.ifEmpty { null }, schedule), onSaved)
                    }
                },
                modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp).heightIn(min = 52.dp),
                enabled = !operation.busy,
            ) { Text(if (operation.busy) "Salvando…" else "Salvar item") }
        }
    }

    if (calendar) {
        val initial = date.takeIf { it.isNotEmpty() }?.let { LocalDate.parse(it).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() }
        val picker = rememberDatePickerState(initialSelectedDateMillis = initial)
        DatePickerDialog(
            onDismissRequest = { calendar = false },
            confirmButton = {
                TextButton(enabled = picker.selectedDateMillis != null, onClick = {
                    picker.selectedDateMillis?.let {
                        date = Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date.toString()
                    }
                    calendar = false
                }) { Text("Confirmar") }
            },
            dismissButton = { TextButton(onClick = { calendar = false }) { Text("Cancelar") } },
        ) { DatePicker(picker) }
    }
}

/** Seletor de uma opção de formulário com rótulo persistente. */
@Composable
private fun TaskOption(label: String, value: String, options: List<Pair<String, String>>, enabled: Boolean, select: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Box {
            OutlinedButton(onClick = { expanded = true }, enabled = enabled,
                modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text(value, Modifier.weight(1f))
                Text("⌄")
            }
            DropdownMenu(expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (key, text) ->
                    DropdownMenuItem(text = { Text(text) }, onClick = { select(key); expanded = false })
                }
            }
        }
    }
}
