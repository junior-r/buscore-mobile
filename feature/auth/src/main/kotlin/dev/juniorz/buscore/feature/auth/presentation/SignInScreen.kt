package dev.juniorz.buscore.feature.auth.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BrandMark
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.Tone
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
    var showPassword by remember { mutableStateOf(false) }
    val fieldShape = MaterialTheme.shapes.small
    Column(
        modifier =
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
    ) {
        BrandMark(size = 56.dp)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Entrar a BusCore", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Tu segundo cerebro para electrónica de computadoras. Acceso solo por invitación.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        OutlinedTextField(
            value = state.email,
            onValueChange = { onIntent(SignInIntent.EmailChanged(it)) },
            label = { Text("Correo") },
            singleLine = true,
            shape = fieldShape,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
            modifier = Modifier.fillMaxWidth(),
        )
        OutlinedTextField(
            value = state.password,
            onValueChange = { onIntent(SignInIntent.PasswordChanged(it)) },
            label = { Text("Contraseña") },
            singleLine = true,
            shape = fieldShape,
            visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
            trailingIcon = {
                TextButton(onClick = { showPassword = !showPassword }) { Text(if (showPassword) "Ocultar" else "Ver") }
            },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { onIntent(SignInIntent.Submit) }),
            modifier = Modifier.fillMaxWidth(),
        )
        AnimatedVisibility(visible = state.errorCode != null) {
            state.errorCode?.let { Notice(signInMessage(it), tone = Tone.Danger) }
        }
        Button(
            onClick = { onIntent(SignInIntent.Submit) },
            enabled = !state.loading,
            shape = fieldShape,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            if (state.loading) {
                CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                Text("Entrar", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
