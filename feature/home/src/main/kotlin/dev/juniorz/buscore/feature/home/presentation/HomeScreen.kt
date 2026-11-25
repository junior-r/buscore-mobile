package dev.juniorz.buscore.feature.home.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BusCoreTheme
import org.koin.androidx.compose.koinViewModel

/** Stateful entry point: wires the ViewModel. */
@Composable
fun HomeRoute(
    appVersion: String,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onIntent = viewModel::onIntent,
        userLine =
            user?.let {
                "${it.displayName} · ${it.email}"
            },
        appVersion = appVersion,
    )
}

/** Stateless UI. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    modifier: Modifier = Modifier,
    userLine: String? = null,
    appVersion: String = "",
) {
    Column(
        modifier = modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Cuenta", style = MaterialTheme.typography.headlineMedium)
        userLine?.let { Text(it) }
        Text("App $appVersion", style = MaterialTheme.typography.bodySmall)
        Text(
            when (state) {
                HomeUiState.Checking -> "Comprobando el servidor…"
                is HomeUiState.Online -> "Servidor en línea · v${state.version}"
                HomeUiState.Offline -> "Sin conexión con el servidor. Las grabaciones esperan en este dispositivo."
            },
        )
        Button(onClick = { onIntent(HomeIntent.Refresh) }) { Text("Comprobar") }
        Button(onClick = { onIntent(HomeIntent.SignOut) }) { Text("Cerrar sesión") }
    }
}

@Preview
@Composable
private fun HomeScreenPreview() {
    BusCoreTheme { HomeScreen(state = HomeUiState.Online("0.1.0"), onIntent = {}) }
}
