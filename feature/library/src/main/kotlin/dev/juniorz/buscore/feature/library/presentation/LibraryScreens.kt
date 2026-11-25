package dev.juniorz.buscore.feature.library.presentation

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.model.ClassSession
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun LibraryRoute(
    onTopic: (topicId: String, topicName: String) -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Biblioteca", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = { viewModel.onIntent(LibraryIntent.Refresh) }) { Text("Actualizar") }
        }
        if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.offline) {
            Text(
                "Sin conexión: mostrando lo guardado.",
                Modifier.padding(horizontal = 16.dp),
                color = MaterialTheme.colorScheme.secondary,
            )
        }
        if (state.categories.isEmpty() && !state.refreshing) Text("No hay categorías que puedas ver.", Modifier.padding(16.dp))
        LazyColumn {
            items(state.categories, key = { it.id }) { cat ->
                ListItem(
                    headlineContent = { Text(cat.name) },
                    modifier = Modifier.clickable { viewModel.onIntent(LibraryIntent.Toggle(cat.id)) }.padding(start = (cat.depth * 16).dp),
                )
                if (state.expanded == cat.id) {
                    if (state.topics.isEmpty()) Text("Sin temas.", Modifier.padding(start = (cat.depth * 16 + 32).dp, bottom = 8.dp))
                    state.topics.forEach { topic ->
                        ListItem(
                            headlineContent = { Text(topic.name, color = MaterialTheme.colorScheme.primary) },
                            modifier = Modifier.clickable { onTopic(topic.id, topic.name) }.padding(start = (cat.depth * 16 + 24).dp),
                        )
                    }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun SessionListRoute(
    topicId: String,
    topicName: String,
    onSession: (String) -> Unit,
    viewModel: SessionListViewModel = koinViewModel(key = "sessions-$topicId") { parametersOf(topicId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Text(topicName, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = viewModel::refresh) { Text("Actualizar") }
        }
        if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        if (state.sessions.isEmpty() && !state.refreshing) Text("Todavía no hay clases en este tema.", Modifier.padding(16.dp))
        LazyColumn {
            items(state.sessions, key = { it.id }) { session -> SessionRow(session) { onSession(session.id) } }
        }
    }
}

@Composable
private fun SessionRow(
    session: ClassSession,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(session.title) },
        supportingContent = { Text(sessionStatusLabel(session)) },
        modifier = Modifier.clickable(onClick = onClick),
    )
    HorizontalDivider()
}

/** WAITING_TRANSCRIPTION_API is normal: it resumes automatically. */
fun sessionStatusLabel(session: ClassSession): String =
    when {
        session.transcriptReady -> "Transcripción lista" + (session.durationSec?.let { " · ${(it / 60).toInt()} min" } ?: "")
        session.jobState == "WAITING_TRANSCRIPTION_API" -> "Esperando al servicio de transcripción (se reanuda solo)"
        session.jobState == "FAILED_PERMANENT" -> "No se pudo transcribir"
        session.jobState != null -> "Procesando…"
        else -> "Sin audio"
    }
