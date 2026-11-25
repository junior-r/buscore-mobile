package dev.juniorz.buscore.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.ClassSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SessionListUiState(
    val sessions: List<ClassSession> = emptyList(),
    val refreshing: Boolean = false,
)

class SessionListViewModel(
    private val topicId: String,
    private val library: LibraryRepository,
) : ViewModel() {
    private val refreshing = MutableStateFlow(false)

    val state: StateFlow<SessionListUiState> =
        combine(library.sessions(topicId), refreshing) { list, busy -> SessionListUiState(list, busy) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), SessionListUiState())

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            library.refreshSessions(topicId)
            refreshing.value = false
        }
    }
}
