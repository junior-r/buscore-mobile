package dev.juniorz.buscore.feature.knowledge.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.model.ConceptSummary
import dev.juniorz.buscore.core.model.SearchHit
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun SearchRoute(
    onSession: (sessionId: String) -> Unit,
    onConcept: (conceptId: String) -> Unit,
    onConcepts: () -> Unit,
    onAsk: () -> Unit,
    viewModel: SearchViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Buscar", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = onAsk) { Text("Preguntar") }
            TextButton(onClick = onConcepts) { Text("Conceptos") }
        }
        OutlinedTextField(
            value = state.query,
            onValueChange = { viewModel.onIntent(SearchIntent.Edit(it)) },
            label = { Text("Término, pieza o pregunta") },
            placeholder = { Text("IRF3205, fase del VRM, ¿qué habilita VCORE?") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { viewModel.onIntent(SearchIntent.Submit) }),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (state.searching) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        state.error?.let { Text(it, Modifier.padding(16.dp), color = MaterialTheme.colorScheme.error) }
        val result = state.result ?: return@Column
        if (result.fromCache) Notice("Sin conexión: resultados guardados de esta búsqueda.")
        if ("semantic" in result.degraded) Notice("Búsqueda por significado no disponible: solo palabras y términos.")
        LazyColumn {
            if (result.concepts.isNotEmpty()) {
                item { SectionTitle("Conceptos") }
                items(result.concepts, key = { "c-${it.id}" }) { c -> ConceptRow(c, onConcept) }
                item { HorizontalDivider() }
            }
            item { SectionTitle(if (result.hits.isEmpty()) "Sin resultados para «${result.query}»." else "En clase") }
            items(result.hits, key = { "${it.sessionId}-${it.startMs}-${it.snippet.hashCode()}" }) { hit -> HitRow(hit, onSession) }
        }
    }
}

@Composable
private fun HitRow(
    hit: SearchHit,
    onSession: (String) -> Unit,
) {
    ListItem(
        overlineContent = { Text("${hit.topicName} · ${hit.sessionTitle}${hit.startMs?.let { " · ${formatClock(it)}" } ?: ""}") },
        headlineContent = { Text(highlighted(hit)) },
        supportingContent = {
            Text(
                hit.matchedBy.joinToString(" · ") { MATCH_LABELS[it] ?: it },
                style = MaterialTheme.typography.labelSmall,
            )
        },
        modifier = Modifier.clickable { onSession(hit.sessionId) },
    )
}

private val MATCH_LABELS = mapOf("semantic" to "Significado", "keyword" to "Palabras", "term" to "Término exacto", "title" to "Título")

@Composable
private fun highlighted(hit: SearchHit): AnnotatedString {
    val color = MaterialTheme.colorScheme.primary
    return buildAnnotatedString {
        append(hit.snippet)
        hit.highlights.forEach { r ->
            if (r.last <
                hit.snippet.length
            ) {
                addStyle(SpanStyle(fontWeight = FontWeight.Bold, color = color), r.first, r.last + 1)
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
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Conceptos", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = viewModel::refresh) { Text("Actualizar") }
        }
        OutlinedTextField(
            value = state.filter,
            onValueChange = viewModel::onFilter,
            label = { Text("Filtrar") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth().padding(top = 8.dp))
        if (state.offline) Notice("Sin conexión: mostrando lo guardado.")
        if (state.concepts.isEmpty() &&
            !state.refreshing
        ) {
            Text("Aún no hay conceptos: aparecen cuando una clase termina de analizarse.", Modifier.padding(16.dp))
        }
        LazyColumn { items(state.concepts, key = { it.id }) { c -> ConceptRow(c, onConcept) } }
    }
}

@Composable
private fun ConceptRow(
    c: ConceptSummary,
    onConcept: (String) -> Unit,
) {
    ListItem(
        headlineContent = { Text(c.name) },
        overlineContent = { Text(kindLabel(c.kind)) },
        supportingContent = { Text(c.definition, maxLines = 2) },
        modifier = Modifier.clickable { onConcept(c.id) },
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
        if (state.offline) Notice("Sin conexión: mostrando lo guardado.")
        if (concept == null) {
            Text(
                if (state.gone) {
                    "Este concepto ya no existe o no tienes acceso."
                } else if (state.loading) {
                    "Cargando…"
                } else {
                    "No disponible sin conexión."
                },
                Modifier.padding(16.dp),
            )
            return@Column
        }
        LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            item {
                Text(kindLabel(concept.summary.kind), style = MaterialTheme.typography.labelMedium)
                Text(concept.summary.name, style = MaterialTheme.typography.headlineSmall)
                if (!concept.summary.verified) Text("Sin verificar", color = MaterialTheme.colorScheme.error)
                Text(concept.summary.definition, Modifier.padding(vertical = 8.dp))
                val also = (concept.aliases + concept.partNumbers).distinct().filter { it != concept.summary.name }
                if (also.isNotEmpty()) Text("También: ${also.joinToString(" · ")}", style = MaterialTheme.typography.bodySmall)
            }
            if (concept.mentions.isNotEmpty()) item { SectionTitle("En clase") }
            items(concept.mentions, key = { "m-${it.sessionId}-${it.startMs}-${it.quote.hashCode()}" }) { m ->
                ListItem(
                    overlineContent = { Text("${m.sessionTitle} · ${formatClock(m.startMs)}") },
                    headlineContent = { Text("«${m.quote}»") },
                    supportingContent = {
                        Text(
                            if (m.grounded) "Cita verificada" else "Cita sin verificar",
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = Modifier.clickable { onSession(m.sessionId) },
                )
            }
            if (concept.relations.isNotEmpty()) item { SectionTitle("Relaciones") }
            items(concept.relations, key = { "r-${it.type}-${it.outgoing}-${it.otherId}" }) { r ->
                ListItem(
                    overlineContent = { Text(relationLabel(r.type, r.outgoing)) },
                    headlineContent = { Text(r.otherName, color = MaterialTheme.colorScheme.primary) },
                    modifier = Modifier.clickable { onConcept(r.otherId) },
                )
            }
            if (concept.measurements.isNotEmpty()) item { SectionTitle("Valores mencionados") }
            items(concept.measurements, key = { "v-${it.sessionId}-${it.startMs}-${it.value}" }) { v ->
                ListItem(
                    headlineContent = { Text("${v.subject}: ${v.value} ${v.unit}${v.condition?.let { " ($it)" } ?: ""}") },
                    supportingContent = { Text(formatClock(v.startMs)) },
                    modifier = Modifier.clickable { onSession(v.sessionId) },
                )
            }
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(16.dp, 12.dp, 16.dp, 4.dp))
}

@Composable
private fun Notice(text: String) {
    Text(text, Modifier.padding(horizontal = 16.dp, vertical = 4.dp), color = MaterialTheme.colorScheme.secondary)
}
