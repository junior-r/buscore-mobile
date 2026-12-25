package dev.juniorz.buscore.feature.session.presentation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.core.designsystem.GradientProgress
import dev.juniorz.buscore.core.designsystem.MonoStyle
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.domain.conceptMapMermaid
import dev.juniorz.buscore.core.model.JobProgress
import dev.juniorz.buscore.core.model.KeyComponent
import dev.juniorz.buscore.core.model.SessionVisual
import dev.juniorz.buscore.core.model.TimelineSection
import dev.juniorz.buscore.core.model.VisualKind
import dev.juniorz.buscore.core.model.VisualStatus
import dev.juniorz.buscore.feature.session.R

/** Processing state with its percent, the place in the upload queue and what is happening now. */
@Composable
fun JobProgressCard(
    job: JobProgress,
    modifier: Modifier = Modifier,
) {
    val pct = progressPercent(job)
    val waiting = job.state == "WAITING_TRANSCRIPTION_API"
    val detail =
        when (val d = progressDetail(job)) {
            is ProgressDetail.Ahead -> pluralStringResource(R.plurals.job_queue_ahead, d.count, d.count)
            ProgressDetail.NextInLine -> stringResource(R.string.job_next_in_line)
            ProgressDetail.GpuQueued -> stringResource(R.string.job_gpu_queued)
            is ProgressDetail.Step -> jobStateHint(d.state)?.let { stringResource(it) }
        }
    BcCard(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StatusPill(
                stringResource(jobStateLabel(job.state)),
                tone = if (waiting) Tone.Warn else Tone.Info,
                pulse = true,
                modifier = Modifier.weight(1f, fill = false),
            )
            Box(Modifier.weight(1f))
            if (pct != null) Text(stringResource(R.string.job_percent, pct), style = MonoStyle)
        }
        if (pct != null) GradientProgress(pct / 100f)
        detail?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
}

/** Visuals tab: AI suggestions and the picker for owners/admins, then every visual of the class. */
@Composable
fun VisualsTab(
    state: VisualsState,
    onIntent: (SessionIntent) -> Unit,
    onSeek: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    var picker by rememberSaveable { mutableStateOf(false) }
    var expanded by remember { mutableStateOf<SessionVisual?>(null) }
    LazyColumn(modifier, contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (state.canRequest) {
            item(key = "actions") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = { picker = true }) {
                        Icon(BcIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text(stringResource(R.string.visuals_new), Modifier.padding(start = 6.dp))
                    }
                    if (state.suggestions == null) {
                        TextButton(onClick = { onIntent(SessionIntent.Suggest) }, enabled = !state.suggesting) {
                            Icon(BcIcons.Sparkles, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(stringResource(R.string.visuals_suggest), Modifier.padding(start = 6.dp))
                        }
                    }
                }
            }
            state.suggestions?.let { run -> item(key = "suggestions") { SuggestionsCard(state, run, onIntent) } }
        }
        if (state.loaded && state.items.isEmpty()) {
            item(key = "empty") {
                EmptyState(
                    BcIcons.Sparkles,
                    stringResource(R.string.visuals_empty_title),
                    body = stringResource(R.string.visuals_empty_body),
                )
            }
        }
        items(state.items, key = { it.id }) { visual -> VisualCard(visual, onSeek = onSeek, onExpand = { expanded = visual }) }
    }
    if (picker) {
        VisualPickerSheet(
            busy = state.requesting != null,
            onDismiss = { picker = false },
            onGenerate = { kind, focus ->
                onIntent(SessionIntent.RequestVisual(kind, focus))
                picker = false
            },
        )
    }
    expanded?.let { v ->
        val title = v.title ?: stringResource(kindName(v.kind))
        val graph = v.circuit
        if (graph != null) {
            CircuitDialog(title, CircuitScene.Circuit(graph)) { expanded = null }
        } else {
            v.mermaid?.let { FullscreenDiagram(title, it) { expanded = null } }
        }
    }
}

@Composable
private fun SuggestionsCard(
    state: VisualsState,
    run: dev.juniorz.buscore.core.model.SuggestionRun,
    onIntent: (SessionIntent) -> Unit,
) {
    BcCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(BcIcons.Sparkles, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
            Text(
                stringResource(R.string.visuals_suggestions),
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.weight(1f).padding(start = 8.dp),
            )
            if (run.status == VisualStatus.READY || run.status == VisualStatus.FAILED) {
                TextButton(onClick = {
                    onIntent(SessionIntent.Suggest)
                }, enabled = !state.suggesting) { Text(stringResource(R.string.visuals_suggest_again)) }
            }
        }
        when (run.status) {
            VisualStatus.PENDING -> Notice(stringResource(R.string.visuals_suggestions_pending), tone = Tone.Info)
            VisualStatus.WAITING_QUOTA -> Notice(stringResource(R.string.visuals_suggestions_waiting), tone = Tone.Warn)
            VisualStatus.FAILED -> Notice(run.statusReason ?: stringResource(R.string.visuals_suggestions_failed), tone = Tone.Danger)
            VisualStatus.READY ->
                run.items.forEach { s ->
                    val done = state.items.any { it.kind == s.kind && it.status != VisualStatus.FAILED }
                    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(s.title, style = MaterialTheme.typography.bodyMedium)
                            Text(
                                stringResource(kindTexts(s.kind).name) + " · " + s.reason,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(
                            onClick = { onIntent(SessionIntent.RequestVisual(s.kind, s.focus)) },
                            enabled =
                                !done && state.requesting == null,
                        ) {
                            Text(stringResource(R.string.visuals_use))
                        }
                    }
                }
        }
    }
}

/** A circuit graph worth drawing as a schematic (has pieces). */
private val SessionVisual.circuit get() = graph?.takeIf { it.nodes.isNotEmpty() }

@Composable
private fun VisualCard(
    visual: SessionVisual,
    onSeek: (Long) -> Unit,
    onExpand: () -> Unit,
) {
    val name = stringResource(kindName(visual.kind))
    BcCard(Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Top) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(visual.title ?: name, style = MaterialTheme.typography.titleMedium)
                when (visual.status) {
                    VisualStatus.READY -> StatusPill(name, tone = Tone.Accent)
                    VisualStatus.PENDING -> StatusPill(stringResource(R.string.visuals_status_pending), tone = Tone.Info, pulse = true)
                    VisualStatus.WAITING_QUOTA ->
                        StatusPill(
                            stringResource(R.string.visuals_status_waiting),
                            tone = Tone.Warn,
                            pulse = true,
                        )
                    VisualStatus.FAILED -> StatusPill(stringResource(R.string.visuals_status_failed), tone = Tone.Danger)
                }
                visual.focus?.let {
                    Text(
                        stringResource(R.string.visuals_focus, it),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (visual.status == VisualStatus.READY && (visual.mermaid != null || visual.circuit != null)) {
                TextButton(onClick = onExpand) {
                    Text(stringResource(if (visual.circuit != null) R.string.circuit_open else R.string.visuals_expand))
                }
            }
        }
        if (visual.status ==
            VisualStatus.FAILED
        ) {
            visual.statusReason?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
        }
        if (visual.status != VisualStatus.READY) return@BcCard
        if (visual.unsupported) {
            Notice(stringResource(R.string.visuals_unsupported), tone = Tone.Info)
            return@BcCard
        }
        when {
            visual.timeline != null -> visual.timeline!!.forEach { TimelineRow(it, onSeek) }
            visual.components != null -> visual.components!!.forEach { ComponentCard(it, onSeek) }
            visual.circuit != null ->
                Box(Modifier.fillMaxWidth().height(300.dp).clip(MaterialTheme.shapes.small)) {
                    // Circuits draw as a schematic with real symbols; a tap opens the viewer (schematic + 3D board).
                    CircuitView(CircuitScene.Preview(visual.circuit!!), Modifier.fillMaxWidth().height(300.dp))
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(
                                300.dp,
                            ).clickable(onClickLabel = stringResource(R.string.circuit_open), onClick = onExpand),
                    )
                }
            visual.mermaid != null ->
                Box(Modifier.fillMaxWidth().height(260.dp).clip(MaterialTheme.shapes.small)) {
                    MermaidView(visual.mermaid!!, Modifier.fillMaxWidth().height(260.dp))
                    // The inline view is scaled to fit; a tap opens the zoomable one.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .height(
                                260.dp,
                            ).clickable(onClickLabel = stringResource(R.string.visuals_expand), onClick = onExpand),
                    )
                }
        }
    }
}

@Composable
private fun TimelineRow(
    section: TimelineSection,
    onSeek: (Long) -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .clickable(onClickLabel = stringResource(R.string.visuals_jump, formatClock(section.startMs))) { onSeek(section.startMs) }
            .padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(formatClock(section.startMs), style = MonoStyle, color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(52.dp))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(section.title, style = MaterialTheme.typography.titleSmall)
            Text(section.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            if (section.keyTerms.isNotEmpty()) {
                Text(
                    section.keyTerms.joinToString(" · "),
                    style = MonoStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ComponentCard(
    c: KeyComponent,
    onSeek: (Long) -> Unit,
) {
    Column(
        Modifier
            .fillMaxWidth()
            .border(BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant), MaterialTheme.shapes.medium)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                Modifier
                    .size(
                        width = 72.dp,
                        height = 48.dp,
                    ).clip(MaterialTheme.shapes.small)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    componentSymbol(c.symbol),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(width = 56.dp, height = 36.dp),
                )
            }
            Column {
                Text(c.name, style = MaterialTheme.typography.titleSmall)
                c.partNumber?.let { Text(it, style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
        }
        var show3d by remember { mutableStateOf(false) }
        TextButton(onClick = { show3d = true }) {
            Icon(BcIcons.Box, contentDescription = null, modifier = Modifier.size(16.dp))
            Text(" " + stringResource(R.string.circuit_open_3d))
        }
        if (show3d) CircuitDialog(c.partNumber ?: c.name, CircuitScene.Part(c.pkg, c.symbol, c.partNumber ?: c.name)) { show3d = false }
        Field(R.string.component_role, c.role)
        Field(R.string.component_why, c.whyCritical)
        Field(R.string.component_values, c.typicalValues)
        Field(R.string.component_symptoms, c.failureSymptoms)
        Field(R.string.component_test, c.howToTest)
        Row(
            Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.small)
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .clickable(onClickLabel = stringResource(R.string.visuals_jump, formatClock(c.startMs))) { onSeek(c.startMs) }
                .padding(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(BcIcons.Play, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
            Text(
                formatClock(c.startMs) + " «" + c.quote + "»",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun Field(
    label: Int,
    value: String?,
) {
    if (value.isNullOrBlank()) return
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium)
    }
}

/** Every kind with what it shows and an example, grouped; optional focus; one generate button. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VisualPickerSheet(
    busy: Boolean,
    onDismiss: () -> Unit,
    onGenerate: (VisualKind, String?) -> Unit,
) {
    var kind by rememberSaveable { mutableStateOf(VisualKind.MIND_MAP) }
    var focus by rememberSaveable { mutableStateOf("") }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)) {
        Column(Modifier.padding(horizontal = 16.dp).navigationBarsPadding()) {
            Column(
                Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(stringResource(R.string.visuals_picker_title), style = MaterialTheme.typography.titleLarge)
                Text(
                    stringResource(R.string.visuals_picker_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                listOf(R.string.visuals_group_study to true, R.string.visuals_group_circuit to false).forEach { (group, study) ->
                    Text(
                        stringResource(group).uppercase(),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                    VisualKind.entries.filter { it.study == study }.forEach { k -> KindOption(k, selected = k == kind) { kind = k } }
                }
                OutlinedTextField(
                    value = focus,
                    onValueChange = { focus = it.take(160) },
                    label = { Text(stringResource(R.string.visuals_focus_label)) },
                    placeholder = { Text(stringResource(R.string.visuals_focus_placeholder)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            Button(onClick = {
                onGenerate(kind, focus.ifBlank { null })
            }, enabled = !busy, modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                Text(stringResource(R.string.visuals_generate) + " · " + stringResource(kindTexts(kind).name))
            }
        }
    }
}

@Composable
private fun KindOption(
    kind: VisualKind,
    selected: Boolean,
    onSelect: () -> Unit,
) {
    val texts = kindTexts(kind)
    val colors = MaterialTheme.colorScheme
    Column(
        Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .border(
                BorderStroke(if (selected) 2.dp else 1.dp, if (selected) colors.primary else colors.outlineVariant),
                MaterialTheme.shapes.medium,
            ).background(if (selected) colors.primaryContainer else colors.surface)
            .clickable(onClick = onSelect)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(stringResource(texts.name), style = MaterialTheme.typography.titleSmall)
        Text(stringResource(texts.help), style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        Text(stringResource(R.string.visuals_example, stringResource(texts.example)), style = MonoStyle, color = colors.onSurfaceVariant)
    }
}

/** Concept map tab: the class's concepts and relations as a static, zoomable Mermaid map. */
@Composable
fun ConceptMapTab(
    state: VisualsState,
    modifier: Modifier = Modifier,
) {
    val map = state.conceptMap
    var expanded by remember { mutableStateOf(false) }
    if (map == null || map.nodes.isEmpty()) {
        Column(modifier.padding(16.dp)) {
            if (state.loaded) {
                EmptyState(
                    BcIcons.Lightbulb,
                    stringResource(R.string.map_empty_title),
                    body = stringResource(R.string.map_empty_body),
                )
            }
        }
        return
    }
    val resources = LocalResources.current
    val source = remember(map) { conceptMapMermaid(map) { resources.getString(relationLabel(it)) } }
    Column(modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.session_tab_map), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            TextButton(onClick = { expanded = true }) { Text(stringResource(R.string.visuals_expand)) }
        }
        Box(Modifier.fillMaxWidth().weight(1f).clip(MaterialTheme.shapes.medium)) {
            MermaidView(source, Modifier.fillMaxSize(), zoomable = true)
        }
    }
    if (expanded) FullscreenDiagram(stringResource(R.string.session_tab_map), source) { expanded = false }
}
