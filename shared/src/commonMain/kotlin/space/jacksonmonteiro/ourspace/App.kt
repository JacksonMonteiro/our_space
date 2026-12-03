package space.jacksonmonteiro.ourspace

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import space.jacksonmonteiro.ourspace.common.presentation.components.HomeSymbol
import androidx.compose.foundation.layout.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import space.jacksonmonteiro.ourspace.features.lists.presentation.CreateTaskScreen
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import space.jacksonmonteiro.ourspace.common.theme.OurSpaceTheme
import space.jacksonmonteiro.ourspace.common.domain.ReadState
import space.jacksonmonteiro.ourspace.common.presentation.components.ReadMessage
import space.jacksonmonteiro.ourspace.common.presentation.components.read
import space.jacksonmonteiro.ourspace.features.auth.domain.AuthRepository
import space.jacksonmonteiro.ourspace.features.auth.domain.Session
import space.jacksonmonteiro.ourspace.features.auth.presentation.LoginScreen
import space.jacksonmonteiro.ourspace.features.auth.presentation.LoginViewModel
import space.jacksonmonteiro.ourspace.features.lists.domain.ListRepository
import space.jacksonmonteiro.ourspace.features.lists.domain.SpaceList
import space.jacksonmonteiro.ourspace.features.lists.presentation.ListItemsScreen
import space.jacksonmonteiro.ourspace.features.lists.presentation.ListsScreen
import space.jacksonmonteiro.ourspace.features.lists.presentation.ListsViewModel
import space.jacksonmonteiro.ourspace.features.spaces.domain.Space
import space.jacksonmonteiro.ourspace.features.spaces.domain.SpaceRepository
import space.jacksonmonteiro.ourspace.features.spaces.presentation.SpaceScreen
import space.jacksonmonteiro.ourspace.features.spaces.presentation.SpaceViewModel
import space.jacksonmonteiro.ourspace.features.spaces.presentation.SpacesScreen

import space.jacksonmonteiro.ourspace.features.timers.domain.TimerAccessEnum
import space.jacksonmonteiro.ourspace.features.timers.domain.TimerRepository
import space.jacksonmonteiro.ourspace.features.timers.presentation.CreateTimerScreen
import space.jacksonmonteiro.ourspace.features.timers.presentation.TimersScreen
import space.jacksonmonteiro.ourspace.features.timers.presentation.TimersViewModel

/** Destinos da sessão carregam apenas os identificadores necessários. */
private sealed interface Destination {
    data object Dashboard : Destination
    data object Timers : Destination
    data object CreateTimer : Destination
    data class SpaceDetail(val id: String) : Destination
    data class ListDetail(val spaceId: String, val id: String) : Destination
    data class CreateTask(val spaceId: String, val listId: String) : Destination
}

/** Persiste a pilha por identificadores para restaurar o formulário após recriação. */
private val destinationStackSaver = listSaver<SnapshotStateList<Destination>, String>(
    save = { stack ->
        stack.map { route ->
            when (route) {
                Destination.Dashboard -> "home"
                Destination.Timers -> "timers"
                Destination.CreateTimer -> "create-timer"
                is Destination.SpaceDetail -> "space|${route.id}"
                is Destination.ListDetail -> "list|${route.spaceId}|${route.id}"
                is Destination.CreateTask -> "create|${route.spaceId}|${route.listId}"
            }
        }
    },
    restore = { values ->
        mutableStateListOf<Destination>().apply {
            values.forEach { value ->
                val parts = value.split('|')
                add(when (parts[0]) {
                    "timers" -> Destination.Timers
                    "create-timer" -> Destination.CreateTimer
                    "space" -> Destination.SpaceDetail(parts[1])
                    "list" -> Destination.ListDetail(parts[1], parts[2])
                    "create" -> Destination.CreateTask(parts[1], parts[2])
                    else -> Destination.Dashboard
                })
            }
        }
    },
)

/** Monta a interface e recebe o suporte opcional a temporizadores da plataforma. */
@Composable
internal fun App(
    auth: AuthRepository,
    spaces: SpaceRepository,
    lists: ListRepository,
    pendingInvite: String?,
    clearInvite: () -> Unit,
    saveInvite: (String) -> Unit,
    shareInvite: (String) -> Unit,
    timers: TimerRepository? = null,
    grantTimerAccess: (TimerAccessEnum) -> Unit = {},
    inviteRevision: Int = 0,
) {
    val session by remember(auth) {
        kotlinx.coroutines.flow.flow<ReadState<Session?>> { auth.session.collect { emit(ReadState.Ready(it)) } }
    }.read()
    OurSpaceTheme {
        Surface(Modifier.fillMaxSize()) {
            Box(Modifier.safeDrawingPadding().imePadding()) {
                when (val current = session) {
                    is ReadState.Ready -> {
                        val account = current.value
                        if (account == null) {
                            val login: LoginViewModel = viewModel { LoginViewModel(auth) }
                            val state by login.uiState.collectAsStateWithLifecycle()
                            LoginScreen(state, login::onAction)
                        } else key(account.uid) {
                            SessionNavigation(account.uid, spaces, lists, pendingInvite, clearInvite, saveInvite, shareInvite, timers, grantTimerAccess, inviteRevision) {
                                clearInvite()
                                auth.signOut()
                            }
                        }
                    }
                    else -> LinearProgressIndicator(Modifier.fillMaxWidth())
                }
            }
        }
    }
}

/** Mantém a navegação de Espaços abaixo do fluxo de Temporizadores na sessão Android. */
@Composable
private fun SessionNavigation(
    uid: String, repository: SpaceRepository, listsRepository: ListRepository, pendingInvite: String?, clearInvite: () -> Unit,
    saveInvite: (String) -> Unit, shareInvite: (String) -> Unit,
    timers: TimerRepository?, grantTimerAccess: (TimerAccessEnum) -> Unit, inviteRevision: Int, onLogout: () -> Unit,
) {
    val store = remember { androidx.lifecycle.ViewModelStore() }
    val owner = remember(store) { object : androidx.lifecycle.ViewModelStoreOwner { override val viewModelStore = store } }
    DisposableEffect(store) { onDispose { store.clear() } }
    val spaceModel: SpaceViewModel = viewModel(viewModelStoreOwner = owner) { SpaceViewModel(repository) }
    val listsModel: ListsViewModel = viewModel(viewModelStoreOwner = owner) { ListsViewModel(listsRepository) }
    val stack = rememberSaveable(saver = destinationStackSaver) { mutableStateListOf<Destination>(Destination.Dashboard) }
    var completedTab by rememberSaveable { mutableStateOf(false) }
    val timersModel = if (timers != null) {
        viewModel<TimersViewModel>(viewModelStoreOwner = owner) { TimersViewModel(timers) }
    } else null
    fun openSpace(id: String) {
        stack.clear()
        stack.addAll(listOf(Destination.Dashboard, Destination.SpaceDetail(id)))
    }
    val back: () -> Unit = {
        val creating = stack.lastOrNull() is Destination.CreateTask
        val savingTimer = stack.lastOrNull() == Destination.CreateTimer && timersModel?.uiState?.value?.creating == true
        if (stack.size > 1 && !savingTimer && (!creating || !listsModel.operations.value.busy)) {
            if (creating) listsModel.clearError()
            stack.removeAt(stack.lastIndex)
        }
    }
    val home = { stack.subList(1, stack.size).clear() }
    LaunchedEffect(pendingInvite, inviteRevision) { if (pendingInvite != null) home() }
    Column(Modifier.fillMaxSize()) {
        NavDisplay(
            modifier = Modifier.weight(1f),
            backStack = stack, onBack = back,
            entryDecorators = listOf(rememberSaveableStateHolderNavEntryDecorator()),
            entryProvider = entryProvider {
                entry<Destination.Dashboard> {
                    SpacesScreen(
                        uid = uid,
                        model = spaceModel,
                        onOpen = ::openSpace,
                        onInvite = saveInvite,
                        onLogout = onLogout,
                        pendingInvite = pendingInvite,
                        clearInvite = clearInvite,
                        listCount = listsRepository::activeListCount,
                    )
                }
                entry<Destination.Timers> {
                    if (timersModel != null) {
                        val state by timersModel.uiState.collectAsStateWithLifecycle()
                        TimersScreen(state, timersModel::onAction, grantTimerAccess, onCreate = {
                            if (stack.lastOrNull() == Destination.Timers) {
                                timersModel.clearCreateError()
                                stack.add(Destination.CreateTimer)
                            }
                        }, onLogout = onLogout)
                    }
                }
                entry<Destination.CreateTimer> {
                    if (timersModel != null) {
                        val state by timersModel.uiState.collectAsStateWithLifecycle()
                        CreateTimerScreen(state.creating, state.createError, back) { name, seconds ->
                            timersModel.create(name, seconds) {
                                if (stack.lastOrNull() == Destination.CreateTimer) back()
                            }
                        }
                    }
                }
                entry<Destination.SpaceDetail> { route ->
                    ActiveSpace(route.id, repository, home) { space ->
                        SpaceScreen(
                            space = space,
                            uid = uid,
                            model = spaceModel,
                            onBack = back,
                            shareInvite = shareInvite,
                            listsContent = {
                                ListsScreen(space.id, space.timeZone, listsModel) { id ->
                                    if (stack.lastOrNull() == route) {
                                        completedTab = false
                                        stack.add(Destination.ListDetail(space.id, id))
                                    }
                                }
                            },
                        )
                    }
                }
                entry<Destination.CreateTask> { route ->
                    ActiveSpace(route.spaceId, repository, home) { space ->
                        val lists by remember(space.id) { listsRepository.lists(space.id) }.read()
                        val list = (lists as? ReadState.Ready)?.value?.firstOrNull { it.id == route.listId }
                        var lastList by remember(route) { mutableStateOf<SpaceList?>(null) }
                        SideEffect { if (list != null) lastList = list }
                        val visible = list ?: lastList.takeIf { lists == ReadState.Offline }
                        if (visible != null) {
                            CreateTaskScreen(space.id, visible, listsModel,
                                onBack = { if (stack.lastOrNull() == route) back() },
                                onSaved = {
                                    val index = stack.indexOf(route)
                                    if (index >= 0) {
                                        completedTab = false
                                        listsModel.clearError()
                                        stack.removeAt(index)
                                    }
                                },
                            )
                        } else {
                            ReadMessage(lists)
                            if (lists is ReadState.Ready || lists == ReadState.Denied) {
                                LaunchedEffect(route) { if (stack.lastOrNull() == route) back() }
                            }
                        }
                    }
                }
                entry<Destination.ListDetail> { route ->
                    ActiveSpace(route.spaceId, repository, home) { space ->
                        val lists by remember(space.id) { listsRepository.lists(space.id) }.read()
                        val list = (lists as? ReadState.Ready)?.value?.firstOrNull { it.id == route.id }
                        var lastList by remember(route) { mutableStateOf<SpaceList?>(null) }
                        SideEffect { if (list != null) lastList = list }
                        val visible = list ?: lastList.takeIf { lists == ReadState.Offline }
                        if (visible != null) ListItemsScreen(
                            spaceId = space.id,
                            spaceName = space.name,
                            spaceTimeZone = space.timeZone,
                            list = visible,
                            uid = uid,
                            model = listsModel,
                            onBack = { if (stack.lastOrNull() == route) back() },
                            showCompleted = completedTab,
                            onSelectTab = { completedTab = it },
                            onCreate = { if (stack.lastOrNull() == route) stack.add(Destination.CreateTask(space.id, route.id)) },
                        )
                        else {
                            LaunchedEffect(lists) {
                                if ((lists is ReadState.Ready || lists == ReadState.Denied) && stack.lastOrNull() == route) back()
                            }
                            ReadMessage(lists)
                        }
                    }
                }
            },
        )
        if (timers != null) {
            val destination = stack.lastOrNull()
            val viewingTimers = destination == Destination.Timers || destination == Destination.CreateTimer
            val savingTimer = destination == Destination.CreateTimer &&
                timersModel?.uiState?.collectAsStateWithLifecycle()?.value?.creating == true
            SessionNavigationBar(
                viewingTimers = viewingTimers,
                spacesEnabled = !savingTimer,
                onSpaces = {
                    val timerRoot = stack.indexOf(Destination.Timers)
                    if (timerRoot >= 0) stack.subList(timerRoot, stack.size).clear()
                },
                onTimers = { if (!viewingTimers) stack.add(Destination.Timers) },
            )
        }
    }
}

/** Mantém a barra do Penpot fixa abaixo do conteúdo, com destinos acessíveis por toque. */
@Composable
private fun SessionNavigationBar(viewingTimers: Boolean, spacesEnabled: Boolean, onSpaces: () -> Unit, onTimers: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surfaceContainer) {
        Column(Modifier.fillMaxWidth()) {
            HorizontalDivider(color = colors.outlineVariant)
            BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                val barWidth = (maxWidth * (300f / 390f)).coerceIn(minOf(260.dp, maxWidth), minOf(480.dp, maxWidth))
                Row(Modifier.width(barWidth).heightIn(min = 79.dp).selectableGroup()) {
                    SessionNavigationTab("Espaços", !viewingTimers, spacesEnabled, onSpaces, Modifier.weight(1f)) {
                        HomeSymbol(it)
                    }
                    SessionNavigationTab("Temporizadores", viewingTimers, true, onTimers, Modifier.weight(1f)) {
                        StopwatchSymbol(it)
                    }
                }
            }
        }
    }
}

/** Mostra a cápsula da aba ativa e anuncia a seleção por meio da semântica de aba. */
@Composable
private fun SessionNavigationTab(
    label: String, selected: Boolean, enabled: Boolean, onClick: () -> Unit,
    modifier: Modifier, icon: @Composable (Color) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val color = (if (selected) colors.primary else colors.onSurfaceVariant).let {
        if (enabled) it else it.copy(alpha = 0.38f)
    }
    Column(
        modifier.heightIn(min = 79.dp).selectable(selected, enabled = enabled, role = Role.Tab, onClick = onClick)
            .padding(top = 5.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(shape = RoundedCornerShape(16.dp), color = if (selected) colors.primaryContainer else colors.surfaceContainer) {
            Box(Modifier.size(64.dp, 32.dp), contentAlignment = Alignment.Center) { icon(color) }
        }
        Spacer(Modifier.height(4.dp))
        Text(label, color = color, fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium)
    }
}

/** Desenha o cronômetro da aba Temporizadores. */
@Composable
private fun StopwatchSymbol(color: Color) {
    Canvas(Modifier.size(24.dp)) {
        val u = size.width / 24f
        val dial = Offset(12f * u, 13f * u)
        val stroke = 2f * u
        drawCircle(color, 8f * u, dial, style = Stroke(stroke))
        fun hand(x: Float, y: Float, x2: Float, y2: Float) =
            drawLine(color, Offset(x * u, y * u), Offset(x2 * u, y2 * u), stroke, StrokeCap.Round)
        hand(12f, 9f, 12f, 13f)
        hand(12f, 13f, 14.8f, 14.7f)
        hand(9f, 2f, 15f, 2f)
        hand(12f, 2f, 12f, 5f)
    }
}

@Composable
private fun ActiveSpace(
    id: String, repository: SpaceRepository, onLost: () -> Unit, render: @Composable (Space) -> Unit,
) {
    val space by remember(id) { repository.space(id) }.read()
    LaunchedEffect(space) { if (space == ReadState.Denied) onLost() }
    val current = space
    var lastSpace by remember(id) { mutableStateOf<Space?>(null) }
    SideEffect { if (current is ReadState.Ready) lastSpace = current.value }
    val visible = (current as? ReadState.Ready)?.value ?: lastSpace.takeIf { current == ReadState.Offline }
    if (visible != null) render(visible)
    else Box(Modifier.padding(16.dp)) { ReadMessage(current) }
}
