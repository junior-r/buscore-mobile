package dev.juniorz.buscore.core.model

/** Where a photo's optional AI analysis stands. Nothing is sent unless the user asks (NONE). */
enum class PhotoAnalysisState { NONE, QUEUED, RUNNING, WAITING, DONE, FAILED }

/** quick: OpenRouter :free; detailed: the owner's Claude subscription first (decided by the server). */
enum class AnalysisDepth(
    val wire: String,
) {
    QUICK("quick"),
    DETAILED("detailed"),
}

data class PhotoComponent(
    val kind: String,
    val designator: String?,
    val marking: String?,
    val notes: String?,
)

data class PhotoIssue(
    val issue: String,
    val reason: String,
)

data class PhotoAnalysis(
    val title: String,
    val summary: String,
    val components: List<PhotoComponent>,
    val observations: List<String>,
    val possibleIssues: List<PhotoIssue>,
    val suggestedTags: List<String>,
    val confidence: Double,
)

/**
 * A photo taken with BusCore. The image lives in the shared gallery (Pictures/BusCore, survives an
 * uninstall); BusCore keeps its name, tags, topic link and analysis in Room.
 */
data class Photo(
    val id: String,
    val name: String,
    /** content:// URI in MediaStore. */
    val contentUri: String,
    val tags: List<String>,
    val topicId: String?,
    val createdAtMs: Long,
    val analysisState: PhotoAnalysisState,
    val analysisDepth: AnalysisDepth?,
    val analysis: PhotoAnalysis?,
    val analysisProvider: String?,
    val analyzedAtMs: Long?,
    /** Backend problem code of the last failure (UNSUPPORTED_PHOTO, AI_UNAVAILABLE…). */
    val analysisError: String?,
)
