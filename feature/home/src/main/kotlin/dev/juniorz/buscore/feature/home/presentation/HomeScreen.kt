package dev.juniorz.buscore.feature.home.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BusCore
import dev.juniorz.buscore.core.designsystem.BusCoreTheme
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.model.ThemeMode
import org.koin.androidx.compose.koinViewModel

/** Stateful entry point: wires the ViewModel. */
@Composable
fun HomeRoute(
    appVersion: String,
    viewModel: HomeViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val user by viewModel.user.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    HomeScreen(
        state = state,
        onIntent = viewModel::onIntent,
        userName = user?.displayName,
        userEmail = user?.email,
        themeMode = themeMode,
        appVersion = appVersion,
    )
}

/** Stateless UI. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onIntent: (HomeIntent) -> Unit,
    modifier: Modifier = Modifier,
    userName: String? = null,
    userEmail: String? = null,
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    appVersion: String = "",
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(title = "Cuenta", eyebrow = "BusCore")
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            BcCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, BusCore.status.fresh))),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(initials(userName), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onPrimary)
                    }
                    Column(Modifier.weight(1f)) {
                        Text(userName ?: "—", style = MaterialTheme.typography.titleMedium)
                        userEmail?.let {
                            Text(
                                it,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
            BcCard(Modifier.fillMaxWidth()) {
                Text("Apariencia", style = MaterialTheme.typography.titleSmall)
                ThemeSelector(themeMode) { onIntent(HomeIntent.SetTheme(it)) }
            }
            BcCard(Modifier.fillMaxWidth()) {
                Text("Servidor", style = MaterialTheme.typography.titleSmall)
                when (state) {
                    HomeUiState.Checking -> StatusPill("Comprobando…", Tone.Info, pulse = true)
                    is HomeUiState.Online -> StatusPill("En línea · v${state.version}", Tone.Success)
                    HomeUiState.Offline -> StatusPill("Sin conexión", Tone.Warn)
                }
                AnimatedVisibility(state == HomeUiState.Offline) {
                    Text(
                        "Las grabaciones y repasos esperan en este dispositivo y se envían solos al volver la conexión.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { onIntent(HomeIntent.Refresh) }, shape = MaterialTheme.shapes.small) {
                    Icon(BcIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text("Comprobar", Modifier.padding(start = 8.dp))
                }
            }
            Button(
                onClick = { onIntent(HomeIntent.SignOut) },
                shape = MaterialTheme.shapes.small,
                colors =
                    ButtonDefaults.buttonColors(
                        containerColor = BusCore.status.dangerSoft,
                        contentColor = BusCore.status.danger,
                    ),
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Icon(BcIcons.SignOut, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("Cerrar sesión", Modifier.padding(start = 8.dp))
            }
            Text(
                "App $appVersion",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
            )
        }
    }
}

private val THEME_OPTIONS = listOf(ThemeMode.LIGHT to "Claro", ThemeMode.DARK to "Oscuro", ThemeMode.SYSTEM to "Sistema")

/** Light / dark / follow the phone, as one segmented control. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeSelector(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        THEME_OPTIONS.forEachIndexed { index, (mode, label) ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, THEME_OPTIONS.size),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                label = { Text(label) },
            )
        }
    }
}

private fun initials(name: String?): String =
    name
        ?.split(" ")
        ?.filter { it.isNotBlank() }
        ?.take(2)
        ?.joinToString("") { it.first().uppercase() }
        ?.ifEmpty { null } ?: "?"

@Preview
@Composable
private fun HomeScreenPreview() {
    BusCoreTheme { HomeScreen(state = HomeUiState.Online("0.1.0"), onIntent = {}) }
}
