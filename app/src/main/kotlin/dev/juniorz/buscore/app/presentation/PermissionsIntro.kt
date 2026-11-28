package dev.juniorz.buscore.app.presentation

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.lifecycle.compose.LifecycleResumeEffect
import dev.juniorz.buscore.R
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BrandMark
import dev.juniorz.buscore.core.designsystem.BusCore
import dev.juniorz.buscore.core.designsystem.IconBadge
import dev.juniorz.buscore.core.designsystem.Tone

/** One permission the app uses, explained up front. [runtime] null = special access (install updates). */
private data class PermissionItem(
    val icon: ImageVector,
    @param:StringRes val title: Int,
    @param:StringRes val reason: Int,
    val runtime: String?,
)

private val items =
    buildList {
        add(PermissionItem(BcIcons.Mic, R.string.perm_mic_title, R.string.perm_mic_reason, Manifest.permission.RECORD_AUDIO))
        add(PermissionItem(BcIcons.Camera, R.string.perm_camera_title, R.string.perm_camera_reason, Manifest.permission.CAMERA))
        if (Build.VERSION.SDK_INT >= 33) {
            add(
                PermissionItem(
                    BcIcons.Bell,
                    R.string.perm_notifications_title,
                    R.string.perm_notifications_reason,
                    Manifest.permission.POST_NOTIFICATIONS,
                ),
            )
        }
        add(PermissionItem(BcIcons.Download, R.string.perm_install_title, R.string.perm_install_reason, null))
    }

private fun Context.granted(item: PermissionItem): Boolean =
    item.runtime?.let { ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED }
        ?: packageManager.canRequestPackageInstalls()

/**
 * First-run consent: lists every permission with its reason and asks for the runtime ones in one
 * go, so features never interrupt the user later. Shown once (granted or skipped); each feature
 * still checks its own permission in case it was denied or revoked.
 */
@Composable
fun PermissionsIntro(onDone: () -> Unit) {
    val context = LocalContext.current
    // Bumped on resume and after each answer so the checkmarks follow the real permission state.
    var refresh by remember { mutableIntStateOf(0) }
    LifecycleResumeEffect(Unit) {
        refresh++
        onPauseOrDispose { }
    }
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            refresh++
            onDone()
        }
    val states = remember(refresh) { items.associateWith { context.granted(it) } }

    Column(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        BrandMark(size = 56.dp)
        Text(stringResource(R.string.perm_title), style = MaterialTheme.typography.headlineMedium)
        Text(
            stringResource(R.string.perm_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        items.forEach { item ->
            val ok = states[item] == true
            BcCard(
                Modifier.fillMaxWidth(),
                onClick =
                    if (item.runtime == null && !ok) {
                        {
                            val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())
                            runCatching { context.startActivity(intent) }
                        }
                    } else {
                        null
                    },
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    IconBadge(item.icon, tone = if (ok) Tone.Success else Tone.Accent)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(stringResource(item.title), style = MaterialTheme.typography.titleSmall)
                        Text(
                            stringResource(item.reason),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (item.runtime == null && !ok) {
                            Text(
                                stringResource(R.string.perm_install_action),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    if (ok) {
                        Icon(
                            BcIcons.CheckCircle,
                            contentDescription = null,
                            tint = BusCore.status.fresh,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                val missing =
                    items.mapNotNull { it.runtime }.filter {
                        ContextCompat.checkSelfPermission(context, it) !=
                            PackageManager.PERMISSION_GRANTED
                    }
                if (missing.isEmpty()) onDone() else launcher.launch(missing.toTypedArray())
            },
            shape = MaterialTheme.shapes.small,
            modifier = Modifier.fillMaxWidth().height(52.dp),
        ) {
            Text(stringResource(R.string.perm_allow))
        }
        TextButton(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.perm_later))
        }
        Text(
            stringResource(R.string.perm_footer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
