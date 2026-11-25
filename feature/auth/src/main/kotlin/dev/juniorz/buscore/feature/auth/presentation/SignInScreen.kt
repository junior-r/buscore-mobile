package dev.juniorz.buscore.feature.auth.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.koin.androidx.compose.koinViewModel

@Composable
fun SignInRoute(viewModel: SignInViewModel = koinViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    SignInScreen(state, viewModel::onIntent)
}

internal fun signInMessage(code: String): String =
    when (code) {
        "INVALID_CREDENTIALS" -> "Correo o contraseña incorrectos."
        "ACCOUNT_DISABLED" -> "Esta cuenta está desactivada."
        "RATE_LIMITED" -> "Demasiados intentos. Espera un minuto."
        "NETWORK" -> "Sin conexión con BusCore. Revisa tu red."
        "INVALID_INPUT" -> "Escribe tu correo y contraseña."
        else -> "No se pudo iniciar sesión."
    }

@Composable
fun SignInScreen(
    state: SignInUiState,
    onIntent: (SignInIntent) -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp, androidx.compose.ui.Alignment.CenterVertically),
    ) {
        Text("BusCore", style = MaterialTheme.typography.headlineLarge)
        Text("Acceso solo por invitación.", style = MaterialTheme.typography.bodyMedium)
        OutlinedTextField(
            value = state.email,
            onValueChange = { onIntent(SignInIntent.EmailChanged(it)) },
            label = { Text("Correo") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = { onIntent(SignInIntent.PasswordChanged(it)) },
            label = { Text("Contraseña") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            modifier = Modifier.fillMaxWidth(),
        )
        state.errorCode?.let { Text(signInMessage(it), color = MaterialTheme.colorScheme.error) }
        Button(onClick = { onIntent(SignInIntent.Submit) }, enabled = !state.loading, modifier = Modifier.fillMaxWidth()) {
            if (state.loading) CircularProgressIndicator(modifier = Modifier.padding(2.dp)) else Text("Entrar")
        }
    }
}
