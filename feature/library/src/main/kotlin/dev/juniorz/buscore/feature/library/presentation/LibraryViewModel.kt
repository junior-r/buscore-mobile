package dev.juniorz.buscore.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Category
import dev.juniorz.buscore.core.model.Topic
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val categories: List<Category> = emptyList(),
    val expanded: String? = null,
    val topics: List<Topic> = emptyList(),
    val refreshing: Boolean = false,
    /** Shown over cached data: offline is fine. */
    val offline: Boolean = false,
)

sealed interface LibraryIntent {
    data object Refresh : LibraryIntent

    data class Toggle(
        val categoryId: String,
    ) : LibraryIntent
}

/** Category tree (cached in Room) with the topics of the expanded category. */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val library: LibraryRepository,
) : ViewModel() {
    private val expanded = MutableStateFlow<String?>(null)
    private val status = MutableStateFlow(false to false) // refreshing, offline

    val state: StateFlow<LibraryUiState> =
        combine(
            library.categories(),
            expanded,
            expanded.flatMapLatest { id ->
                id?.let(library::topics) ?: flowOf(emptyList())
            },
            status,
        ) { cats, open, topics, st ->
            LibraryUiState(cats, open, topics, st.first, st.second)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), LibraryUiState())

    init {
        onIntent(LibraryIntent.Refresh)
    }

    fun onIntent(intent: LibraryIntent) {
        when (intent) {
            LibraryIntent.Refresh ->
                viewModelScope.launch {
                    status.value = true to status.value.second
                    val result = library.refreshCategories()
                    status.value = false to ((result.exceptionOrNull() as? AppException)?.code == "NETWORK")
                }
            is LibraryIntent.Toggle -> {
                val next = if (expanded.value == intent.categoryId) null else intent.categoryId
                expanded.value = next
                if (next != null) viewModelScope.launch { library.refreshTopics(next) }
            }
        }
    }
}
