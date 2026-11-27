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
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BcListRow
import dev.juniorz.buscore.core.designsystem.BcNameSheet
import dev.juniorz.buscore.core.designsystem.BcRefreshBox
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.core.designsystem.IconBadge
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.designsystem.UiText
import dev.juniorz.buscore.core.designsystem.asString
import dev.juniorz.buscore.core.model.ClassSession
import dev.juniorz.buscore.feature.library.R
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
                ScreenHeader(
                    title = stringResource(R.string.library_title),
                    eyebrow = stringResource(R.string.library_eyebrow),
                    subtitle = stringResource(R.string.library_subtitle),
                ) {
                    if (state.canCreateRoot) {
                        FilledTonalIconButton(
                            onClick = { viewModel.onIntent(LibraryIntent.OpenSheet(CatalogSheet.NewCategory(null, null))) },
                        ) {
                            Icon(BcIcons.FolderPlus, contentDescription = stringResource(R.string.catalog_new_category))
                        }
                    }
                }
            }
            if (state.offline) {
                item {
                    Notice(
                        stringResource(R.string.library_offline),
                        Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                        Tone.Warn,
                    )
                }
            }
            if (state.categories.isEmpty() && !state.refreshing) {
                item {
                    EmptyState(
                        BcIcons.Folder,
                        stringResource(R.string.library_empty_title),
                        body = stringResource(if (state.canCreateRoot) R.string.catalog_empty_owner else R.string.library_empty_body),
                        action =
                            if (state.canCreateRoot) {
                                {
                                    Button(
                                        onClick = { viewModel.onIntent(LibraryIntent.OpenSheet(CatalogSheet.NewCategory(null, null))) },
                                    ) {
                                        Text(stringResource(R.string.catalog_create_first))
                                    }
                                }
                            } else {
                                null
                            },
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
                                contentDescription = stringResource(if (open) R.string.library_collapse else R.string.library_expand),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp).rotate(turn),
                            )
                        }
                    }
                    AnimatedVisibility(visible = open, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
                        Column(Modifier.padding(start = 20.dp, top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.topics.isEmpty()) {
                                Text(
                                    stringResource(R.string.library_no_topics),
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
                            if (state.canWrite) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = { viewModel.onIntent(LibraryIntent.OpenSheet(CatalogSheet.NewTopic(cat.id, cat.name))) },
                                    ) {
                                        Icon(BcIcons.Plus, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(stringResource(R.string.catalog_new_topic), Modifier.padding(start = 6.dp))
                                    }
                                    TextButton(
                                        onClick = {
                                            viewModel.onIntent(
                                                LibraryIntent.OpenSheet(CatalogSheet.NewCategory(cat.id, cat.name)),
                                            )
                                        },
                                    ) {
                                        Icon(BcIcons.FolderPlus, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Text(stringResource(R.string.catalog_new_subcategory), Modifier.padding(start = 6.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    state.sheet?.let { sheet ->
        CatalogNameSheet(sheet, state.saving, onDismiss = { viewModel.onIntent(LibraryIntent.CloseSheet) }) {
            viewModel.onIntent(LibraryIntent.Create(it))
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
            item { ScreenHeader(title = topicName, eyebrow = stringResource(R.string.library_topic)) }
            if (state.sessions.isEmpty() && !state.refreshing) {
                item {
                    EmptyState(
                        BcIcons.AudioLines,
                        stringResource(R.string.sessions_empty_title),
                        body = stringResource(R.string.sessions_empty_body),
                    )
                }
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
        subtitle = session.durationSec?.let { stringResource(R.string.library_minutes, (it / 60).toInt()) },
        trailing = { StatusPill(sessionStatusText(session).asString(), tone, pulse, Modifier.padding(top = 6.dp)) },
    )
}

@Composable
private fun CatalogNameSheet(
    sheet: CatalogSheet,
    saving: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    val (title, subtitle) =
        when (sheet) {
            is CatalogSheet.NewCategory ->
                if (sheet.parentName == null) {
                    stringResource(R.string.catalog_new_category) to stringResource(R.string.catalog_top_level)
                } else {
                    stringResource(R.string.catalog_new_subcategory) to stringResource(R.string.catalog_inside, sheet.parentName)
                }
            is CatalogSheet.NewTopic ->
                stringResource(R.string.catalog_new_topic) to
                    stringResource(R.string.catalog_inside, sheet.categoryName)
        }
    // A new key per target resets the typed name between sheets (category → its first topic).
    androidx.compose.runtime.key(sheet) {
        BcNameSheet(
            title = title,
            subtitle = subtitle,
            label = stringResource(R.string.catalog_name),
            confirmLabel = stringResource(R.string.catalog_create),
            busy = saving,
            onDismiss = onDismiss,
            onConfirm = onConfirm,
        )
    }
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
fun sessionStatusText(session: ClassSession): UiText =
    when {
        session.transcriptReady -> UiText.Res(R.string.session_status_ready)
        session.jobState == "WAITING_TRANSCRIPTION_API" -> UiText.Res(R.string.session_status_waiting)
        session.jobState == "FAILED_PERMANENT" -> UiText.Res(R.string.session_status_failed)
        session.jobState != null -> UiText.Res(R.string.session_status_processing)
        else -> UiText.Res(R.string.session_status_no_audio)
    }
