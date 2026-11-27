package dev.juniorz.buscore.feature.library.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.CreateCategoryUseCase
import dev.juniorz.buscore.core.domain.CreateTopicUseCase
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.Category
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.feature.library.R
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
    val canCreateRoot: Boolean = false,
    val canWrite: Boolean = false,
    val sheet: CatalogSheet? = null,
    val saving: Boolean = false,
)

/** What the create sheet is making. */
sealed interface CatalogSheet {
    data class NewCategory(
        val parentId: String?,
        val parentName: String?,
    ) : CatalogSheet

    data class NewTopic(
        val categoryId: String,
        val categoryName: String,
    ) : CatalogSheet
}

sealed interface LibraryIntent {
    data object Refresh : LibraryIntent

    data class Toggle(
        val categoryId: String,
    ) : LibraryIntent

    data class OpenSheet(
        val sheet: CatalogSheet,
    ) : LibraryIntent

    data object CloseSheet : LibraryIntent

    data class Create(
        val name: String,
    ) : LibraryIntent
}

/** Category tree (cached in Room) with the topics of the expanded category. */
@OptIn(ExperimentalCoroutinesApi::class)
class LibraryViewModel(
    private val library: LibraryRepository,
    auth: AuthRepository,
    private val createCategory: CreateCategoryUseCase,
    private val createTopic: CreateTopicUseCase,
    private val messages: UserMessages,
) : ViewModel() {
    private val expanded = MutableStateFlow<String?>(null)
    private val status = MutableStateFlow(false to false) // refreshing, offline
    private val sheet = MutableStateFlow<Pair<CatalogSheet?, Boolean>>(null to false) // sheet, saving

    val state: StateFlow<LibraryUiState> =
        combine(
            library.categories(),
            expanded,
            expanded.flatMapLatest { id ->
                id?.let(library::topics) ?: flowOf(emptyList())
            },
            status,
            combine(auth.state, sheet, ::Pair),
        ) { cats, open, topics, st, (authState, sh) ->
            val user = (authState as? AuthState.SignedIn)?.user
            LibraryUiState(
                categories = cats,
                expanded = open,
                topics = topics,
                refreshing = st.first,
                offline = st.second,
                canCreateRoot = user?.canCreateRootCategory == true,
                canWrite = user?.canWriteContent == true,
                sheet = sh.first,
                saving = sh.second,
            )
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
            is LibraryIntent.OpenSheet -> sheet.value = intent.sheet to false
            LibraryIntent.CloseSheet -> sheet.value = null to false
            is LibraryIntent.Create -> create(intent.name)
        }
    }

    private fun create(name: String) {
        val target = sheet.value.first ?: return
        if (sheet.value.second) return
        sheet.value = target to true
        viewModelScope.launch {
            when (target) {
                is CatalogSheet.NewCategory ->
                    createCategory(name, target.parentId)
                        .onSuccess { category ->
                            messages.success(UiText.Res(R.string.catalog_category_created, listOf(category.name)))
                            expanded.value = category.id
                            // A new category is empty: go straight to its first topic.
                            sheet.value = CatalogSheet.NewTopic(category.id, category.name) to false
                        }.onFailure { fail(target, it) }
                is CatalogSheet.NewTopic ->
                    createTopic(target.categoryId, name)
                        .onSuccess { topic ->
                            messages.success(UiText.Res(R.string.catalog_topic_created, listOf(topic.name)))
                            expanded.value = topic.categoryId
                            sheet.value = null to false
                        }.onFailure { fail(target, it) }
            }
        }
    }

    /** The sheet stays open so the name can be fixed (e.g. SLUG_TAKEN). */
    private fun fail(
        target: CatalogSheet,
        error: Throwable,
    ) {
        sheet.value = target to false
        messages.error(errorText((error as? AppException)?.code))
    }
}
