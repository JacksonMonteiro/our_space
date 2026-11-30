package space.jacksonmonteiro.ourspace.common.presentation.components

import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.flow.Flow
import space.jacksonmonteiro.ourspace.common.domain.ReadState

/** Coleta uma consulta observável respeitando o ciclo de vida da tela. */
@Composable
internal fun <T> Flow<ReadState<T>>.read(): State<ReadState<T>> =
    collectAsStateWithLifecycle(ReadState.Loading)

/** Apresenta carregamento e falhas compartilhadas entre as telas. */
@Composable
internal fun ReadMessage(state: ReadState<*>) {
    when (state) {
        ReadState.Loading -> LinearProgressIndicator()
        ReadState.Offline -> Text("Reconecte-se para carregar os dados.")
        ReadState.Denied -> Text("Você perdeu o acesso a este conteúdo.")
        ReadState.Failed -> Text("Não foi possível carregar os dados.")
        is ReadState.Ready -> Unit
    }
}
