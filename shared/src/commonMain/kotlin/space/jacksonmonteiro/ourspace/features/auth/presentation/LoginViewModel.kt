package space.jacksonmonteiro.ourspace.features.auth.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import space.jacksonmonteiro.ourspace.features.auth.domain.AuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Estado do formulário de autenticação. A senha vive apenas em memória. */
internal data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val error: String? = null,
    val submitting: Boolean = false,
)

/** Ações aceitas pelo formulário. */
internal sealed interface LoginAction {
    data class EditEmail(val value: String) : LoginAction
    data class EditPassword(val value: String) : LoginAction
    data object TogglePassword : LoginAction
    data object Submit : LoginAction
}

/** Valida a entrada e delega a autenticação ao repositório. */
internal class LoginViewModel(private val repository: AuthRepository) : ViewModel() {
    private val state = MutableStateFlow(LoginUiState())
    val uiState = state.asStateFlow()

    /** Calcula o próximo estado do formulário para a ação recebida. */
    fun onAction(action: LoginAction) {
        if (state.value.submitting) return
        if (action == LoginAction.Submit) {
            val current = state.value
            val email = current.email.trim()
            val error = when {
                !EmailPattern.matches(email) -> "Informe um e-mail válido."
                current.password.isBlank() -> "Informe uma senha."
                else -> null
            }
            if (error != null) {
                state.update { it.copy(error = error) }
                return
            }
            state.update { it.copy(submitting = true, error = null) }
            viewModelScope.launch {
                try {
                    repository.signIn(email, current.password)
                    state.value = LoginUiState()
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (failure: Exception) {
                    state.update { it.copy(submitting = false, error = failure.message ?: "Não foi possível entrar.") }
                }
            }
            return
        }
        state.update { current ->
            when (action) {
                is LoginAction.EditEmail -> current.copy(email = action.value, error = null)
                is LoginAction.EditPassword -> current.copy(password = action.value, error = null)
                LoginAction.TogglePassword -> current.copy(passwordVisible = !current.passwordVisible)
                LoginAction.Submit -> current
            }
        }
    }

    private companion object {
        val EmailPattern = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
    }
}
