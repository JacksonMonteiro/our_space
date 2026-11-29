package space.jacksonmonteiro.ourspace

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import space.jacksonmonteiro.ourspace.common.theme.OurSpaceTheme
import space.jacksonmonteiro.ourspace.features.auth.presentation.LoginScreen
import space.jacksonmonteiro.ourspace.features.auth.presentation.LoginViewModel
import space.jacksonmonteiro.ourspace.features.space.data.DemoSpaceRepository
import space.jacksonmonteiro.ourspace.features.space.presentation.SpaceListScreen
import space.jacksonmonteiro.ourspace.features.space.presentation.SpaceScreen
import space.jacksonmonteiro.ourspace.features.space.presentation.SpaceViewModel

/** Destinos em memória do fluxo de demonstração. */
private sealed interface Destination {
    data object Login : Destination
    data object Space : Destination
    data class ListDetail(val id: String) : Destination
}

/** Raiz compartilhada que combina tema, navegação e ViewModels do fluxo. */
@Composable
fun App() {
    val loginViewModel: LoginViewModel = viewModel { LoginViewModel() }
    val spaceViewModel: SpaceViewModel = viewModel { SpaceViewModel(DemoSpaceRepository()) }
    val login by loginViewModel.uiState.collectAsStateWithLifecycle()
    val space by spaceViewModel.uiState.collectAsStateWithLifecycle()
    val backStack = remember {
        mutableStateListOf<Destination>(
            if (loginViewModel.uiState.value.submitted) Destination.Space else Destination.Login,
        )
    }

    LaunchedEffect(login.submitted) {
        if (login.submitted && backStack.lastOrNull() == Destination.Login) {
            backStack[0] = Destination.Space
        }
    }

    val goBack: () -> Unit = {
        if (backStack.size > 1) backStack.removeAt(backStack.lastIndex)
    }

    OurSpaceTheme {
        Surface(modifier = Modifier.fillMaxSize()) {
            NavDisplay(
                modifier = Modifier.safeDrawingPadding().imePadding(),
                backStack = backStack,
                onBack = goBack,
                entryProvider = entryProvider {
                    entry<Destination.Login> {
                        LoginScreen(login, loginViewModel::onAction)
                    }
                    entry<Destination.Space> {
                        SpaceScreen(space) { id ->
                            if (backStack.lastOrNull() == Destination.Space) {
                                backStack.add(Destination.ListDetail(id))
                            }
                        }
                    }
                    entry<Destination.ListDetail> { route ->
                        SpaceListScreen(
                            list = space.lists.firstOrNull { it.id == route.id },
                            onBack = goBack,
                            onAction = spaceViewModel::onAction,
                        )
                    }
                },
            )
        }
    }
}
