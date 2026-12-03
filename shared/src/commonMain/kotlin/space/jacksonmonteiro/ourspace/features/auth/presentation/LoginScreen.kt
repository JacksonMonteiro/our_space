package space.jacksonmonteiro.ourspace.features.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import space.jacksonmonteiro.ourspace.common.theme.OurSpaceTheme

/** Renderiza o formulário e encaminha as interações à ViewModel. */
@Composable
internal fun LoginScreen(state: LoginUiState, onAction: (LoginAction) -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Meu Espaço", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
        Text(
            "Entre no seu espaço",
            style = MaterialTheme.typography.headlineLarge,
            modifier = Modifier.padding(top = 12.dp, bottom = 8.dp),
        )
        Text(
            "Entre com a conta provisionada para você.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        OutlinedTextField(
            value = state.email,
            onValueChange = { onAction(LoginAction.EditEmail(it)) },
            label = { Text("E-mail") },
            singleLine = true,
            enabled = !state.submitting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = { onAction(LoginAction.EditPassword(it)) },
            label = { Text("Senha") },
            singleLine = true,
            enabled = !state.submitting,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            visualTransformation = if (state.passwordVisible) {
                VisualTransformation.None
            } else {
                PasswordVisualTransformation()
            },
            trailingIcon = {
                TextButton(onClick = { onAction(LoginAction.TogglePassword) }) {
                    Text(if (state.passwordVisible) "Ocultar" else "Mostrar")
                }
            },
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
        )
        state.error?.let {
            Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 8.dp))
        }
        Button(
            onClick = { onAction(LoginAction.Submit) },
            enabled = !state.submitting,
            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        ) {
            Text(if (state.submitting) "Entrando…" else "Entrar")
        }
    }
}

/** Mostra o formulário inicial na prévia do IDE sem depender da navegação. */
@Preview
@Composable
private fun LoginPreview() {
    OurSpaceTheme {
        Surface {
            LoginScreen(LoginUiState(), onAction = {})
        }
    }
}
