package space.jacksonmonteiro.ourspace.features.space.data

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import space.jacksonmonteiro.ourspace.features.space.domain.Space
import space.jacksonmonteiro.ourspace.features.space.domain.SpaceList
import space.jacksonmonteiro.ourspace.features.space.domain.SpaceRepository
import space.jacksonmonteiro.ourspace.features.space.domain.SpaceTask

/** Fornece dados de demonstração e mantém as alterações em memória. */
internal class DemoSpaceRepository : SpaceRepository {
    private val state = MutableStateFlow(
        Space(
            title = "Nossa casa",
            lists = listOf(
                SpaceList("rotina", "Rotina da casa", listOf(
                    SpaceTask("roupa", "Lavar roupas"),
                    SpaceTask("banheiro", "Limpar o banheiro"),
                    SpaceTask("plantas", "Regar as plantas", completed = true),
                )),
                SpaceList("mercado", "Compras", listOf(
                    SpaceTask("frutas", "Comprar frutas"),
                    SpaceTask("cafe", "Comprar café"),
                )),
            ),
        ),
    )
    override val space = state.asStateFlow()

    /** Atualiza somente o item da lista correspondente, se encontrado. */
    override fun toggleTask(listId: String, taskId: String) {
        state.update { current ->
            current.copy(lists = current.lists.map { list ->
                if (list.id != listId) return@map list
                list.copy(tasks = list.tasks.map { task ->
                    if (task.id == taskId) task.copy(completed = !task.completed) else task
                })
            })
        }
    }
}
