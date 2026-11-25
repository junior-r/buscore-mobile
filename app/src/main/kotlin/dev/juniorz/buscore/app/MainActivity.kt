package dev.juniorz.buscore.app

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dev.juniorz.buscore.app.presentation.AppRoot
import dev.juniorz.buscore.app.presentation.MainViewModel
import dev.juniorz.buscore.core.designsystem.BusCoreTheme
import org.koin.androidx.viewmodel.ext.android.viewModel

class MainActivity : ComponentActivity() {
    private val viewModel: MainViewModel by viewModel()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        viewModel.onShared(sharedUri(intent))
        setContent { BusCoreTheme { AppRoot(viewModel) } }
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
