package space.jacksonmonteiro.ourspace.features.timers.presentation

import space.jacksonmonteiro.ourspace.features.timers.domain.Timer
import space.jacksonmonteiro.ourspace.features.timers.domain.TimerAccessEnum


/** Estado da lista, do relógio visual, dos alertas ativos e da gravação de um novo temporizador. */
internal data class TimersUiState(
    val timers: List<Timer> = emptyList(),
    val ringingIds: Set<String> = emptySet(),
    val nowMs: Long = 0,
    val access: TimerAccessEnum = TimerAccessEnum.Ready,
    val loading: Boolean = true,
    val error: String? = null,
    val creating: Boolean = false,
    val createError: String? = null,
)
