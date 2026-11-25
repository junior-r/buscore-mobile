package dev.juniorz.buscore.core.audio

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import dev.juniorz.buscore.core.domain.RecorderController
import dev.juniorz.buscore.core.model.RecorderState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Shared recorder state between the service and the UI. */
class RecorderStateHolder {
    private val _state = MutableStateFlow<RecorderState>(RecorderState.Idle)
    val state: StateFlow<RecorderState> = _state.asStateFlow()

    fun set(value: RecorderState) {
        _state.value = value
    }
}

class RecorderControllerImpl(
    private val context: Context,
    private val holder: RecorderStateHolder,
) : RecorderController {
    override val state: StateFlow<RecorderState> = holder.state

    override fun start(
        title: String,
        topicId: String,
    ) {
        val intent =
            Intent(context, RecorderService::class.java)
                .setAction(RecorderService.ACTION_START)
                .putExtra(RecorderService.EXTRA_TITLE, title)
                .putExtra(RecorderService.EXTRA_TOPIC, topicId)
        ContextCompat.startForegroundService(context, intent)
    }

    override fun stop() {
        context.startService(Intent(context, RecorderService::class.java).setAction(RecorderService.ACTION_STOP))
    }
}
