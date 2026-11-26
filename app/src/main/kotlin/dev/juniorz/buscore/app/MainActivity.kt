package dev.juniorz.buscore.app

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.DisposableEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.app.presentation.AppRoot
import dev.juniorz.buscore.app.presentation.MainViewModel
import dev.juniorz.buscore.core.designsystem.BusCoreTheme
import dev.juniorz.buscore.core.model.ThemeMode
import org.koin.androidx.viewmodel.ext.android.viewModel

// androidx.activity defaults for the three-button navigation bar scrim.
private val LIGHT_SCRIM = Color.argb(0xe6, 0xFF, 0xFF, 0xFF)
private val DARK_SCRIM = Color.argb(0x80, 0x1b, 0x1b, 0x1b)

/** AppCompatActivity: per-app language (AppCompatDelegate) also before Android 13. */
class MainActivity : AppCompatActivity() {
    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.onShared(sharedUri(intent))
        setContent {
            // Wait for the stored choice (a few ms) so the first frame is never the wrong theme.
            val mode = viewModel.themeMode.collectAsStateWithLifecycle().value ?: return@setContent
            val dark =
                when (mode) {
                    ThemeMode.SYSTEM -> isSystemInDarkTheme()
                    ThemeMode.LIGHT -> false
                    ThemeMode.DARK -> true
                }
            // Status and navigation bar icons follow the app theme, not only the system's.
            DisposableEffect(dark) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { dark },
                    navigationBarStyle = SystemBarStyle.auto(LIGHT_SCRIM, DARK_SCRIM) { dark },
                )
                onDispose {}
            }
            BusCoreTheme(darkTheme = dark) { AppRoot(viewModel) }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        viewModel.onShared(sharedUri(intent))
    }

    /** "Share to BusCore": a single audio/video stream; the Record screen imports it. */
    private fun sharedUri(intent: Intent?): String? {
        if (intent?.action != Intent.ACTION_SEND) return null
        @Suppress("DEPRECATION")
        val uri =
            if (Build.VERSION.SDK_INT >=
                33
            ) {
                intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
            } else {
                intent.getParcelableExtra(Intent.EXTRA_STREAM)
            }
        return uri?.toString()
    }
}
