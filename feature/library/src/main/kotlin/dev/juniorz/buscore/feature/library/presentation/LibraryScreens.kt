package dev.juniorz.buscore.feature.library.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BcListRow
import dev.juniorz.buscore.core.designsystem.BcRefreshBox
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.core.designsystem.IconBadge
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.model.ClassSession
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun LibraryRoute(
    onTopic: (topicId: String, topicName: String) -> Unit,
    viewModel: LibraryViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BcRefreshBox(
        refreshing = state.refreshing,
        onRefresh = { viewModel.onIntent(LibraryIntent.Refresh) },
        modifier = Modifier.fillMaxSize(),
    ) {
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 24.dp)) {
            item {
                ScreenHeader(title = "Biblioteca", eyebrow = "Tus clases", subtitle = "Categorías y temas que puedes estudiar.")
            }
            if (state.offline) {
                item {
                    Notice(
                        "Sin conexión: mostrando lo guardado.",
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        Tone.Warn,
                    )
                }
            }
            if (state.categories.isEmpty() && !state.refreshing) {
                item {
                    EmptyState(
                        BcIcons.Folder,
                        "Nada por aquí todavía",
                        body = "No hay categorías que puedas ver. Desliza hacia abajo para actualizar.",
                    )
                }
            }
            items(state.categories, key = { it.id }) { cat ->
                val open = state.expanded == cat.id
                val turn by animateFloatAsState(if (open) 90f else 0f, label = "chevron")
                Column(Modifier.animateItem().padding(start = (16 + cat.depth * 16).dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
                    BcCard(Modifier.fillMaxWidth(), onClick = { viewModel.onIntent(LibraryIntent.Toggle(cat.id)) }, highlighted = open) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            IconBadge(BcIcons.Folder, if (open) Tone.Accent else Tone.Neutral, size = 40.dp)
                            Text(cat.name, style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
                            Icon(
                                BcIcons.ChevronRight,
                                contentDescription = if (open) "Cerrar" else "Abrir",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp).rotate(turn),
                            )
                        }
                    }
                    AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        Column(Modifier.padding(start = 20.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.topics.isEmpty()) {
                                Text(
                                    "Sin temas.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            state.topics.forEach { topic ->
                                BcListRow(
                                    title = topic.name,
                                    onClick = { onTopic(topic.id, topic.name) },
                                    icon = BcIcons.AudioLines,
                                    tone = Tone.Info,
                                )
                            }
                        }
                    }
                }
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
    BcRefreshBox(refreshing = state.refreshing, onRefresh = viewModel::refresh, modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item { ScreenHeader(title = topicName, eyebrow = "Tema") }
            if (state.sessions.isEmpty() && !state.refreshing) {
                item { EmptyState(BcIcons.AudioLines, "Todavía no hay clases", body = "Graba o importa una clase en la pestaña Grabar.") }
            }
            items(state.sessions, key = { it.id }) { session ->
                SessionRow(session, Modifier.animateItem().padding(horizontal = 16.dp)) { onSession(session.id) }
            }
        }
    }
}

@Composable
private fun SessionRow(
    session: ClassSession,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val (tone, pulse) = sessionStatusTone(session)
    BcListRow(
        title = session.title,
        onClick = onClick,
        modifier = modifier,
        icon = BcIcons.AudioLines,
        subtitle = session.durationSec?.let { "${(it / 60).toInt()} min" },
        trailing = { StatusPill(sessionStatusLabel(session), tone, pulse, Modifier.padding(top = 6.dp)) },
    )
}

/** Tone and "in progress" flag for a session's status pill. */
internal fun sessionStatusTone(session: ClassSession): Pair<Tone, Boolean> =
    when {
        session.transcriptReady -> Tone.Success to false
        session.jobState == "WAITING_TRANSCRIPTION_API" -> Tone.Warn to true
        session.jobState == "FAILED_PERMANENT" -> Tone.Danger to false
        session.jobState != null -> Tone.Info to true
        else -> Tone.Neutral to false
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
