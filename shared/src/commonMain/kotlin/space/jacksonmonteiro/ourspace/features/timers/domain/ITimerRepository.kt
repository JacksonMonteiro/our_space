package space.jacksonmonteiro.ourspace.features.timers.domain

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** Persiste contagens e delega o agendamento ao sistema operacional. */
internal interface TimerRepository {
    val timers: Flow<List<Timer>>
    val ringingIds: StateFlow<Set<String>>
    fun nowMs(): Long
    fun access(): TimerAccessEnum
    suspend fun perform(action: ITimerAction)
}
