package space.jacksonmonteiro.ourspace.features.timers.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import space.jacksonmonteiro.ourspace.features.timers.domain.*


/** Processa ações e mantém a projeção do relógio independente da persistência. */
internal class TimersViewModel(private val repository: TimerRepository) : ViewModel() {
    private val state = MutableStateFlow(TimersUiState(nowMs = repository.nowMs()))
    val uiState = state.asStateFlow()
    private var reader: kotlinx.coroutines.Job? = null

    init {
        observeTimers()
        viewModelScope.launch {
            repository.ringingIds.collect { ids -> state.update { it.copy(ringingIds = ids) } }
        }
        viewModelScope.launch {
            while (true) {
                if (state.value.timers.any { it.deadlineMs != null }) {
                    state.update { it.copy(nowMs = repository.nowMs()) }
                }
                delay(250)
            }
        }
    }

    /** Atualiza a lista local e permite repetir uma leitura que falhou. */
    private fun observeTimers() {
        reader?.cancel()
        reader = viewModelScope.launch {
            repository.timers.catch {
                state.update { it.copy(loading = false, error = "Não foi possível ler os temporizadores.") }
            }.collect { timers -> state.update { it.copy(timers = timers, loading = false, nowMs = repository.nowMs()) } }
        }
    }

    /** Limpa a falha do formulário antes de abrir uma nova criação. */
    fun clearCreateError() {
        state.update { it.copy(createError = null) }
    }

    /** Salva uma duração sem iniciar a contagem e confirma a gravação antes de navegar. */
    fun create(name: String, seconds: Int, onSaved: () -> Unit) {
        if (state.value.creating) return
        state.update { it.copy(creating = true, createError = null) }
        viewModelScope.launch {
            try {
                repository.perform(ITimerAction.Create(name, seconds))
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                state.update { it.copy(createError = "Não foi possível salvar o temporizador. Tente novamente.") }
                return@launch
            } finally {
                state.update { it.copy(creating = false) }
            }
            onSaved()
        }
    }

    /** Encaminha ações do usuário e publica falhas recuperáveis. */
    fun onAction(action: ITimerAction) {
        viewModelScope.launch {
            state.update { it.copy(error = null, access = repository.access()) }
            if (action == ITimerAction.Refresh && reader?.isActive != true) observeTimers()
            try {
                repository.perform(action)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                state.update { it.copy(error = "Não foi possível atualizar o temporizador. Tente novamente.") }
            }
            state.update { it.copy(nowMs = repository.nowMs(), access = repository.access()) }
        }
    }
}
