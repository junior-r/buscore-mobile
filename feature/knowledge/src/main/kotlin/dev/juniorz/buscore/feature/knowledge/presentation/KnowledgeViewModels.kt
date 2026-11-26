package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.KnowledgeRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.ConceptDetail
import dev.juniorz.buscore.core.model.ConceptSummary
import dev.juniorz.buscore.core.model.SearchResult
import dev.juniorz.buscore.feature.knowledge.R
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SearchUiState(
    val query: String = "",
    val searching: Boolean = false,
    val result: SearchResult? = null,
)

sealed interface SearchIntent {
    data class Edit(
        val query: String,
    ) : SearchIntent

    data object Submit : SearchIntent
}

/** Hybrid search: online, or the cached answer of the same query when offline. */
class SearchViewModel(
    private val knowledge: KnowledgeRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val _state = MutableStateFlow(SearchUiState())
    val state: StateFlow<SearchUiState> = _state.asStateFlow()
    private var running: Job? = null

    fun onIntent(intent: SearchIntent) {
        when (intent) {
            is SearchIntent.Edit -> _state.update { it.copy(query = intent.query) }
            SearchIntent.Submit -> submit()
        }
    }

    private fun submit() {
        val query = _state.value.query.trim()
        if (query.length < 2) {
            messages.error(errorText("QUERY_TOO_SHORT"))
            return
        }
        running?.cancel()
        running =
            viewModelScope.launch {
                _state.update { it.copy(searching = true) }
                knowledge
                    .search(query)
                    .onSuccess { r -> _state.update { it.copy(searching = false, result = r) } }
                    .onFailure { e ->
                        _state.update { it.copy(searching = false) }
                        messages.error(searchErrorText(e))
                    }
            }
    }
}

data class ConceptsUiState(
    val filter: String = "",
    val concepts: List<ConceptSummary> = emptyList(),
    val refreshing: Boolean = false,
    val offline: Boolean = false,
)

/** Concepts of the lectures the user may read; Room first, refreshed on open. */
class ConceptsViewModel(
    private val knowledge: KnowledgeRepository,
) : ViewModel() {
    private val filter = MutableStateFlow("")
    private val refreshing = MutableStateFlow(false)
    private val offline = MutableStateFlow(false)

    val state: StateFlow<ConceptsUiState> =
        combine(knowledge.concepts(), filter, refreshing, offline) { list, f, busy, off ->
            ConceptsUiState(f, list.filter { it.matches(f) }, busy, off)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConceptsUiState())

    init {
        refresh()
    }

    fun onFilter(value: String) {
        filter.value = value
    }

    fun refresh() {
        viewModelScope.launch {
            refreshing.value = true
            offline.value = knowledge.refreshConcepts().exceptionOrNull()?.let { (it as? AppException)?.code == "NETWORK" } ?: false
            refreshing.value = false
        }
    }
}

data class ConceptDetailUiState(
    val concept: ConceptDetail? = null,
    val loading: Boolean = true,
    val offline: Boolean = false,
    /** Merged, rejected or no longer visible. */
    val gone: Boolean = false,
)

class ConceptDetailViewModel(
    private val id: String,
    private val knowledge: KnowledgeRepository,
) : ViewModel() {
    private val status = MutableStateFlow(ConceptDetailUiState())

    val state: StateFlow<ConceptDetailUiState> =
        combine(knowledge.concept(id), status) { concept, s -> s.copy(concept = concept) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ConceptDetailUiState())

    init {
        viewModelScope.launch {
            val code = (knowledge.refreshConcept(id).exceptionOrNull() as? AppException)?.code
            status.value =
                ConceptDetailUiState(loading = false, offline = code == "NETWORK", gone = code == "CONCEPT_NOT_FOUND" || code == "HTTP_404")
        }
    }
}

private fun ConceptSummary.matches(filter: String): Boolean {
    val f = filter.trim()
    return f.isEmpty() || name.contains(f, ignoreCase = true) || definition.contains(f, ignoreCase = true)
}

internal fun searchErrorText(e: Throwable): UiText =
    when (val code = (e as? AppException)?.code) {
        "NETWORK" -> UiText.Res(R.string.search_error_offline)
        null -> UiText.Res(R.string.search_error_generic)
        else -> errorText(code)
    }
