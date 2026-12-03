package space.jacksonmonteiro.ourspace.features.timers.presentation

/** Destinos da sessão carregam apenas os identificadores necessários. */
private sealed interface IDestination {
    data object Dashboard : IDestination
    data object Timers : IDestination
    data class SpaceDetail(val id: String) : IDestination
    data class ListDetail(val spaceId: String, val id: String) : IDestination
    data class CreateTask(val spaceId: String, val listId: String) : IDestination
}