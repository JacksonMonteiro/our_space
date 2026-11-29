package space.jacksonmonteiro.ourspace.features.auth.presentation

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Estado do formulário de demonstração. A senha vive apenas em memória. */
internal data class LoginUiState(
    val email: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val error: String? = null,
    val submitted: Boolean = false,
)

/** Ações aceitas pelo formulário. */
internal sealed interface LoginAction {
    data class EditEmail(val value: String) : LoginAction
    data class EditPassword(val value: String) : LoginAction
    data object TogglePassword : LoginAction
    data object Submit : LoginAction
}

/** Valida a entrada localmente e libera a visita ao espaço de exemplo. */
internal class LoginViewModel : ViewModel() {
    private val state = MutableStateFlow(LoginUiState())
    val uiState = state.asStateFlow()

    /** Calcula o próximo estado do formulário para a ação recebida. */
    fun onAction(action: LoginAction) {
        state.update { current ->
            when (action) {
                is LoginAction.EditEmail -> current.copy(email = action.value, error = null)
                is LoginAction.EditPassword -> current.copy(password = action.value, error = null)
                LoginAction.TogglePassword -> current.copy(passwordVisible = !current.passwordVisible)
                LoginAction.Submit -> when {
                    !EmailPattern.matches(current.email.trim()) ->
                        current.copy(error = "Informe um e-mail válido.")
                    current.password.isBlank() -> current.copy(error = "Informe uma senha.")
                    else -> LoginUiState(submitted = true)
                }
            }
        }
    }

    private companion object {
        val EmailPattern = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")
    }
}
