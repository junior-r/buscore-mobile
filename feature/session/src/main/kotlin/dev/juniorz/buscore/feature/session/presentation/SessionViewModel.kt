package dev.juniorz.buscore.feature.session.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.domain.VisualsRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.core.model.ConceptMapData
import dev.juniorz.buscore.core.model.JobProgress
import dev.juniorz.buscore.core.model.SessionPart
import dev.juniorz.buscore.core.model.SessionTimeline
import dev.juniorz.buscore.core.model.SessionVisual
import dev.juniorz.buscore.core.model.SuggestionRun
import dev.juniorz.buscore.core.model.TranscriptSegment
import dev.juniorz.buscore.core.model.VisualKind
import dev.juniorz.buscore.core.model.VisualStatus
import dev.juniorz.buscore.feature.session.R
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

data class SessionUiState(
    val session: ClassSession? = null,
    val segments: List<TranscriptSegment> = emptyList(),
    val audioUrl: String? = null,
    val refreshing: Boolean = false,
    /** Audio parts of the class in timeline order (empty offline until loaded once). */
    val parts: List<SessionPart> = emptyList(),
    /** A reorder or removal is in flight: the part controls are disabled. */
    val partsBusy: Boolean = false,
    /** Latest job with its progress while the class is being processed (online). */
    val job: JobProgress? = null,
    val visuals: VisualsState = VisualsState(),
)

/** Visuals tab (online): generated visuals, AI suggestions and the concept map. */
data class VisualsState(
    val items: List<SessionVisual> = emptyList(),
    val loaded: Boolean = false,
    /** Owner/admin may ask for visuals and suggestions. */
    val canRequest: Boolean = false,
    val suggestions: SuggestionRun? = null,
    val suggesting: Boolean = false,
    val requesting: VisualKind? = null,
    val conceptMap: ConceptMapData? = null,
)

sealed interface SessionIntent {
    data class Move(
        val from: Int,
        val to: Int,
    ) : SessionIntent

    data class Remove(
        val partId: String,
    ) : SessionIntent

    data class RequestVisual(
        val kind: VisualKind,
        val focus: String?,
    ) : SessionIntent

    data object Suggest : SessionIntent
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
    private val visualsRepo: VisualsRepository,
    private val auth: AuthRepository,
) : ViewModel() {
    private val refreshing = MutableStateFlow(false)
    private val timeline = MutableStateFlow<SessionTimeline?>(null)
    private val partsBusy = MutableStateFlow(false)
    private val visuals = MutableStateFlow(VisualsState())

    val state: StateFlow<SessionUiState> =
        combine(
            library.session(sessionId),
            library.transcript(sessionId),
            refreshing,
            timeline,
            combine(partsBusy, visuals) { p, v -> p to v },
        ) { session, segments, busy, tl, (partsBusy, visuals) ->
            SessionUiState(
                session = session,
                segments = segments,
                audioUrl = if (session?.hasAudio == true) library.audio(sessionId, tl?.mediaVersion ?: 0).url else null,
                refreshing = busy,
                parts = tl?.parts.orEmpty(),
                partsBusy = partsBusy,
                job = tl?.job?.takeUnless { isSettled(it.state) },
                visuals = visuals,
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionUiState())

    init {
        refresh()
        val user = (auth.state.value as? AuthState.SignedIn)?.user
        visuals.value = visuals.value.copy(canRequest = user?.canRequestVisuals == true)
        viewModelScope.launch { poll() }
    }

    /**
     * While something is in progress (processing job, visuals being generated, suggestions) the
     * server is asked again: job progress every 10 s, visuals every 5 s. Idle when all is settled.
     */
    private suspend fun poll() {
        loadVisuals()
        var tick = 0
        while (true) {
            delay(POLL_MS)
            tick += 1
            val v = visuals.value
            val busyVisuals = v.items.any { it.generating } || v.suggestions?.isGenerating() == true
            if (busyVisuals) loadVisuals()
            val job = timeline.value?.job
            if (job != null && !isSettled(job.state) && tick % 2 == 0) {
                library.timeline(sessionId).onSuccess { timeline.value = it }
                library.refreshSession(sessionId)
                if (timeline.value
                        ?.job
                        ?.state
                        ?.let(::isSettled) == true
                ) {
                    library.refreshTranscript(sessionId)
                }
            }
        }
    }

    /** Visuals, suggestions and concept map; failures leave the last state (offline shows the empty tab). */
    private suspend fun loadVisuals() {
        val items = visualsRepo.visuals(sessionId).getOrNull()
        val suggestions = visualsRepo.suggestions(sessionId).getOrNull()
        val map = visualsRepo.conceptMap(sessionId).getOrNull()
        visuals.value =
            visuals.value.copy(
                items = items ?: visuals.value.items,
                loaded = true,
                suggestions = suggestions ?: visuals.value.suggestions,
                conceptMap = map ?: visuals.value.conceptMap,
            )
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
        when (intent) {
            is SessionIntent.RequestVisual -> return requestVisual(intent.kind, intent.focus)
            SessionIntent.Suggest -> return suggest()
            else -> Unit
        }
        val current = timeline.value ?: return
        if (partsBusy.value) return
        when (intent) {
            is SessionIntent.Move -> {
                val ids = movedIds(current.parts.map { it.id }, intent.from, intent.to) ?: return
                mutate { library.reorderParts(sessionId, ids, current.version).map { timeline.value = it } }
            }
            is SessionIntent.RequestVisual, SessionIntent.Suggest -> Unit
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

    private fun requestVisual(
        kind: VisualKind,
        focus: String?,
    ) {
        if (visuals.value.requesting != null) return
        viewModelScope.launch {
            visuals.value = visuals.value.copy(requesting = kind)
            visualsRepo.request(sessionId, kind, focus).onFailure { messages.error(errorText((it as? AppException)?.code)) }
            loadVisuals()
            visuals.value = visuals.value.copy(requesting = null)
        }
    }

    private fun suggest() {
        if (visuals.value.suggesting) return
        viewModelScope.launch {
            visuals.value = visuals.value.copy(suggesting = true)
            visualsRepo.suggest(sessionId).onFailure { messages.error(errorText((it as? AppException)?.code)) }
            loadVisuals()
            visuals.value = visuals.value.copy(suggesting = false)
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

private const val POLL_MS = 5_000L

private fun SuggestionRun.isGenerating() = status == VisualStatus.PENDING || status == VisualStatus.WAITING_QUOTA

/** Nothing more happens automatically (no progress to show). */
fun isSettled(state: String): Boolean = state in setOf("COMPLETED", "COMPLETED_PARTIAL", "FAILED_PERMANENT", "CANCELLED")

/** What the progress line tells a waiting user: place in line, the GPU queue, or the step. */
sealed interface ProgressDetail {
    data class Ahead(
        val count: Int,
    ) : ProgressDetail

    data object NextInLine : ProgressDetail

    data object GpuQueued : ProgressDetail

    data class Step(
        val state: String,
    ) : ProgressDetail
}

fun progressDetail(job: JobProgress): ProgressDetail {
    val ahead = job.queueAhead
    if (ahead != null && job.state != "SUBMITTING" && job.state != "WAITING_TRANSCRIPTION_API") {
        return when {
            ahead > 0 -> ProgressDetail.Ahead(ahead)
            job.state == "READY_FOR_TRANSCRIPTION" -> ProgressDetail.NextInLine
            else -> ProgressDetail.Step(job.state)
        }
    }
    if (job.state == "TRANSCRIBING_REMOTE" && job.remoteStatus == "QUEUED") return ProgressDetail.GpuQueued
    return ProgressDetail.Step(job.state)
}

/** 0..100, or null when there is no bar. */
fun progressPercent(job: JobProgress): Int? =
    job.progress?.let { (it.coerceIn(0.0, 1.0) * 100).roundToInt() }?.takeUnless { isSettled(job.state) }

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
