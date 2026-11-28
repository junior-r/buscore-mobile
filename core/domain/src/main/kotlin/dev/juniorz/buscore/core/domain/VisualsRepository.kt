package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.ConceptMapData
import dev.juniorz.buscore.core.model.SessionVisual
import dev.juniorz.buscore.core.model.SuggestionRun
import dev.juniorz.buscore.core.model.VisualKind

/** Diagrams and study visuals of a class (online; generated in the background by the server). */
interface VisualsRepository {
    suspend fun visuals(sessionId: String): Result<List<SessionVisual>>

    /** Owner/admin: generate one (idempotent per kind while one is pending). */
    suspend fun request(
        sessionId: String,
        kind: VisualKind,
        focus: String?,
    ): Result<Unit>

    /** Newest AI suggestion run; null when nobody asked yet. */
    suspend fun suggestions(sessionId: String): Result<SuggestionRun?>

    /** Owner/admin: ask the AI which visuals fit the class. */
    suspend fun suggest(sessionId: String): Result<Unit>

    suspend fun conceptMap(sessionId: String): Result<ConceptMapData>
}
