package dev.juniorz.buscore.core.designsystem

/**
 * Shared wording for backend problem codes (and the client's own NETWORK / HTTP_5xx). Screens map
 * their specific codes first and fall back here; copy is chosen by code, never by the server title.
 */
fun errorText(code: String?): UiText =
    UiText.Res(
        when {
            code == null -> R.string.bc_error_generic
            code == "NETWORK" -> R.string.bc_error_network
            code.startsWith("HTTP_5") -> R.string.bc_error_server
            else ->
                when (code) {
                    "UNAUTHENTICATED", "SESSION_INVALID", "REFRESH_TOKEN_REUSED" -> R.string.bc_error_unauthenticated
                    "FORBIDDEN" -> R.string.bc_error_forbidden
                    in NOT_FOUND_CODES -> R.string.bc_error_not_found
                    "RATE_LIMITED" -> R.string.bc_error_rate_limited
                    "VALIDATION_FAILED", "INVALID_INPUT" -> R.string.bc_error_validation
                    "QUERY_TOO_SHORT" -> R.string.bc_error_query_too_short
                    "QUESTION_TOO_SHORT" -> R.string.bc_error_question_too_short
                    "LIVE_ENGINE_UNAVAILABLE" -> R.string.bc_error_live_engine
                    "EXTERNAL_AI_NOT_ALLOWED" -> R.string.bc_error_external_ai
                    "DUPLICATE_CONTENT" -> R.string.bc_error_duplicate
                    "EMPTY_FILE" -> R.string.bc_error_empty_file
                    "DOWNLOAD_LINK_EXPIRED" -> R.string.bc_error_link_expired
                    "SLUG_TAKEN" -> R.string.bc_error_name_taken
                    "ROOT_CATEGORY_FORBIDDEN" -> R.string.bc_error_root_category
                    "CATEGORY_TOO_DEEP" -> R.string.bc_error_too_deep
                    "INVALID_NAME", "INVALID_SLUG" -> R.string.bc_error_invalid_name
                    "TIMELINE_CONFLICT", "TIMELINE_MISMATCH" -> R.string.bc_error_timeline_conflict
                    "ASSET_BUSY" -> R.string.bc_error_asset_busy
                    else -> R.string.bc_error_generic
                }
        },
    )

private val NOT_FOUND_CODES =
    setOf("NOT_FOUND", "SESSION_NOT_FOUND", "CONCEPT_NOT_FOUND", "TOPIC_NOT_FOUND", "CATEGORY_NOT_FOUND", "ASSET_NOT_FOUND")
