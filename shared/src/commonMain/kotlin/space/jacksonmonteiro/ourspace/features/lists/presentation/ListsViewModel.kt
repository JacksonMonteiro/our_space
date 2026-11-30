package space.jacksonmonteiro.ourspace.features.lists.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import space.jacksonmonteiro.ourspace.common.presentation.OperationState
import space.jacksonmonteiro.ourspace.features.lists.domain.ListRepository
import space.jacksonmonteiro.ourspace.features.lists.domain.SpaceList
import space.jacksonmonteiro.ourspace.features.lists.domain.SpaceTask
import space.jacksonmonteiro.ourspace.features.lists.domain.TaskInput

/** Mantém o estado e executa operações de listas, categorias, itens e recorrências. */
internal class ListsViewModel(val repository: ListRepository) : ViewModel() {
    private val state = MutableStateFlow(OperationState())

    /** Estado consumido pelas telas de listas durante gravações. */
    val operations = state.asStateFlow()

    /** Descarta uma falha antiga antes de iniciar um novo fluxo de edição. */
    fun clearError() {
        if (!state.value.busy) state.value = OperationState()
    }

    /** Cria uma lista e entrega seu ID confirmado para a navegação. */
    fun createList(spaceId: String, title: String, onSuccess: (String) -> Unit) =
        execute({ repository.createList(spaceId, title) }, onSuccess)

    /** Renomeia a revisão de lista exibida. */
    fun renameList(spaceId: String, list: SpaceList, title: String, onSuccess: () -> Unit) =
        execute({ repository.renameList(spaceId, list, title) }) { onSuccess() }

    /** Inicia a exclusão retomável da lista. */
    fun deleteList(spaceId: String, list: SpaceList, onSuccess: () -> Unit) =
        execute({ repository.deleteList(spaceId, list) }) { onSuccess() }

    /** Retoma uma limpeza registrada pelo repositório. */
    fun resumeListDeletion(spaceId: String, listId: String) =
        execute({ repository.resumeListDeletion(spaceId, listId) }) {}

    /** Cria uma categoria na lista aberta. */
    fun createCategory(spaceId: String, listId: String, name: String, onSuccess: () -> Unit) =
        execute({ repository.createCategory(spaceId, listId, name) }) { onSuccess() }

    /** Salva um item novo ou atualiza a revisão em edição. */
    fun saveTask(spaceId: String, listId: String, task: SpaceTask?, input: TaskInput, onSuccess: () -> Unit) =
        execute({
            if (task == null) repository.createTask(spaceId, listId, input)
            else repository.editTask(spaceId, listId, task, input)
        }) { onSuccess() }

    /** Remove o item somente se sua revisão continuar atual. */
    fun deleteTask(spaceId: String, listId: String, task: SpaceTask, onSuccess: () -> Unit) =
        execute({ repository.deleteTask(spaceId, listId, task) }) { onSuccess() }

    /** Conclui a ocorrência exibida. */
    fun completeTask(spaceId: String, listId: String, uid: String, task: SpaceTask) {
        val occurrence = task.occurrenceId ?: return
        execute({ repository.completeTask(spaceId, listId, uid, task.id, occurrence) }) {}
    }

    /** Desfaz a conclusão exibida e restaura sua ocorrência anterior. */
    fun uncompleteTask(spaceId: String, listId: String, task: SpaceTask) {
        val occurrence = task.completedOccurrenceId ?: return
        execute({ repository.uncompleteTask(spaceId, listId, task.id, occurrence) }) {}
    }

    /** Publica carregamento, resultado e erro de uma operação de lista ou item. */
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
