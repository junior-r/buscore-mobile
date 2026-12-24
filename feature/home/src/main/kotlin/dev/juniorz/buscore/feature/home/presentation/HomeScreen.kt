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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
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
import dev.juniorz.buscore.core.designsystem.UnlockResult
import dev.juniorz.buscore.core.designsystem.canUnlockWithDevice
import dev.juniorz.buscore.core.designsystem.rememberDeviceUnlock
import dev.juniorz.buscore.core.model.AppLanguage
import dev.juniorz.buscore.core.model.ThemeMode
import dev.juniorz.buscore.feature.home.R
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
    val language by viewModel.language.collectAsStateWithLifecycle()
    val biometricLock by viewModel.biometricLock.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val confirmTitle = stringResource(R.string.account_lock_prompt_title)
    val confirmSubtitle = stringResource(R.string.account_lock_prompt_subtitle)
    // Turning the lock on asks once, so it is never enabled on a phone that cannot unlock it.
    val confirm = rememberDeviceUnlock { if (it == UnlockResult.SUCCESS) viewModel.onIntent(HomeIntent.SetBiometricLock(true)) }
    HomeScreen(
        state = state,
        onIntent = viewModel::onIntent,
        userName = user?.displayName,
        userEmail = user?.email,
        themeMode = themeMode,
        language = language,
        appVersion = appVersion,
        biometricLock = biometricLock,
        canLock = canUnlockWithDevice(context),
        onBiometricLockChange = { enabled ->
            if (enabled) confirm(confirmTitle, confirmSubtitle) else viewModel.onIntent(HomeIntent.SetBiometricLock(false))
        },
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
    language: AppLanguage = AppLanguage.SYSTEM,
    appVersion: String = "",
    biometricLock: Boolean = false,
    canLock: Boolean = true,
    onBiometricLockChange: (Boolean) -> Unit = {},
) {
    Column(modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
        ScreenHeader(title = stringResource(R.string.account_title), eyebrow = "BusCore")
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
                Text(stringResource(R.string.account_appearance), style = MaterialTheme.typography.titleSmall)
                ThemeSelector(themeMode) { onIntent(HomeIntent.SetTheme(it)) }
            }
            BcCard(Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Icon(
                        BcIcons.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp),
                    )
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(R.string.account_lock), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(if (canLock) R.string.account_lock_body else R.string.account_lock_unavailable),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(checked = biometricLock, onCheckedChange = onBiometricLockChange, enabled = canLock || biometricLock)
                }
            }
            BcCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.account_language), style = MaterialTheme.typography.titleSmall)
                LanguageSelector(language) { onIntent(HomeIntent.SetLanguage(it)) }
            }
            BcCard(Modifier.fillMaxWidth()) {
                Text(stringResource(R.string.account_server), style = MaterialTheme.typography.titleSmall)
                when (state) {
                    HomeUiState.Checking -> StatusPill(stringResource(R.string.account_server_checking), Tone.Info, pulse = true)
                    is HomeUiState.Online -> StatusPill(stringResource(R.string.account_server_online, state.version), Tone.Success)
                    HomeUiState.Offline -> StatusPill(stringResource(R.string.account_server_offline), Tone.Warn)
                }
                AnimatedVisibility(state == HomeUiState.Offline) {
                    Text(
                        stringResource(R.string.account_offline_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { onIntent(HomeIntent.Refresh) }, shape = MaterialTheme.shapes.small) {
                    Icon(BcIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Text(stringResource(R.string.account_check), Modifier.padding(start = 8.dp))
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
                Text(stringResource(R.string.account_sign_out), Modifier.padding(start = 8.dp))
            }
            Text(
                stringResource(R.string.account_version, appVersion),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterHorizontally).padding(vertical = 8.dp),
            )
        }
    }
}

private val THEME_OPTIONS =
    listOf(
        ThemeMode.LIGHT to R.string.theme_light,
        ThemeMode.DARK to R.string.theme_dark,
        ThemeMode.SYSTEM to R.string.theme_system,
    )
private val LANGUAGE_OPTIONS =
    listOf(
        AppLanguage.SYSTEM to R.string.language_system,
        AppLanguage.ES to R.string.language_es,
        AppLanguage.EN to R.string.language_en,
    )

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
                label = { Text(stringResource(label)) },
            )
        }
    }
}

/** Automatic (phone language, Spanish if unsupported) / Español / English; saved per device. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguageSelector(
    selected: AppLanguage,
    onSelect: (AppLanguage) -> Unit,
) {
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        LANGUAGE_OPTIONS.forEachIndexed { index, (language, label) ->
            SegmentedButton(
                selected = selected == language,
                onClick = { onSelect(language) },
                shape = SegmentedButtonDefaults.itemShape(index, LANGUAGE_OPTIONS.size),
                colors =
                    SegmentedButtonDefaults.colors(
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    ),
                label = { Text(stringResource(label), maxLines = 1) },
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
