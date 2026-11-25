package dev.juniorz.buscore.feature.study.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.StudyRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.core.model.StudyCard
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StudyUiState(
    val current: StudyCard? = null,
    val remaining: Int = 0,
    val revealed: Boolean = false,
    /** Reviews recorded offline, not yet synced. */
    val pending: Int = 0,
    val refreshing: Boolean = false,
    val offline: Boolean = false,
)

sealed interface StudyIntent {
    data object Reveal : StudyIntent

    data class Rate(
        val rating: Rating,
    ) : StudyIntent

    data object Refresh : StudyIntent
}

/** Review deck on the offline queue: reveal, grade (stored locally, synced in background). */
class StudyViewModel(
    private val study: StudyRepository,
    private val clock: () -> Long = System::currentTimeMillis,
) : ViewModel() {
    private val revealed = MutableStateFlow(false)
    private val refreshing = MutableStateFlow(false)
    private val offline = MutableStateFlow(false)
    private var shownAt = clock()
    private var shownId: String? = null

    val state: StateFlow<StudyUiState> =
        combine(study.dueCards(), study.pendingReviews(), revealed, refreshing, offline) { cards, pending, rev, busy, off ->
            val current = cards.firstOrNull()
            if (current?.id != shownId) {
                shownId = current?.id
                shownAt = clock()
            }
            StudyUiState(current, cards.size, rev, pending, busy, off)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StudyUiState())

    init {
        refresh()
    }

    fun onIntent(intent: StudyIntent) {
        when (intent) {
            StudyIntent.Reveal -> revealed.value = true
            StudyIntent.Refresh -> refresh()
            is StudyIntent.Rate -> rate(intent.rating)
        }
    }

    private fun rate(rating: Rating) {
        val card = state.value.current ?: return
        viewModelScope.launch {
            study.review(card, rating, clock() - shownAt)
            revealed.value = false
        }
    }

    private fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            // Pending reviews first, so the server queue already reflects them.
            val result = study.syncReviews()
            offline.value = (result.exceptionOrNull() as? AppException)?.code == "NETWORK"
            refreshing.value = false
        }
    }
}
