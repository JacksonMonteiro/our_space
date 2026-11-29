package space.jacksonmonteiro.ourspace.features.space.domain

import kotlinx.coroutines.flow.StateFlow

/** Item que pode ser concluído ou reaberto dentro de uma lista. */
internal data class SpaceTask(val id: String, val title: String, val completed: Boolean = false)

/** Lista do espaço com seus itens na ordem de exibição. */
internal data class SpaceList(val id: String, val title: String, val tasks: List<SpaceTask>)

/** Espaço apresentado na página principal. */
internal data class Space(val title: String, val lists: List<SpaceList>)

/** Acesso ao espaço e às operações de conclusão de tarefas. */
internal interface SpaceRepository {
    /** Publica o espaço atual e as mudanças nas listas. */
    val space: StateFlow<Space>

    /** Inverte a conclusão do item identificado na lista. */
    fun toggleTask(listId: String, taskId: String)
}
