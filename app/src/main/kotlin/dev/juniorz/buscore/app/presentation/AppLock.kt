package dev.juniorz.buscore.app.presentation

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.R
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BrandMark
import dev.juniorz.buscore.core.designsystem.UnlockResult
import dev.juniorz.buscore.core.designsystem.canUnlockWithDevice
import dev.juniorz.buscore.core.designsystem.rememberDeviceUnlock

/**
 * Hides the signed-in app behind the biometric lock while [MainViewModel.locked]. Background work
 * (uploads, review sync) keeps running: only the UI is locked.
 */
@Composable
fun AppLockGate(
    viewModel: MainViewModel,
    content: @Composable () -> Unit,
) {
    val locked by viewModel.locked.collectAsStateWithLifecycle()
    // Not composed while locked (its dialogs would float above the lock), but its saved state
    // (navigation, scroll) comes back on unlock.
    val saved = rememberSaveableStateHolder()
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { viewModel.onBackground(SystemClock.elapsedRealtime()) }
    LifecycleEventEffect(Lifecycle.Event.ON_START) { viewModel.onForeground(SystemClock.elapsedRealtime()) }
    when (locked) {
        null -> Unit
        true -> AppLockScreen(onUnlocked = viewModel::onUnlocked)
        false -> saved.SaveableStateProvider("app", content)
    }
}

@Composable
private fun AppLockScreen(onUnlocked: () -> Unit) {
    val context = LocalContext.current
    val title = stringResource(R.string.lock_prompt_title)
    val subtitle = stringResource(R.string.lock_prompt_subtitle)
    val unlock =
        rememberDeviceUnlock { result ->
            // No fingerprint, face or screen lock left on the phone: nothing to check against.
            if (result != UnlockResult.CANCELLED) onUnlocked()
        }
    LaunchedEffect(Unit) {
        if (canUnlockWithDevice(context)) unlock(title, subtitle) else onUnlocked()
    }
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandMark(size = 72.dp)
        Text(stringResource(R.string.lock_title), style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        Text(
            stringResource(R.string.lock_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Button(
            onClick = { unlock(title, subtitle) },
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Icon(BcIcons.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(stringResource(R.string.lock_unlock), Modifier.padding(start = 8.dp))
        }
    }
}
