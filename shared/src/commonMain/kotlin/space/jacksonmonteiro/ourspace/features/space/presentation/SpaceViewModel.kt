package space.jacksonmonteiro.ourspace.features.space.presentation

import androidx.lifecycle.ViewModel
import space.jacksonmonteiro.ourspace.features.space.domain.SpaceRepository

/** Ações sobre itens do espaço. A navegação é tratada na raiz do aplicativo. */
internal sealed interface SpaceAction {
    data class ToggleTask(val listId: String, val taskId: String) : SpaceAction
}

/** Expõe o espaço observável e encaminha as ações ao repositório. */
internal class SpaceViewModel(private val repository: SpaceRepository) : ViewModel() {
    val uiState = repository.space

    /** Aplica uma ação à fonte de dados do espaço. */
    fun onAction(action: SpaceAction) {
        when (action) {
            is SpaceAction.ToggleTask -> repository.toggleTask(action.listId, action.taskId)
        }
    }
}
