package dev.juniorz.buscore.core.model

/** Processing progress the server sends with each job (percent bar and what the user waits for). */
data class JobProgress(
    val state: String,
    /** Overall 0..1; null when there is no bar (failed, cancelled). */
    val progress: Double?,
    val queueAhead: Int?,
    /** While transcribing: QUEUED = waiting for the transcription GPU. */
    val remoteStatus: String?,
)

/** Visual kinds; study visuals first (they suit any class), then circuit diagrams. */
enum class VisualKind(
    val study: Boolean,
) {
    MIND_MAP(true),
    KEY_COMPONENTS(true),
    DIAGNOSTIC_FLOW(true),
    CLASS_TIMELINE(true),
    POWER_TREE(false),
    POWER_SEQUENCE(false),
    BLOCK(false),
    SIGNAL_FLOW(false),
    STAGE_TOPOLOGY(false),
}

enum class VisualStatus { PENDING, WAITING_QUOTA, READY, FAILED }

/**
 * One generated visual of a class. Exactly one of [mermaid], [timeline], [components] is set when
 * READY, except for kinds this app version does not know ([kind] null): those are listed without
 * content and point the user to the web app.
 */
data class SessionVisual(
    val id: String,
    val kind: VisualKind?,
    val status: VisualStatus,
    val statusReason: String?,
    val title: String?,
    val focus: String?,
    val mermaid: String?,
    val timeline: List<TimelineSection>?,
    val components: List<KeyComponent>?,
    /** Circuit kinds: the pieces and links behind the drawing (schematic and 3D board views). */
    val graph: CircuitGraph?,
) {
    val generating: Boolean get() = status == VisualStatus.PENDING || status == VisualStatus.WAITING_QUOTA

    /** A kind added by a newer backend: this app version cannot draw it. */
    val unsupported: Boolean get() = kind == null
}

data class TimelineSection(
    val title: String,
    val summary: String,
    val startMs: Long,
    val keyTerms: List<String>,
)

data class KeyComponent(
    val name: String,
    /** Schematic symbol name (MOSFET_N, DIODE, …); unknown names draw a generic box. */
    val symbol: String,
    /** Physical package in the parts catalog (TO_252, SOIC_8, …); null = default for the symbol. */
    val pkg: String?,
    val partNumber: String?,
    val role: String,
    val whyCritical: String,
    val typicalValues: String?,
    val failureSymptoms: String?,
    val howToTest: String?,
    val quote: String,
    val startMs: Long,
)

/** A circuit as pieces and typed links; drawn by the offline circuit viewer. */
data class CircuitGraph(
    /** Power trees read top-down; the other graphs left to right. */
    val topDown: Boolean,
    val nodes: List<CircuitNode>,
    val edges: List<CircuitEdge>,
)

data class CircuitNode(
    val id: String,
    val label: String,
    /** RAIL, SIGNAL, IC, COMPONENT, CONNECTOR, STAGE, BLOCK. */
    val type: String,
    val symbol: String?,
    val pkg: String?,
    val voltage: String?,
)

data class CircuitEdge(
    val from: String,
    val to: String,
    /** POWERS, SIGNAL, ENABLES, FEEDS, PART_OF. */
    val type: String,
    val label: String?,
)

data class VisualSuggestion(
    val kind: VisualKind,
    val title: String,
    val reason: String,
    val focus: String?,
)

data class SuggestionRun(
    val status: VisualStatus,
    val statusReason: String?,
    val items: List<VisualSuggestion>,
)

data class ConceptMapData(
    val nodes: List<ConceptMapNode>,
    val edges: List<ConceptMapEdge>,
)

data class ConceptMapNode(
    val id: String,
    val name: String,
    val verified: Boolean,
    val firstMs: Long?,
)

data class ConceptMapEdge(
    val from: String,
    val to: String,
    /** PART_OF, POWERS, ENABLES, … */
    val type: String,
)
