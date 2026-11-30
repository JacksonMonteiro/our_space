package space.jacksonmonteiro.ourspace

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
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

/** Destinos da sessão carregam apenas os identificadores necessários. */
private sealed interface Destination {
    data object Dashboard : Destination
    data class SpaceDetail(val id: String) : Destination
    data class ListDetail(val spaceId: String, val id: String) : Destination
}

/** Monta a interface e conecta os repositórios de sessão, espaços e listas. */
@Composable
internal fun App(
    auth: AuthRepository,
    spaces: SpaceRepository,
    lists: ListRepository,
    pendingInvite: String?,
    clearInvite: () -> Unit,
    saveInvite: (String) -> Unit,
    shareInvite: (String) -> Unit,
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
                            SessionNavigation(account.uid, spaces, lists, pendingInvite, clearInvite, saveInvite, shareInvite) {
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

/** Conecta os destinos de navegação aos ViewModels das features. */
@Composable
private fun SessionNavigation(
    uid: String, repository: SpaceRepository, listsRepository: ListRepository, pendingInvite: String?, clearInvite: () -> Unit,
    saveInvite: (String) -> Unit, shareInvite: (String) -> Unit, onLogout: () -> Unit,
) {
    val store = remember { androidx.lifecycle.ViewModelStore() }
    val owner = remember(store) { object : androidx.lifecycle.ViewModelStoreOwner { override val viewModelStore = store } }
    DisposableEffect(store) { onDispose { store.clear() } }
    val spaceModel: SpaceViewModel = viewModel(viewModelStoreOwner = owner) { SpaceViewModel(repository) }
    val listsModel: ListsViewModel = viewModel(viewModelStoreOwner = owner) { ListsViewModel(listsRepository) }
    val stack = remember { mutableStateListOf<Destination>(Destination.Dashboard) }
    fun openSpace(id: String) {
        stack.clear()
        stack.addAll(listOf(Destination.Dashboard, Destination.SpaceDetail(id)))
    }
    val back: () -> Unit = { if (stack.size > 1) stack.removeAt(stack.lastIndex) }
    val home = { stack.subList(1, stack.size).clear() }
    LaunchedEffect(pendingInvite) { if (pendingInvite != null) home() }
    NavDisplay(
        backStack = stack, onBack = back, entryProvider = entryProvider {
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
                                if (stack.lastOrNull() == route) stack.add(Destination.ListDetail(space.id, id))
                            }
                        },
                    )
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
