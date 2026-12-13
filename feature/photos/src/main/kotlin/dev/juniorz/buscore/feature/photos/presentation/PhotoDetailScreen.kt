package dev.juniorz.buscore.feature.photos.presentation

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.SectionHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.designsystem.asString
import dev.juniorz.buscore.core.model.AnalysisDepth
import dev.juniorz.buscore.core.model.Photo
import dev.juniorz.buscore.core.model.PhotoAnalysis
import dev.juniorz.buscore.core.model.PhotoAnalysisState
import dev.juniorz.buscore.core.model.Topic
import dev.juniorz.buscore.feature.photos.R
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf

@Composable
fun PhotoDetailRoute(
    photoId: String,
    onClose: () -> Unit,
    viewModel: PhotoDetailViewModel = koinViewModel(key = "photo-$photoId") { parametersOf(photoId) },
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.forgotten) { if (state.forgotten) onClose() }
    state.photo?.let { PhotoDetailScreen(it, state.topics, viewModel::onIntent) }
}

/** One photo: preview, name, tags, topic and the on-demand AI analysis. */
@Composable
fun PhotoDetailScreen(
    photo: Photo,
    topics: List<Topic>,
    onIntent: (PhotoIntent) -> Unit,
) {
    val preview by rememberPreview(photo.contentUri)
    var confirmForget by remember { mutableStateOf(false) }
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ScreenHeader(title = photo.name, eyebrow = stringResource(R.string.photos_eyebrow))
        Box(
            Modifier
                .padding(
                    horizontal = 16.dp,
                ).fillMaxWidth()
                .heightIn(
                    min = 200.dp,
                ).clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            contentAlignment = Alignment.Center,
        ) {
            preview?.let {
                Image(
                    it,
                    contentDescription = photo.name,
                    contentScale = ContentScale.FillWidth,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
                ?: Icon(
                    BcIcons.Image,
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
        }
        NameField(photo.name) { onIntent(PhotoIntent.Rename(it)) }
        TagsSection(photo.tags, onAdd = { onIntent(PhotoIntent.AddTags(listOf(it))) }, onRemove = { onIntent(PhotoIntent.RemoveTag(it)) })
        TopicPicker(photo.topicId, topics) { onIntent(PhotoIntent.LinkTopic(it)) }
        AnalysisSection(photo, onAnalyze = { onIntent(PhotoIntent.Analyze(it)) }, onAddTags = { onIntent(PhotoIntent.AddTags(it)) })
        TextButton(onClick = { confirmForget = true }, modifier = Modifier.padding(horizontal = 8.dp)) {
            Icon(BcIcons.Trash2, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
            Text(stringResource(R.string.photos_forget), color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(start = 8.dp))
        }
    }
    if (confirmForget) {
        AlertDialog(
            onDismissRequest = { confirmForget = false },
            title = { Text(stringResource(R.string.photos_forget_title)) },
            text = { Text(stringResource(R.string.photos_forget_body)) },
            confirmButton = {
                TextButton(onClick = {
                    confirmForget = false
                    onIntent(PhotoIntent.Forget)
                }) { Text(stringResource(R.string.photos_forget), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmForget = false }) { Text(stringResource(R.string.photos_cancel)) } },
        )
    }
}

@Composable
private fun NameField(
    current: String,
    onSave: (String) -> Unit,
) {
    var name by rememberSaveable(current) { mutableStateOf(current) }
    val changed = name.trim().isNotEmpty() && name.trim() != current
    OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 80) name = it },
        label = { Text(stringResource(R.string.photos_name)) },
        singleLine = true,
        shape = MaterialTheme.shapes.small,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { if (changed) onSave(name) }),
        trailingIcon = {
            AnimatedVisibility(changed) {
                IconButton(
                    onClick = { onSave(name) },
                ) { Icon(BcIcons.Check, contentDescription = stringResource(R.string.photos_save_name)) }
            }
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TagsSection(
    tags: List<String>,
    onAdd: (String) -> Unit,
    onRemove: (String) -> Unit,
) {
    var draft by rememberSaveable { mutableStateOf("") }
    Column(Modifier.padding(horizontal = 16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tags.forEach { tag ->
                InputChip(
                    selected = false,
                    onClick = { onRemove(tag) },
                    label = { Text("#$tag") },
                    trailingIcon = {
                        Icon(
                            BcIcons.Close,
                            contentDescription = stringResource(R.string.photos_remove_tag, tag),
                            modifier = Modifier.size(16.dp),
                        )
                    },
                )
            }
        }
        OutlinedTextField(
            value = draft,
            onValueChange = { if (it.length <= 30) draft = it },
            label = { Text(stringResource(R.string.photos_add_tag)) },
            leadingIcon = { Icon(BcIcons.Tag, contentDescription = null, modifier = Modifier.size(18.dp)) },
            singleLine = true,
            shape = MaterialTheme.shapes.small,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
            keyboardActions =
                KeyboardActions(onDone = {
                    if (draft.isNotBlank()) onAdd(draft)
                    draft = ""
                }),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun TopicPicker(
    topicId: String?,
    topics: List<Topic>,
    onPick: (String?) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box(Modifier.padding(horizontal = 16.dp)) {
        OutlinedButton(onClick = { open = true }, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Icon(BcIcons.Folder, contentDescription = null, modifier = Modifier.size(18.dp))
            Text(
                topics.firstOrNull { it.id == topicId }?.name ?: stringResource(R.string.photos_no_topic),
                modifier = Modifier.weight(1f).padding(start = 10.dp),
            )
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            DropdownMenuItem(text = { Text(stringResource(R.string.photos_no_topic)) }, onClick = {
                open = false
                onPick(null)
            })
            topics.forEach { t ->
                DropdownMenuItem(text = { Text(t.name) }, onClick = {
                    open = false
                    onPick(t.id)
                })
            }
        }
    }
}

@Composable
private fun AnalysisSection(
    photo: Photo,
    onAnalyze: (AnalysisDepth) -> Unit,
    onAddTags: (List<String>) -> Unit,
) {
    // WAITING stays actionable: asking again replaces the queued retry (and frees rows whose retries ran out).
    val busy = photo.analysisState == PhotoAnalysisState.QUEUED || photo.analysisState == PhotoAnalysisState.RUNNING
    SectionHeader(stringResource(R.string.photos_analysis))
    Column(Modifier.padding(horizontal = 16.dp).animateContentSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        analysisLabel(photo)?.let { (text, tone, pulse) -> StatusPill(stringResource(text), tone = tone, pulse = pulse) }
        when (photo.analysisState) {
            PhotoAnalysisState.WAITING -> Notice(stringResource(R.string.photos_waiting_notice), tone = Tone.Warn)
            PhotoAnalysisState.FAILED -> Notice(photoErrorText(photo.analysisError).asString(), tone = Tone.Danger)
            PhotoAnalysisState.NONE ->
                Text(
                    stringResource(R.string.photos_analysis_hint),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            else -> Unit
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onAnalyze(AnalysisDepth.QUICK) },
                enabled = !busy,
                shape = MaterialTheme.shapes.small,
                modifier = Modifier.weight(1f),
            ) {
                Text(stringResource(R.string.photos_analyze_quick))
            }
            OutlinedButton(onClick = {
                onAnalyze(AnalysisDepth.DETAILED)
            }, enabled = !busy, shape = MaterialTheme.shapes.small, modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.photos_analyze_detailed))
            }
        }
        photo.analysis?.let { AnalysisCard(it, photo, onAddTags) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalysisCard(
    a: PhotoAnalysis,
    photo: Photo,
    onAddTags: (List<String>) -> Unit,
) {
    BcCard(Modifier.fillMaxWidth()) {
        Text(a.title, style = MaterialTheme.typography.titleMedium)
        Text(a.summary, style = MaterialTheme.typography.bodyMedium)
        Text(
            stringResource(
                R.string.photos_analysis_meta,
                stringResource(providerLabel(photo.analysisProvider)),
                (a.confidence * 100).toInt(),
            ),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (a.components.isNotEmpty()) {
            Text(
                stringResource(R.string.photos_components),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp),
            )
            a.components.forEach { c ->
                Text(
                    "• " + listOfNotNull(c.designator, c.kind, c.marking).joinToString(" · ") + (
                        c.notes?.let {
                            " — $it"
                        } ?: ""
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        if (a.observations.isNotEmpty()) {
            Text(
                stringResource(R.string.photos_observations),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp),
            )
            a.observations.forEach { Text("• $it", style = MaterialTheme.typography.bodyMedium) }
        }
        if (a.possibleIssues.isNotEmpty()) {
            Text(
                stringResource(R.string.photos_issues),
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(top = 8.dp),
            )
            a.possibleIssues.forEach { Text("• ${it.issue}: ${it.reason}", style = MaterialTheme.typography.bodyMedium) }
        }
        val missing = a.suggestedTags.filter { it.lowercase() !in photo.tags }
        if (missing.isNotEmpty()) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 8.dp)) {
                AssistChip(onClick = {
                    onAddTags(missing)
                }, label = { Text(stringResource(R.string.photos_add_suggested, missing.joinToString(" ") { "#$it" })) })
            }
        }
    }
}
