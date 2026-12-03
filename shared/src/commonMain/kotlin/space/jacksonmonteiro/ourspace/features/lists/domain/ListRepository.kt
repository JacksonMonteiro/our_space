package space.jacksonmonteiro.ourspace.features.lists.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import space.jacksonmonteiro.ourspace.common.domain.ReadState

/** Lista colaborativa com revisão para controle de alterações concorrentes. */
internal data class SpaceList(val id: String, val title: String, val revision: Long)

/** Exclusão de lista que pode ser retomada por outro membro. */
internal data class PendingListDeletion(val id: String, val title: String)

/** Categoria restrita à lista que a criou. */
internal data class Category(val id: String, val name: String)

/** Tarefa, ocorrência aberta e identificador da última ocorrência concluída. */
internal data class SpaceTask(
    val id: String,
    val title: String,
    val categoryId: String?,
    val recurrence: String,
    val occurrenceId: String?,
    val dueDate: String?,
    val revision: Long,
    val completedOccurrenceId: String?,
    val intervalDays: Int? = null,
)

/** Informa se a tarefa deve aparecer como concluída na data corrente do espaço.
 *
 * @param today Data civil do fuso do espaço no formato ISO `yyyy-MM-dd`.
 */
internal fun SpaceTask.isCompletedOn(today: String): Boolean = when (recurrence) {
    "once" -> occurrenceId == null
    else -> completedOccurrenceId != null && dueDate != null && dueDate > today
}

/** Contrato das consultas e operações de listas, categorias e itens. */
internal interface ListRepository {
    /** Observa as listas ativas de um espaço. */
    fun lists(spaceId: String): Flow<ReadState<List<SpaceList>>>

    /** Emite a quantidade de listas ativas sem expor seus modelos à feature de espaços. */
    fun activeListCount(spaceId: String): Flow<ReadState<Int>> = lists(spaceId).map { state ->
        when (state) {
            is ReadState.Ready -> ReadState.Ready(state.value.size)
            ReadState.Loading -> ReadState.Loading
            ReadState.Offline -> ReadState.Offline
            ReadState.Denied -> ReadState.Denied
            ReadState.Failed -> ReadState.Failed
        }
    }

    /** Observa os itens e suas ocorrências na lista indicada. */
    fun tasks(spaceId: String, listId: String): Flow<ReadState<List<SpaceTask>>>

    /** Observa as categorias da lista indicada. */
    fun categories(spaceId: String, listId: String): Flow<ReadState<List<Category>>>

    /** Acompanha as listas cuja limpeza ainda pode ser retomada. */
    fun pendingListDeletions(spaceId: String): Flow<ReadState<List<PendingListDeletion>>>

    /** Cria uma lista ativa e retorna o ID confirmado. */
    suspend fun createList(spaceId: String, title: String): String

    /** Renomeia a lista se sua revisão ainda for a esperada. */
    suspend fun renameList(spaceId: String, list: SpaceList, title: String)

    /** Bloqueia a lista e registra sua limpeza antes de remover os filhos. */
    suspend fun deleteList(spaceId: String, list: SpaceList)

    /** Continua a limpeza de uma lista já bloqueada. */
    suspend fun resumeListDeletion(spaceId: String, listId: String)

    /** Cria uma categoria dentro da lista indicada. */
    suspend fun createCategory(spaceId: String, listId: String, name: String)

    /** Grava um item novo, incluindo a ocorrência inicial. */
    suspend fun createTask(spaceId: String, listId: String, input: TaskInput)

    /** Edita o item preservando a ocorrência, salvo reprogramação explícita. */
    suspend fun editTask(spaceId: String, listId: String, task: SpaceTask, input: TaskInput)

    /** Exclui o item se sua revisão ainda for a esperada. */
    suspend fun deleteTask(spaceId: String, listId: String, task: SpaceTask)

    /** Conclui apenas a ocorrência indicada e agenda a próxima se houver. */
    suspend fun completeTask(spaceId: String, listId: String, uid: String, taskId: String, occurrenceId: String)

    /** Restaura a ocorrência da última conclusão somente se ela ainda for a corrente. */
    suspend fun uncompleteTask(spaceId: String, listId: String, taskId: String, occurrenceId: String)
}
