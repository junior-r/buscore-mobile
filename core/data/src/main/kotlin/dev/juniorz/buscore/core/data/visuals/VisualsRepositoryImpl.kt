package dev.juniorz.buscore.core.data.visuals

import dev.juniorz.buscore.core.domain.VisualsRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.CircuitEdge
import dev.juniorz.buscore.core.model.CircuitGraph
import dev.juniorz.buscore.core.model.CircuitNode
import dev.juniorz.buscore.core.model.ConceptMapData
import dev.juniorz.buscore.core.model.ConceptMapEdge
import dev.juniorz.buscore.core.model.ConceptMapNode
import dev.juniorz.buscore.core.model.KeyComponent
import dev.juniorz.buscore.core.model.SessionVisual
import dev.juniorz.buscore.core.model.SuggestionRun
import dev.juniorz.buscore.core.model.TimelineSection
import dev.juniorz.buscore.core.model.VisualKind
import dev.juniorz.buscore.core.model.VisualStatus
import dev.juniorz.buscore.core.model.VisualSuggestion
import dev.juniorz.buscore.core.network.VisualsApi
import dev.juniorz.buscore.core.network.generated.model.ConceptMapOutput
import dev.juniorz.buscore.core.network.generated.model.RequestSchematic
import dev.juniorz.buscore.core.network.generated.model.SchematicListOutputItemsInner
import dev.juniorz.buscore.core.network.generated.model.VisualSuggestionRunOutput
import dev.juniorz.buscore.core.network.problemCode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

/** Online only: visuals are generated on the server and change while the user waits. */
class VisualsRepositoryImpl(
    private val api: VisualsApi,
    private val io: CoroutineDispatcher,
) : VisualsRepository {
    override suspend fun visuals(sessionId: String) = result { api.visuals(sessionId).items.map { it.toModel() } }

    override suspend fun request(
        sessionId: String,
        kind: VisualKind,
        focus: String?,
    ) = result {
        val wire = RequestSchematic.Kind.entries.first { it.value == kind.name }
        api.request(sessionId, RequestSchematic(kind = wire, focus = focus?.trim()?.takeIf { it.isNotEmpty() }))
        Unit
    }

    override suspend fun suggestions(sessionId: String) = result { api.suggestions(sessionId).run?.toModel() }

    override suspend fun suggest(sessionId: String) =
        result {
            api.suggest(sessionId)
            Unit
        }

    override suspend fun conceptMap(sessionId: String) = result { api.conceptMap(sessionId).toModel() }

    private suspend fun <T> result(block: suspend () -> T): Result<T> =
        withContext(io) {
            try {
                Result.success(block())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(AppException(e.problemCode()))
            }
        }
}

private fun kindOf(value: String): VisualKind? = VisualKind.entries.firstOrNull { it.name == value }

private fun statusOf(value: String): VisualStatus = VisualStatus.entries.firstOrNull { it.name == value } ?: VisualStatus.PENDING

/**
 * Kinds this app version does not know yet (newer backend; the generated enum decodes them as
 * UNKNOWN_DEFAULT_OPEN_API) keep their title and status but no content: the UI points to the web.
 */
internal fun SchematicListOutputItemsInner.toModel(): SessionVisual {
    val kind = kindOf(kind.value)
    if (kind == null) {
        return SessionVisual(
            id = id,
            kind = null,
            status = statusOf(status.value),
            statusReason = statusReason,
            title = title,
            focus = focus,
            mermaid = null,
            timeline = null,
            components = null,
            graph = null,
        )
    }
    return SessionVisual(
        id = id,
        kind = kind,
        status = statusOf(status.value),
        statusReason = statusReason,
        title = title,
        focus = focus,
        mermaid = mermaid,
        timeline =
            timeline?.sections?.map {
                TimelineSection(it.title, it.summary, it.startMs.toLong(), it.keyTerms)
            },
        components =
            components?.components?.map {
                KeyComponent(
                    name = it.name,
                    symbol = it.symbol.value,
                    pkg = it.pkg?.value,
                    partNumber = it.partNumber,
                    role = it.role,
                    whyCritical = it.whyCritical,
                    typicalValues = it.typicalValues,
                    failureSymptoms = it.failureSymptoms,
                    howToTest = it.howToTest,
                    quote = it.evidence.quote,
                    startMs = it.startMs.toLong(),
                )
            },
        graph =
            graph?.let { g ->
                CircuitGraph(
                    topDown = g.kind.value == VisualKind.POWER_TREE.name,
                    nodes = g.nodes.map { CircuitNode(it.id, it.label, it.type.value, it.symbol?.value, it.pkg?.value, it.voltage) },
                    edges = g.edges.map { CircuitEdge(it.from, it.to, it.type.value, it.label) },
                )
            },
    )
}

internal fun VisualSuggestionRunOutput.toModel() =
    SuggestionRun(
        status = statusOf(status.value),
        statusReason = statusReason,
        items = items.orEmpty().mapNotNull { s -> kindOf(s.kind.value)?.let { VisualSuggestion(it, s.title, s.reason, s.focus) } },
    )

internal fun ConceptMapOutput.toModel() =
    ConceptMapData(
        nodes = nodes.map { ConceptMapNode(it.id, it.name, it.verified, it.firstMs?.toLong()) },
        edges = edges.map { ConceptMapEdge(it.from, it.to, it.type) },
    )
