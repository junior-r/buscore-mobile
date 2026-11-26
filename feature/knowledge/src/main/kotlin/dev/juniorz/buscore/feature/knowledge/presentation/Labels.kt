package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.compose.runtime.Composable
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.asString
import dev.juniorz.buscore.feature.knowledge.R

/** Message ids for the backend enums (unknown values fall back to the raw value). */
private val KINDS =
    mapOf(
        "COMPONENT" to R.string.kind_component,
        "RAIL" to R.string.kind_rail,
        "SIGNAL" to R.string.kind_signal,
        "CIRCUIT_STAGE" to R.string.kind_circuit_stage,
        "TOPOLOGY" to R.string.kind_topology,
        "PROCEDURE" to R.string.kind_procedure,
        "MEASUREMENT_POINT" to R.string.kind_measurement_point,
        "FAILURE_MODE" to R.string.kind_failure_mode,
        "TOOL" to R.string.kind_tool,
        "PRINCIPLE" to R.string.kind_principle,
    )

private val RELATIONS =
    mapOf(
        "PART_OF" to (R.string.rel_part_of_out to R.string.rel_part_of_in),
        "POWERS" to (R.string.rel_powers_out to R.string.rel_powers_in),
        "ENABLES" to (R.string.rel_enables_out to R.string.rel_enables_in),
        "DRIVES" to (R.string.rel_drives_out to R.string.rel_drives_in),
        "CONTROLS" to (R.string.rel_controls_out to R.string.rel_controls_in),
        "FEEDS_BACK" to (R.string.rel_feeds_back_out to R.string.rel_feeds_back_in),
        "PRECEDES" to (R.string.rel_precedes_out to R.string.rel_precedes_in),
        "MEASURED_AT" to (R.string.rel_measured_at_out to R.string.rel_measured_at_in),
        "FAILS_AS" to (R.string.rel_fails_as_out to R.string.rel_fails_as_in),
        "DIAGNOSED_BY" to (R.string.rel_diagnosed_by_out to R.string.rel_diagnosed_by_in),
        "SIMILAR_TO" to (R.string.rel_similar_to to R.string.rel_similar_to),
        "IS_A" to (R.string.rel_is_a_out to R.string.rel_is_a_in),
    )

fun kindText(kind: String): UiText = KINDS[kind]?.let { UiText.Res(it) } ?: UiText.Raw(kind)

/** Relation read from the current concept's side. */
fun relationText(
    type: String,
    outgoing: Boolean,
): UiText = RELATIONS[type]?.let { UiText.Res(if (outgoing) it.first else it.second) } ?: UiText.Raw(type)

@Composable
fun kindLabel(kind: String): String = kindText(kind).asString()

@Composable
fun relationLabel(
    type: String,
    outgoing: Boolean,
): String = relationText(type, outgoing).asString()

/** mm:ss (h:mm:ss past one hour). */
fun formatClock(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
