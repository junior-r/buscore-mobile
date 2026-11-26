package dev.juniorz.buscore.feature.photos.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.UserMessages
import dev.juniorz.buscore.core.designsystem.errorText
import dev.juniorz.buscore.core.domain.LibraryRepository
import dev.juniorz.buscore.core.domain.PhotoImporter
import dev.juniorz.buscore.core.domain.PhotoRepository
import dev.juniorz.buscore.core.model.AnalysisDepth
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.Photo
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.feature.photos.R
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PhotosUiState(
    val loading: Boolean = true,
    val photos: List<Photo> = emptyList(),
)

/** Gallery of BusCore photos (Room); capture registers new ones and opens them. */
class PhotosViewModel(
    private val photos: PhotoRepository,
    private val importer: PhotoImporter,
    private val messages: UserMessages,
) : ViewModel() {
    val state: StateFlow<PhotosUiState> =
        photos
            .photos()
            .map {
                PhotosUiState(loading = false, photos = it)
            }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotosUiState())

    private val _opened = MutableStateFlow<String?>(null)

    /** Id of a photo just captured, for the screen to open once. */
    val opened: StateFlow<String?> = _opened.asStateFlow()

    fun captured(
        contentUri: String,
        defaultName: String,
    ) {
        viewModelScope.launch { _opened.value = photos.register(contentUri, defaultName) }
    }

    fun openedHandled() {
        _opened.value = null
    }

    fun captureFailed() {
        messages.error(UiText.Res(R.string.photos_capture_failed))
    }

    /** A photo picked from the gallery: copied into Pictures/BusCore, then opened like a capture. */
    fun importPicked(
        uri: String,
        defaultName: String,
    ) {
        viewModelScope.launch {
            val copy = importer.import(uri)
            if (copy ==
                null
            ) {
                messages.error(UiText.Res(R.string.photos_import_failed))
            } else {
                _opened.value = photos.register(copy, defaultName)
            }
        }
    }
}

data class PhotoDetailUiState(
    val photo: Photo? = null,
    val topics: List<Topic> = emptyList(),
    val forgotten: Boolean = false,
)

sealed interface PhotoIntent {
    data class Rename(
        val name: String,
    ) : PhotoIntent

    data class AddTags(
        val tags: List<String>,
    ) : PhotoIntent

    data class RemoveTag(
        val tag: String,
    ) : PhotoIntent

    data class LinkTopic(
        val topicId: String?,
    ) : PhotoIntent

    data class Analyze(
        val depth: AnalysisDepth,
    ) : PhotoIntent

    data object Forget : PhotoIntent
}

/** One photo: name, tags, topic link and the optional AI analysis. Errors go to UserMessages. */
class PhotoDetailViewModel(
    private val photoId: String,
    private val photos: PhotoRepository,
    private val library: LibraryRepository,
    private val messages: UserMessages,
) : ViewModel() {
    private val forgotten = MutableStateFlow(false)

    init {
        // Topics are cached per category as the library is browsed: fetch them all for the picker.
        viewModelScope.launch {
            library.refreshCategories()
            library.categories().first().forEach { library.refreshTopics(it.id) }
        }
    }

    val state: StateFlow<PhotoDetailUiState> =
        combine(photos.photo(photoId), library.allTopics(), forgotten) { photo, topics, gone ->
            PhotoDetailUiState(photo, topics, gone)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), PhotoDetailUiState())

    fun onIntent(intent: PhotoIntent) {
        val photo = state.value.photo ?: return
        viewModelScope.launch {
            runCatching {
                when (intent) {
                    is PhotoIntent.Rename -> {
                        photos.rename(photoId, intent.name)
                        messages.success(UiText.Res(R.string.photos_renamed))
                    }
                    is PhotoIntent.AddTags -> photos.setTags(photoId, photo.tags + intent.tags)
                    is PhotoIntent.RemoveTag -> photos.setTags(photoId, photo.tags - intent.tag)
                    is PhotoIntent.LinkTopic -> photos.linkTopic(photoId, intent.topicId)
                    is PhotoIntent.Analyze -> {
                        photos.requestAnalysis(photoId, intent.depth)
                        messages.success(UiText.Res(R.string.photos_analysis_queued))
                    }
                    PhotoIntent.Forget -> {
                        photos.forget(photoId)
                        forgotten.value = true
                    }
                }
            }.onFailure { messages.error(photoErrorText((it as? AppException)?.code)) }
        }
    }
}

/** Photo-specific wording first, then the shared copy for the code. */
fun photoErrorText(code: String?): UiText =
    when (code) {
        "PHOTO_MISSING" -> UiText.Res(R.string.photos_error_missing)
        "UNSUPPORTED_PHOTO", "FILE_TOO_LARGE" -> UiText.Res(R.string.photos_error_unsupported)
        "AI_UNAVAILABLE" -> UiText.Res(R.string.photos_error_ai_unavailable)
        "EXTERNAL_AI_NOT_ALLOWED" -> UiText.Res(R.string.photos_error_external_ai)
        else -> errorText(code)
    }
