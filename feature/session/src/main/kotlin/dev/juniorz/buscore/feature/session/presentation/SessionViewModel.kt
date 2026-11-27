package dev.juniorz.buscore.feature.session.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.core.model.SessionPart
import dev.juniorz.buscore.core.model.SessionTimeline
import dev.juniorz.buscore.core.model.TranscriptSegment
import dev.juniorz.buscore.feature.session.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionUiState(
    val session: ClassSession? = null,
    val segments: List<TranscriptSegment> = emptyList(),
    val audioUrl: String? = null,
    val refreshing: Boolean = false,
    /** Audio parts of the class in timeline order (empty offline until loaded once). */
    val parts: List<SessionPart> = emptyList(),
    /** A reorder or removal is in flight: the part controls are disabled. */
    val partsBusy: Boolean = false,
)

sealed interface SessionIntent {
    data class Move(
        val from: Int,
        val to: Int,
    ) : SessionIntent

    data class Remove(
        val partId: String,
    ) : SessionIntent
}

/**
 * Session + transcript from Room (readable offline once fetched); the class audio streams with
 * Range. The parts list is online: reorder with arrows, remove; the server rebuilds the class
 * audio and the merged transcript, so both are refreshed after a change.
 */
class SessionViewModel(
    private val sessionId: String,
    private val library: LibraryRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val refreshing = MutableStateFlow(false)
    private val timeline = MutableStateFlow<SessionTimeline?>(null)
    private val partsBusy = MutableStateFlow(false)

    val state: StateFlow<SessionUiState> =
        combine(
            library.session(sessionId),
            library.transcript(sessionId),
            refreshing,
            timeline,
            partsBusy,
        ) { session, segments, busy, tl, partsBusy ->
            SessionUiState(
                session = session,
                segments = segments,
                audioUrl = if (session?.hasAudio == true) library.audio(sessionId, tl?.mediaVersion ?: 0).url else null,
                refreshing = busy,
                parts = tl?.parts.orEmpty(),
                partsBusy = partsBusy,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUiState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            library.refreshSession(sessionId)
            library.timeline(sessionId).onSuccess { timeline.value = it }
            if (state.value.session?.transcriptReady != false) library.refreshTranscript(sessionId)
            refreshing.value = false
        }
    }

    fun onIntent(intent: SessionIntent) {
        val current = timeline.value ?: return
        if (partsBusy.value) return
        when (intent) {
            is SessionIntent.Move -> {
                val ids = movedIds(current.parts.map { it.id }, intent.from, intent.to) ?: return
                mutate { library.reorderParts(sessionId, ids, current.version).map { timeline.value = it } }
            }
            is SessionIntent.Remove -> {
                val name = current.parts.firstOrNull { it.id == intent.partId }?.fileName ?: return
                mutate {
                    library.removePart(sessionId, intent.partId).onSuccess {
                        messages.success(UiText.Res(R.string.session_part_removed, listOf(name)))
                    }
                }
            }
        }
    }

    private fun mutate(block: suspend () -> Result<Unit>) {
        viewModelScope.launch {
            partsBusy.value = true
            block().onFailure { messages.error(errorText((it as? AppException)?.code)) }
            // Always reload: a conflict means someone else changed the order meanwhile.
            library.timeline(sessionId).onSuccess { timeline.value = it }
            library.refreshTranscript(sessionId)
            partsBusy.value = false
        }
    }
}

/** New order after moving the item at [from] to [to]; null when the move does nothing. */
fun movedIds(
    ids: List<String>,
    from: Int,
    to: Int,
): List<String>? {
    if (from == to || from !in ids.indices || to !in ids.indices) return null
    return ids.toMutableList().apply { add(to, removeAt(from)) }
}

/** Index of the segment playing at [ms] (segments sorted by start); -1 before the first. */
fun activeSegment(
    segments: List<TranscriptSegment>,
    ms: Long,
): Int {
    var lo = 0
    var hi = segments.lastIndex
    var found = -1
    while (lo <= hi) {
        val mid = (lo + hi) ushr 1
        if (segments[mid].startMs <= ms) {
            found = mid
            lo = mid + 1
        } else {
            hi = mid - 1
        }
    }
    return found
}
