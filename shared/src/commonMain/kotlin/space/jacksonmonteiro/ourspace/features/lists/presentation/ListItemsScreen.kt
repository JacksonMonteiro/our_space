package space.jacksonmonteiro.ourspace.features.lists.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.presentation.OperationState
import space.jacksonmonteiro.ourspace.common.presentation.components.*
import space.jacksonmonteiro.ourspace.common.time.todayIn
import space.jacksonmonteiro.ourspace.features.lists.domain.*


/** Mostra os itens de uma lista, agrupados por estado e frequência. */
@Composable
internal fun ListItemsScreen(
    spaceId: String,
    spaceName: String,
    spaceTimeZone: String,
    list: SpaceList,
    uid: String,
    model: ListsViewModel,
    onBack: () -> Unit,
) {
    val repository = model.repository
    val tasks by remember(spaceId, list.id) { repository.tasks(spaceId, list.id) }.read()
    val categories by remember(spaceId, list.id) { repository.categories(spaceId, list.id) }.read()
    val operation by model.operations.collectAsStateWithLifecycle()
    val labels = (categories as? ReadState.Ready)?.value.orEmpty()
    var listRevision by remember { mutableStateOf(list) }
    var editTask by remember { mutableStateOf<SpaceTask?>(null) }
    var deleteTask by remember { mutableStateOf<SpaceTask?>(null) }
    var dialog by remember { mutableStateOf<String?>(null) }
    var actionsExpanded by remember { mutableStateOf(false) }
    var today by remember(spaceId, spaceTimeZone) { mutableStateOf(todayIn(spaceTimeZone)) }

    LaunchedEffect(spaceId, spaceTimeZone) {
        while (true) {
            delay(60_000)
            today = todayIn(spaceTimeZone)
        }
    }

    val available = (tasks as? ReadState.Ready)?.value
    val pending = available?.filterNot { it.isCompletedOn(today) }.orEmpty()
    val completed = available?.filter { it.isCompletedOn(today) }.orEmpty()
    val groups = listOf("once" to "Avulsas", "weekly" to "Semanais", "every30Days" to "A cada 30 dias")

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 800.dp).fillMaxWidth()) {
            Column(Modifier.padding(horizontal = 20.dp)) {
                BackHeader(spaceName, onBack) {
                    Box {
                        TextButton(
                            onClick = { actionsExpanded = true },
                            modifier = Modifier.semantics { contentDescription = "Mais opções da lista" },
                        ) { Text("⋯", fontSize = 22.sp) }
                        DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                            DropdownMenuItem(
                                text = { Text("Nova categoria") },
                                onClick = { actionsExpanded = false; dialog = "createCategory" },
                            )
                            DropdownMenuItem(
                                text = { Text("Renomear lista") },
                                onClick = { actionsExpanded = false; model.clearError(); listRevision = list; dialog = "renameList" },
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir lista") },
                                onClick = { actionsExpanded = false; model.clearError(); listRevision = list; dialog = "deleteList" },
                            )
                        }
                    }
                }
                Text(list.title, Modifier.padding(top = 8.dp, bottom = 8.dp), style = MaterialTheme.typography.headlineMedium)
                ReadMessage(categories)
                OperationMessage(operation)
            }

            Box(
                Modifier.widthIn(max = 800.dp).fillMaxWidth().weight(1f).align(Alignment.CenterHorizontally),
            ) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 112.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item { ReadMessage(tasks) }
                    if (available != null && available.isEmpty()) {
                        item { EmptyStateCard("Esta lista ainda está vazia. Crie o primeiro item para começar.") }
                    }
                    if (available != null) {
                        item { TaskSectionHeader("Pendentes", pending.size, "pendentes") }
                        addTaskGroups(
                            section = "Pendentes",
                            sectionTasks = pending,
                            groups = groups,
                            categories = labels,
                            today = today,
                            busy = operation.busy,
                            onToggle = { task ->
                                if (task.isCompletedOn(today)) model.uncompleteTask(spaceId, list.id, task)
                                else model.completeTask(spaceId, list.id, uid, task)
                            },
                            onEdit = { task -> editTask = task; dialog = "task" },
                            onDelete = { deleteTask = it },
                        )
                        item { TaskSectionHeader("Concluídas", completed.size, "concluídas") }
                        addTaskGroups(
                            section = "Concluídas",
                            sectionTasks = completed,
                            groups = groups,
                            categories = labels,
                            today = today,
                            busy = operation.busy,
                            onToggle = { task ->
                                if (task.isCompletedOn(today)) model.uncompleteTask(spaceId, list.id, task)
                                else model.completeTask(spaceId, list.id, uid, task)
                            },
                            onEdit = { task -> editTask = task; dialog = "task" },
                            onDelete = { deleteTask = it },
                        )
                    }
                }
                AppCreateButton(
                    label = "Criar item",
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 20.dp, bottom = 20.dp),
                ) { editTask = null; dialog = "task" }
            }
        }
    }

    when (dialog) {
        "task" -> TaskDialog(editTask, labels, operation, onDismiss = { dialog = null }) { input ->
            model.saveTask(spaceId, list.id, editTask, input) { dialog = null }
        }
        "createCategory", "renameList" -> {
            val category = dialog == "createCategory"
            FormDialog(
                if (category) "Criar categoria" else "Renomear lista",
                listOf(if (category) "Nome" to "" else "Título" to listRevision.title), operation,
                onDismiss = { dialog = null },
            ) { values ->
                if (category) model.createCategory(spaceId, list.id, values[0]) { dialog = null }
                else model.renameList(spaceId, listRevision, values[0]) { dialog = null }
            }
        }
        "deleteList" -> ConfirmDelete("Excluir lista?", "Os itens e as categorias também serão removidos.",
            operation, onDismiss = { dialog = null }) {
            model.deleteList(spaceId, listRevision, onBack)
        }
    }
    deleteTask?.let { task ->
        ConfirmDelete("Excluir item?", task.title, operation, onDismiss = { deleteTask = null }) {
            model.deleteTask(spaceId, list.id, task) { deleteTask = null }
        }
    }
}

/** Acrescenta a uma LazyList os subtítulos e cards de uma seção de tarefas. */
private fun androidx.compose.foundation.lazy.LazyListScope.addTaskGroups(
    section: String,
    sectionTasks: List<SpaceTask>,
    groups: List<Pair<String, String>>,
    categories: List<Category>,
    today: String,
    busy: Boolean,
    onToggle: (SpaceTask) -> Unit,
    onEdit: (SpaceTask) -> Unit,
    onDelete: (SpaceTask) -> Unit,
) {
    groups.forEach { (frequency, label) ->
        val grouped = sectionTasks.filter { it.recurrence == frequency }
            .sortedWith(compareBy<SpaceTask> { it.dueDate == null }.thenBy { it.dueDate })
        if (grouped.isNotEmpty()) {
            item(key = "frequency-$section-$frequency") {
                Text(label.uppercase(), Modifier.padding(top = 8.dp), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            items(grouped, key = { "$section-${it.id}" }) { task ->
                TaskCard(
                    task = task,
                    categories = categories,
                    today = today,
                    busy = busy,
                    onToggle = { onToggle(task) },
                    onEdit = { onEdit(task) },
                    onDelete = { onDelete(task) },
                )
            }
        }
    }
}

/** Resume uma seção e anuncia seu total sem usar a cor como único indicador. */
@Composable
private fun TaskSectionHeader(title: String, count: Int, countLabel: String) {
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp)
            .semantics(mergeDescendants = true) { contentDescription = "$title, $count $countLabel" },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
        CountBadge(count, countLabel)
    }
}

/** Exibe uma contagem acessível para as seções de itens da lista. */
@Composable
private fun CountBadge(count: Int, label: String) {
    Surface(
        shape = RoundedCornerShape(50),
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.semantics { contentDescription = "$count $label" },
    ) {
        Text(
            count.toString(),
            Modifier.defaultMinSize(minWidth = 32.dp, minHeight = 28.dp).padding(horizontal = 9.dp, vertical = 4.dp),
            color = MaterialTheme.colorScheme.onSecondaryContainer,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.SemiBold,
        )
    }
}

/** Apresenta prazo, categoria, conclusão e ações de um item em um card. */
@Composable
private fun TaskCard(
    task: SpaceTask,
    categories: List<Category>,
    today: String,
    busy: Boolean,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val completed = task.isCompletedOn(today)
    var actionsExpanded by remember(task.id) { mutableStateOf(false) }
    val metadata = buildList {
        categories.firstOrNull { it.id == task.categoryId }?.name?.let(::add)
        task.dueDate?.let { date ->
            val formatted = formatDateForDisplay(date)
            add(when {
                completed && task.recurrence != "once" -> "Próxima em · $formatted"
                date < today && !completed -> "Em atraso · $formatted"
                else -> "Prazo · $formatted"
            })
        }
        when (task.recurrence) {
            "weekly" -> add("Semanal")
            "every30Days" -> add("A cada 30 dias")
        }
    }

    OutlinedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 8.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Checkbox(
                checked = completed,
                enabled = !busy && (task.occurrenceId != null || task.completedOccurrenceId != null),
                onCheckedChange = { onToggle() },
            )
            Column(Modifier.weight(1f).padding(start = 4.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)) {
                Text(
                    task.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = if (completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                )
                if (metadata.isNotEmpty()) {
                    Text(
                        metadata.joinToString(" · "),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (!completed && task.dueDate != null && task.dueDate < today)
                            MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Box {
                TextButton(
                    enabled = !busy,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { contentDescription = "Ações para ${task.title}" },
                    onClick = { actionsExpanded = true },
                ) { Text("⋯", fontSize = 22.sp) }
                DropdownMenu(expanded = actionsExpanded, onDismissRequest = { actionsExpanded = false }) {
                    DropdownMenuItem(text = { Text("Editar") }, onClick = { actionsExpanded = false; onEdit() })
                    DropdownMenuItem(text = { Text("Excluir") }, onClick = { actionsExpanded = false; onDelete() })
                }
            }
        }
    }
}

/** Converte uma data ISO do Firestore para o formato de calendário da interface. */
private fun formatDateForDisplay(isoDate: String): String = runCatching {
    val date = LocalDate.parse(isoDate)
    "%02d/%02d/%04d".format(date.day, date.month.ordinal + 1, date.year)
}.getOrDefault(isoDate)

/** Coleta os dados do item e oferece a seleção do prazo no calendário. */
@Composable
@OptIn(ExperimentalMaterial3Api::class)
private fun TaskDialog(
    task: SpaceTask?, categories: List<Category>, operation: OperationState, onDismiss: () -> Unit,
    onSubmit: (TaskInput) -> Unit,
) {
    var title by remember { mutableStateOf(task?.title.orEmpty()) }
    var category by remember { mutableStateOf(task?.categoryId.orEmpty()) }
    var date by remember { mutableStateOf(task?.dueDate.orEmpty()) }
    var recurrence by remember { mutableStateOf(task?.recurrence ?: "once") }
    var reschedule by remember { mutableStateOf(task == null) }
    var showDatePicker by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = { if (!operation.busy) onDismiss() },
        title = { Text(if (task == null) "Criar item" else "Editar item") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(title, { title = it }, label = { Text("Título") }, singleLine = true)
                Text("Categoria")
                FlowRow {
                    FilterChip(category.isEmpty(), { category = "" }, label = { Text("Sem categoria") })
                    categories.forEach { entry ->
                        FilterChip(category == entry.id, { category = entry.id }, label = { Text(entry.name) })
                    }
                }
                if (task != null) TextButton(onClick = { reschedule = !reschedule }) {
                    Text(if (reschedule) "Manter agendamento original" else "Reprogramar item")
                }
                if (reschedule) {
                    Text("Recorrência")
                    FlowRow {
                        listOf("once" to "Avulso", "weekly" to "Semanal", "every30Days" to "A cada 30 dias")
                            .forEach { (value, label) ->
                                FilterChip(recurrence == value, { recurrence = value }, label = { Text(label) })
                            }
                    }
                    OutlinedTextField(
                        value = date.takeIf(String::isNotBlank)?.let(::formatDateForDisplay).orEmpty(),
                        onValueChange = {},
                        modifier = Modifier.fillMaxWidth().pointerInput(Unit) {
                            awaitEachGesture {
                                awaitFirstDown(pass = PointerEventPass.Initial)
                                if (waitForUpOrCancellation(pass = PointerEventPass.Initial) != null) {
                                    showDatePicker = true
                                }
                            }
                        },
                        label = { Text("Prazo") },
                        placeholder = { Text("dd/mm/yyyy") },
                        readOnly = true,
                        singleLine = true,
                        trailingIcon = { TextButton(onClick = { showDatePicker = true }) { Text("Escolher") } },
                    )
                    if (showDatePicker) {
                        val initialMillis = date.takeIf(String::isNotBlank)?.let { value ->
                            runCatching { LocalDate.parse(value).atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds() }.getOrNull()
                        }
                        val picker = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
                        DatePickerDialog(
                            onDismissRequest = { showDatePicker = false },
                            confirmButton = {
                                TextButton(onClick = {
                                    date = picker.selectedDateMillis?.let { millis ->
                                        Instant.fromEpochMilliseconds(millis).toLocalDateTime(TimeZone.UTC).date.toString()
                                    }.orEmpty()
                                    showDatePicker = false
                                }) { Text("Confirmar") }
                            },
                            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Cancelar") } },
                        ) { DatePicker(state = picker) }
                    }
                    if (recurrence == "weekly") Text("A data escolhida define o dia da semana.")
                }
                OperationMessage(operation)
            }
        },
        confirmButton = {
            TextButton(enabled = !operation.busy && title.isNotBlank() && (!reschedule || recurrence == "once" || date.isNotBlank()),
                onClick = {
                    val schedule = if (reschedule) ScheduleInput(
                        Recurrence.fromWire(recurrence), date.trim().ifEmpty { null },
                    ) else null
                    onSubmit(TaskInput(title, category.ifEmpty { null }, schedule))
                }) { Text("Salvar") }
        },
        dismissButton = { TextButton(enabled = !operation.busy, onClick = onDismiss) { Text("Cancelar") } },
    )
}
