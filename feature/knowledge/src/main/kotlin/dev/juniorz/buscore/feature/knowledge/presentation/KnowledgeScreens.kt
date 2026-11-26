package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BcListRow
import dev.juniorz.buscore.core.designsystem.BcRefreshBox
import dev.juniorz.buscore.core.designsystem.BusCore
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.core.designsystem.MonoStyle
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.SectionHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.model.ConceptSummary
import dev.juniorz.buscore.core.model.SearchHit
import dev.juniorz.buscore.feature.knowledge.R
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

private val Gutter = Modifier.padding(horizontal = 16.dp)

@Composable
fun SearchRoute(
    onSession: (sessionId: String) -> Unit,
    onConcept: (conceptId: String) -> Unit,
    onConcepts: () -> Unit,
    onAsk: () -> Unit,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item { ScreenHeader(title = stringResource(R.string.search_title), eyebrow = stringResource(R.string.knowledge_eyebrow)) }
        item {
            OutlinedTextField(
                value = state.query,
                onValueChange = { viewModel.onIntent(SearchIntent.Edit(it)) },
                placeholder = { Text(stringResource(R.string.search_placeholder), maxLines = 1) },
                leadingIcon = { Icon(BcIcons.Search, contentDescription = null) },
                singleLine = true,
                shape = MaterialTheme.shapes.extraLarge,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.onIntent(SearchIntent.Submit) }),
                modifier = Gutter.fillMaxWidth(),
            )
        }
        item {
            Row(Gutter, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShortcutChip(stringResource(R.string.ask_title), BcIcons.Ask, onAsk)
                ShortcutChip(stringResource(R.string.concepts_title), BcIcons.Lightbulb, onConcepts)
            }
        }
        if (state.searching) item { LinearProgressIndicator(Gutter.fillMaxWidth()) }
        val result = state.result
        if (result == null) {
            if (!state.searching) {
                item {
                    EmptyState(
                        BcIcons.Search,
                        stringResource(R.string.search_empty_title),
                        body = stringResource(R.string.search_empty_body),
                    )
                }
            }
            return@LazyColumn
        }
        if (result.fromCache) item { Notice(stringResource(R.string.search_from_cache), Gutter, Tone.Warn) }
        if ("semantic" in
            result.degraded
        ) {
            item { Notice(stringResource(R.string.search_degraded), Gutter, Tone.Warn) }
        }
        if (result.concepts.isNotEmpty()) {
            item { SectionHeader(stringResource(R.string.concepts_title)) }
            items(result.concepts, key = { "c-${it.id}" }) { c -> ConceptRow(c, onConcept, Modifier.animateItem()) }
        }
        if (result.hits.isEmpty()) {
            item {
                EmptyState(
                    BcIcons.Search,
                    stringResource(R.string.search_no_results, result.query),
                    body = stringResource(R.string.search_no_results_body),
                )
            }
        } else {
            item { SectionHeader(stringResource(R.string.concept_in_class)) }
            items(result.hits, key = {
                "${it.sessionId}-${it.startMs}-${it.snippet.hashCode()}"
            }) { hit -> HitRow(hit, onSession, Modifier.animateItem()) }
        }
    }
}

@Composable
private fun ShortcutChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
) {
    AssistChip(
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp)) },
        shape = MaterialTheme.shapes.extraLarge,
        colors = AssistChipDefaults.assistChipColors(leadingIconContentColor = MaterialTheme.colorScheme.primary),
    )
}

@Composable
private fun HitRow(
    hit: SearchHit,
    onSession: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BcCard(modifier.then(Gutter).fillMaxWidth(), onClick = { onSession(hit.sessionId) }) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Icon(BcIcons.Play, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
                Text(hit.startMs?.let { formatClock(it) } ?: "—", style = MonoStyle, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "${hit.topicName} · ${hit.sessionTitle}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                Text(highlighted(hit), style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    hit.matchedBy.forEach {
                        StatusPill(
                            MATCH_LABELS[it]?.let { id -> stringResource(id) } ?: it,
                            MATCH_TONES[it] ?: Tone.Neutral,
                        )
                    }
                }
            }
        }
    }
}

private val MATCH_LABELS =
    mapOf(
        "semantic" to R.string.match_semantic,
        "keyword" to R.string.match_keyword,
        "term" to R.string.match_term,
        "title" to R.string.match_title,
    )
private val MATCH_TONES = mapOf("semantic" to Tone.Info, "keyword" to Tone.Neutral, "term" to Tone.Accent, "title" to Tone.Success)

@Composable
private fun highlighted(hit: SearchHit): AnnotatedString {
    val mark = BusCore.status.mark
    return buildAnnotatedString {
        append(hit.snippet)
        hit.highlights.forEach { r ->
            if (r.last < hit.snippet.length) {
                addStyle(SpanStyle(fontWeight = FontWeight.SemiBold, background = mark), r.first, r.last + 1)
            }
        }
    }
}

@Composable
fun ConceptsRoute(
    onConcept: (String) -> Unit,
    viewModel: ConceptsViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BcRefreshBox(refreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { ScreenHeader(title = stringResource(R.string.concepts_title), eyebrow = stringResource(R.string.knowledge_eyebrow)) }
            item {
                OutlinedTextField(
                    value = state.filter,
                    onValueChange = viewModel::onFilter,
                    placeholder = { Text(stringResource(R.string.concepts_filter)) },
                    leadingIcon = { Icon(BcIcons.Search, contentDescription = null) },
                    singleLine = true,
                    shape = MaterialTheme.shapes.extraLarge,
                    modifier = Gutter.fillMaxWidth(),
                )
            }
            if (state.offline) item { Notice(stringResource(R.string.knowledge_offline), Gutter, Tone.Warn) }
            if (state.concepts.isEmpty() && !state.refreshing) {
                item {
                    EmptyState(
                        BcIcons.Lightbulb,
                        stringResource(R.string.concepts_empty_title),
                        body = stringResource(R.string.concepts_empty_body),
                    )
                }
            }
            items(state.concepts, key = { it.id }) { c -> ConceptRow(c, onConcept, Modifier.animateItem()) }
        }
    }
}

@Composable
private fun ConceptRow(
    c: ConceptSummary,
    onConcept: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    BcListRow(
        title = c.name,
        onClick = { onConcept(c.id) },
        modifier = modifier.then(Gutter),
        icon = BcIcons.Lightbulb,
        tone = Tone.Warn,
        subtitle = c.definition,
        trailing = { StatusPill(kindLabel(c.kind), Tone.Neutral, modifier = Modifier.padding(top = 6.dp)) },
    )
}

@Composable
fun ConceptDetailRoute(
    conceptId: String,
    onSession: (String) -> Unit,
    onConcept: (String) -> Unit,
    viewModel: ConceptDetailViewModel = koinViewModel(key = conceptId) { parametersOf(conceptId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val concept = state.concept
    Column(Modifier.fillMaxSize()) {
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.offline) Notice(stringResource(R.string.knowledge_offline), Gutter.padding(top = 8.dp), Tone.Warn)
        if (concept == null) {
            EmptyState(
                BcIcons.Lightbulb,
                when {
                    state.gone -> stringResource(R.string.concept_gone)
                    state.loading -> stringResource(R.string.knowledge_loading)
                    else -> stringResource(R.string.concept_offline_unavailable)
                },
            )
            return@Column
        }
        LazyColumn(contentPadding = PaddingValues(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                ScreenHeader(title = concept.summary.name, eyebrow = kindLabel(concept.summary.kind))
                Column(Gutter, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (!concept.summary.verified) StatusPill(stringResource(R.string.concept_unverified), Tone.Warn)
                    Text(
                        concept.summary.definition,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val also = (concept.aliases + concept.partNumbers).distinct().filter { it != concept.summary.name }
                    if (also.isNotEmpty()) {
                        Text(
                            stringResource(R.string.concept_also, also.joinToString(" · ")),
                            style = MonoStyle,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            if (concept.mentions.isNotEmpty()) item { SectionHeader(stringResource(R.string.concept_in_class)) }
            items(concept.mentions, key = { "m-${it.sessionId}-${it.startMs}-${it.quote.hashCode()}" }) { m ->
                BcCard(Gutter.fillMaxWidth(), onClick = { onSession(m.sessionId) }) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(
                            BcIcons.Quote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(stringResource(R.string.concept_quote, m.quote), style = MaterialTheme.typography.bodyMedium)
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(formatClock(m.startMs), style = MonoStyle, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    m.sessionTitle,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            StatusPill(
                                stringResource(if (m.grounded) R.string.concept_quote_verified else R.string.concept_quote_unverified),
                                if (m.grounded) Tone.Success else Tone.Warn,
                            )
                        }
                    }
                }
            }
            if (concept.relations.isNotEmpty()) item { SectionHeader(stringResource(R.string.concept_relations)) }
            items(concept.relations, key = { "r-${it.type}-${it.outgoing}-${it.otherId}" }) { r ->
                BcListRow(
                    title = r.otherName,
                    onClick = { onConcept(r.otherId) },
                    modifier = Gutter,
                    icon = BcIcons.Lightbulb,
                    tone = Tone.Accent,
                    subtitle = relationLabel(r.type, r.outgoing),
                )
            }
            if (concept.measurements.isNotEmpty()) item { SectionHeader(stringResource(R.string.concept_values)) }
            items(concept.measurements, key = { "v-${it.sessionId}-${it.startMs}-${it.value}" }) { v ->
                BcCard(Gutter.fillMaxWidth(), onClick = { onSession(v.sessionId) }) {
                    Text(v.subject, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("${v.value} ${v.unit}", style = MaterialTheme.typography.titleMedium.copy(fontFamily = MonoStyle.fontFamily))
                        v.condition?.let {
                            Text(
                                "($it)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(formatClock(v.startMs), style = MonoStyle, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
