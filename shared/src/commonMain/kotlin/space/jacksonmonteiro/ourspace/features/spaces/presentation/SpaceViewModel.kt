package space.jacksonmonteiro.ourspace.features.spaces.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import space.jacksonmonteiro.ourspace.common.presentation.OperationState
import space.jacksonmonteiro.ourspace.features.spaces.domain.SpaceRepository

/** Mantém o estado e executa ações de espaços, membros e convites. */
internal class SpaceViewModel(val repository: SpaceRepository) : ViewModel() {
    private val state = MutableStateFlow(OperationState())

    /** Estado consumido pelas telas de espaço durante gravações. */
    val operations = state.asStateFlow()

    /** Cria o espaço e entrega o ID confirmado para a navegação. */
    fun createSpace(uid: String, name: String, pin: String, zone: String, onSuccess: (String) -> Unit) =
        execute({ repository.createSpace(uid, name, pin, zone) }, onSuccess)

    /** Emite o token de convite para compartilhamento pelo sistema. */
    fun createInvite(uid: String, spaceId: String, onSuccess: (String) -> Unit) =
        execute({ repository.createInvite(uid, spaceId) }, onSuccess)

    /** Revoga o convite indicado após confirmação do servidor. */
    fun revokeInvite(spaceId: String, token: String, onSuccess: () -> Unit) =
        execute({ repository.revokeInvite(spaceId, token) }) { onSuccess() }

    /** Aceita o convite após validar o PIN e abre o espaço resultante. */
    fun acceptInvite(uid: String, token: String, pin: String, onSuccess: (String) -> Unit) =
        execute({ repository.acceptInvite(uid, token, pin) }, onSuccess)

    /** Limpa falhas antigas ao iniciar outro formulário. */
    fun clearError() {
        if (!state.value.busy) state.value = OperationState()
    }

    /** Encaminha uma ação de administração de espaço mantida no callable do piloto. */
    fun submit(action: String, fields: Map<String, Any>, onSuccess: (Map<String, String>) -> Unit = {}) =
        execute({ repository.command(action, fields) }, onSuccess)

    /** Publica carregamento, resultado e erro de uma operação de espaço. */
    private fun <T> execute(operation: suspend () -> T, onSuccess: (T) -> Unit) {
        if (state.value.busy) return
        state.value = OperationState(busy = true)
        viewModelScope.launch {
            try {
                val result = operation()
                state.value = OperationState()
                onSuccess(result)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (failure: Exception) {
                state.value = OperationState(error = failure.message ?: "Não foi possível concluir a operação.")
            }
        }
    }
}
