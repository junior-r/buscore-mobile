package dev.juniorz.buscore.core.designsystem

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private const val TICK_MS = 100L

/**
 * Stack of up to three messages from [UserMessages], placed by the caller (above the bottom bar).
 * Each has an X to dismiss, counts down only while nobody is touching it, and shows the time left.
 * Errors are announced assertively to TalkBack.
 */
@Composable
fun BcMessageHost(
    messages: UserMessages,
    modifier: Modifier = Modifier,
) {
    val shown by messages.shown.collectAsState()
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        shown.forEach { entry ->
            key(entry.id) {
                MessageCard(entry, onDismiss = { messages.dismiss(entry.id) })
            }
        }
    }
}

@Composable
private fun MessageCard(
    entry: ShownMessage,
    onDismiss: () -> Unit,
) {
    val message = entry.message
    val text = message.text.asString()
    val total = remember(entry.id, text) { messageDurationMs(text, message.kind, message.action != null) }
    var remaining by remember(entry.id) { mutableFloatStateOf(total?.toFloat() ?: 0f) }
    var pressed by remember { mutableStateOf(false) }
    val visible = remember { MutableTransitionState(false).apply { targetState = true } }

    LaunchedEffect(entry.id, pressed) {
        if (total == null) return@LaunchedEffect
        while (!pressed && remaining > 0f) {
            delay(TICK_MS)
            remaining -= TICK_MS
        }
        if (remaining <= 0f) onDismiss()
    }

    val (icon, tint) = kindStyle(message.kind)
    AnimatedVisibility(
        visibleState = visible,
        enter = slideInVertically { it / 2 } + fadeIn(),
        exit = slideOutVertically { it / 2 } + fadeOut(),
    ) {
        Surface(
            modifier =
                Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .semantics { liveRegion = if (message.kind == MessageKind.ERROR) LiveRegionMode.Assertive else LiveRegionMode.Polite }
                    .pointerInput(entry.id) {
                        awaitEachGesture {
                            awaitFirstDown(requireUnconsumed = false)
                            pressed = true
                            waitForUpOrCancellation()
                            pressed = false
                        }
                    },
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            shadowElevation = 6.dp,
            tonalElevation = 2.dp,
        ) {
            Column {
                Row(
                    Modifier.padding(start = 14.dp, top = 6.dp, bottom = 6.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
                    Text(text, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                    message.action?.let { action ->
                        TextButton(onClick = {
                            action.onClick()
                            onDismiss()
                        }) { Text(action.label.asString()) }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(BcIcons.Close, contentDescription = stringResource(R.string.bc_dismiss), modifier = Modifier.size(18.dp))
                    }
                }
                if (total != null) {
                    Box(Modifier.fillMaxWidth().height(2.dp).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                        Box(Modifier.fillMaxWidth(remaining.coerceAtLeast(0f) / total).height(2.dp).background(tint.copy(alpha = 0.6f)))
                    }
                }
            }
        }
    }
}

@Composable
private fun kindStyle(kind: MessageKind): Pair<ImageVector, Color> {
    val s = BusCore.status
    return when (kind) {
        MessageKind.ERROR -> BcIcons.Error to s.danger
        MessageKind.WARN -> BcIcons.Warning to s.warn
        MessageKind.SUCCESS -> BcIcons.CheckCircle to s.success
        MessageKind.INFO -> BcIcons.Info to s.info
    }
}
