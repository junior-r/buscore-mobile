@file:Suppress("ktlint:standard:max-line-length") // SVG path data

package dev.juniorz.buscore.feature.session.presentation

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp
import dev.juniorz.buscore.core.model.VisualKind
import dev.juniorz.buscore.feature.session.R

/** Name, what it shows and a short example of each visual kind (the picker explains every option). */
data class KindTexts(
    @param:StringRes val name: Int,
    @param:StringRes val help: Int,
    @param:StringRes val example: Int,
)

/** Display name of a kind; null = a kind this app version does not know yet. */
@StringRes
fun kindName(kind: VisualKind?): Int = kind?.let { kindTexts(it).name } ?: R.string.visuals_kind_unsupported

fun kindTexts(kind: VisualKind): KindTexts =
    when (kind) {
        VisualKind.MIND_MAP -> KindTexts(R.string.kind_MIND_MAP, R.string.kind_help_MIND_MAP, R.string.kind_example_MIND_MAP)
        VisualKind.KEY_COMPONENTS ->
            KindTexts(
                R.string.kind_KEY_COMPONENTS,
                R.string.kind_help_KEY_COMPONENTS,
                R.string.kind_example_KEY_COMPONENTS,
            )
        VisualKind.DIAGNOSTIC_FLOW ->
            KindTexts(
                R.string.kind_DIAGNOSTIC_FLOW,
                R.string.kind_help_DIAGNOSTIC_FLOW,
                R.string.kind_example_DIAGNOSTIC_FLOW,
            )
        VisualKind.CLASS_TIMELINE ->
            KindTexts(
                R.string.kind_CLASS_TIMELINE,
                R.string.kind_help_CLASS_TIMELINE,
                R.string.kind_example_CLASS_TIMELINE,
            )
        VisualKind.POWER_TREE -> KindTexts(R.string.kind_POWER_TREE, R.string.kind_help_POWER_TREE, R.string.kind_example_POWER_TREE)
        VisualKind.POWER_SEQUENCE ->
            KindTexts(
                R.string.kind_POWER_SEQUENCE,
                R.string.kind_help_POWER_SEQUENCE,
                R.string.kind_example_POWER_SEQUENCE,
            )
        VisualKind.BLOCK -> KindTexts(R.string.kind_BLOCK, R.string.kind_help_BLOCK, R.string.kind_example_BLOCK)
        VisualKind.SIGNAL_FLOW -> KindTexts(R.string.kind_SIGNAL_FLOW, R.string.kind_help_SIGNAL_FLOW, R.string.kind_example_SIGNAL_FLOW)
        VisualKind.STAGE_TOPOLOGY ->
            KindTexts(
                R.string.kind_STAGE_TOPOLOGY,
                R.string.kind_help_STAGE_TOPOLOGY,
                R.string.kind_example_STAGE_TOPOLOGY,
            )
    }

@StringRes
fun relationLabel(type: String): Int =
    when (type) {
        "PART_OF" -> R.string.rel_PART_OF
        "POWERS" -> R.string.rel_POWERS
        "ENABLES" -> R.string.rel_ENABLES
        "DRIVES" -> R.string.rel_DRIVES
        "CONTROLS" -> R.string.rel_CONTROLS
        "FEEDS_BACK" -> R.string.rel_FEEDS_BACK
        "PRECEDES" -> R.string.rel_PRECEDES
        "MEASURED_AT" -> R.string.rel_MEASURED_AT
        "FAILS_AS" -> R.string.rel_FAILS_AS
        else -> R.string.rel_DIAGNOSED_BY
    }

@StringRes
fun jobStateLabel(state: String): Int =
    when (state) {
        "UPLOADING" -> R.string.job_UPLOADING
        "UPLOADED" -> R.string.job_UPLOADED
        "PREPARING" -> R.string.job_PREPARING
        "READY_FOR_TRANSCRIPTION" -> R.string.job_READY_FOR_TRANSCRIPTION
        "SUBMITTING" -> R.string.job_SUBMITTING
        "WAITING_TRANSCRIPTION_API" -> R.string.job_WAITING_TRANSCRIPTION_API
        "TRANSCRIBING_REMOTE" -> R.string.job_TRANSCRIBING_REMOTE
        "TRANSCRIPT_RECEIVED" -> R.string.job_TRANSCRIPT_RECEIVED
        "INDEXING" -> R.string.job_INDEXING
        "ENRICHING" -> R.string.job_ENRICHING
        "FAILED_PERMANENT" -> R.string.job_FAILED_PERMANENT
        "CANCELLED" -> R.string.job_CANCELLED
        else -> R.string.job_other
    }

@StringRes
fun jobStateHint(state: String): Int? =
    when (state) {
        "UPLOADING" -> R.string.job_hint_UPLOADING
        "UPLOADED" -> R.string.job_hint_UPLOADED
        "PREPARING" -> R.string.job_hint_PREPARING
        "READY_FOR_TRANSCRIPTION" -> R.string.job_hint_READY_FOR_TRANSCRIPTION
        "SUBMITTING" -> R.string.job_hint_SUBMITTING
        "WAITING_TRANSCRIPTION_API" -> R.string.job_hint_WAITING_TRANSCRIPTION_API
        "TRANSCRIBING_REMOTE" -> R.string.job_hint_TRANSCRIBING_REMOTE
        "TRANSCRIPT_RECEIVED" -> R.string.job_hint_TRANSCRIPT_RECEIVED
        "INDEXING" -> R.string.job_hint_INDEXING
        "ENRICHING" -> R.string.job_hint_ENRICHING
        else -> null
    }

/**
 * Schematic symbols for component cards (same drawings as the web app: viewport 64×40, stroke
 * only), so no images come from the internet. Unknown symbols draw a generic part.
 */
private val SYMBOL_PATHS =
    mapOf(
        "RESISTOR" to "M4 20h12l3-6 6 12 6-12 6 12 6-12 3 6h14",
        "CAPACITOR" to "M4 20h24M28 8v24M36 8v24M36 20h24",
        "CAPACITOR_POLARIZED" to "M4 20h24M28 8v24M38 8q-4 12 0 24M36 20h24M18 10h6M21 7v6",
        "INDUCTOR" to "M4 20h10a5 5 0 0 1 10 0a5 5 0 0 1 10 0a5 5 0 0 1 10 0a5 5 0 0 1 10 0h10",
        "DIODE" to "M4 20h20M24 8v24l16-12zM40 8v24M40 20h20",
        "ZENER" to "M4 20h20M24 8v24l16-12zM36 6l4 2v24l4 2M40 20h20",
        "SCHOTTKY" to "M4 20h20M24 8v24l16-12zM44 10h-4v20h-4M40 20h20M44 10v3M36 30v-3",
        "LED" to "M4 20h20M24 8v24l16-12zM40 8v24M40 20h20M44 6l6-5M48 9l6-5",
        "FUSE" to "M4 20h12M16 13h32v14H16zM16 20h32M48 20h12",
        "CRYSTAL" to "M4 20h18M22 10v20M42 10v20M27 8h10v24H27zM42 20h18",
        "TRANSFORMER" to
            "M4 10h12a4 4 0 0 1 0 8a4 4 0 0 1 0 8a4 4 0 0 1 0 8H4M28 6v30M34 6v30M60 10H48a4 4 0 0 0 0 8a4 4 0 0 0 0 8a4 4 0 0 0 0 8h12",
        "MOSFET_N" to "M4 28h18M22 12v18M27 10v4M27 18v4M27 26v4M27 12h17V4M27 28h17v8M27 20h9M31 17l5 3-5 3M44 20h16",
        "MOSFET_P" to "M4 28h18M22 12v18M27 10v4M27 18v4M27 26v4M27 12h17V4M27 28h17v8M27 20h9M33 17l-5 3 5 3M44 20h16",
        "BJT_NPN" to "M4 20h18M22 8v24M22 14l18-10M22 26l18 10M34 30l6 6-8 0M40 4v-2M40 36v2",
        "BJT_PNP" to "M4 20h18M22 8v24M22 14l18-10M22 26l18 10M28 10l-6 4 8 1M40 4v-2M40 36v2",
        "IC" to "M18 6h28v28H18zM4 12h14M4 20h14M4 28h14M46 12h14M46 20h14M46 28h14M28 6a4 4 0 0 0 8 0",
        "CONNECTOR" to "M14 6h20v28H14zM34 12h26M34 20h26M34 28h26M20 12h8M20 20h8M20 28h8",
        "OTHER" to "M4 20h14M18 8h28v24H18zM46 20h14M28 20h8",
    )

private val symbolCache = mutableMapOf<String, ImageVector>()

fun componentSymbol(name: String): ImageVector =
    symbolCache.getOrPut(name) {
        val path = SYMBOL_PATHS[name] ?: SYMBOL_PATHS.getValue("OTHER")
        ImageVector
            .Builder(name, 64.dp, 40.dp, 64f, 40f)
            .addPath(
                PathParser().parsePathString(path).toNodes(),
                stroke = SolidColor(androidx.compose.ui.graphics.Color.Black),
                strokeLineWidth = 2.2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round,
            ).build()
    }
