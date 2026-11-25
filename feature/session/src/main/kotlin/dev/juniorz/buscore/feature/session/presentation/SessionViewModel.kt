package dev.juniorz.buscore.feature.session.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.core.model.TranscriptSegment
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
)

/** Session + transcript from Room (readable offline once fetched); the audio streams with Range. */
class SessionViewModel(
    private val sessionId: String,
    private val library: LibraryRepository,
) : ViewModel() {
    private val refreshing = MutableStateFlow(false)

    val state: StateFlow<SessionUiState> =
        combine(library.session(sessionId), library.transcript(sessionId), refreshing) { session, segments, busy ->
            SessionUiState(session, segments, if (session?.hasAudio == true) library.audio(sessionId).url else null, busy)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUiState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            library.refreshSession(sessionId)
            if (state.value.session?.transcriptReady != false) library.refreshTranscript(sessionId)
            refreshing.value = false
        }
    }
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
