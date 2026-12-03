package space.jacksonmonteiro.ourspace.features.timers.domain

/** Operações aceitas pela tela e pelo armazenamento local. */
interface ITimerAction {
    data class Create(val name: String, val seconds: Int): ITimerAction
    data class Start(val id: String): ITimerAction
    data class Pause(val id: String): ITimerAction
    data class Reset(val id: String): ITimerAction
    data class Delete(val id: String): ITimerAction

    data object StopSound: ITimerAction
    data object Refresh: ITimerAction
}