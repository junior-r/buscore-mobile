package dev.juniorz.buscore.feature.study.presentation

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.designsystem.BcCard
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BcRefreshBox
import dev.juniorz.buscore.core.designsystem.BusCore
import dev.juniorz.buscore.core.designsystem.EmptyState
import dev.juniorz.buscore.core.designsystem.Notice
import dev.juniorz.buscore.core.designsystem.ScreenHeader
import dev.juniorz.buscore.core.designsystem.StatusPill
import dev.juniorz.buscore.core.designsystem.Tone
import dev.juniorz.buscore.core.model.Rating
import dev.juniorz.buscore.feature.study.R
import org.koin.androidx.compose.koinViewModel

private val TYPE_LABELS =
    mapOf(
        "DEFINITION" to R.string.study_type_definition,
        "CLOZE" to R.string.study_type_cloze,
        "QA" to R.string.study_type_qa,
    )
private val RATING_LABELS =
    listOf(
        Rating.AGAIN to R.string.study_again,
        Rating.HARD to R.string.study_hard,
        Rating.GOOD to R.string.study_good,
        Rating.EASY to R.string.study_easy,
    )

@Composable
private fun ratingColors(rating: Rating): Pair<Color, Color> {
    val s = BusCore.status
    val c = MaterialTheme.colorScheme
    return when (rating) {
        Rating.AGAIN -> s.dangerSoft to s.danger
        Rating.HARD -> s.warnSoft to s.warn
        Rating.GOOD -> c.primaryContainer to c.onPrimaryContainer
        Rating.EASY -> s.infoSoft to s.info
    }
}

@Composable
fun StudyRoute(
    onSession: (String) -> Unit,
    viewModel: StudyViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    BcRefreshBox(
        refreshing = state.refreshing,
        onRefresh = { viewModel.onIntent(StudyIntent.Refresh) },
        modifier = Modifier.fillMaxSize(),
    ) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
            ScreenHeader(title = stringResource(R.string.study_title), eyebrow = stringResource(R.string.study_eyebrow))
            Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatusPill(pluralStringResource(R.plurals.study_remaining, state.remaining, state.remaining), Tone.Accent)
                if (state.pending >
                    0
                ) {
                    StatusPill(pluralStringResource(R.plurals.study_pending, state.pending, state.pending), Tone.Warn, pulse = true)
                }
                if (state.offline) StatusPill(stringResource(R.string.study_offline), Tone.Neutral)
            }
            val card = state.current
            if (card == null) {
                EmptyState(
                    BcIcons.CheckCircle,
                    stringResource(R.string.study_done_title),
                    body = stringResource(R.string.study_done_body),
                )
                return@Column
            }
            AnimatedContent(
                targetState = card,
                transitionSpec = {
                    (slideInHorizontally(tween(260)) { it / 6 } + fadeIn(tween(260)))
                        .togetherWith(slideOutHorizontally(tween(180)) { -it / 6 } + fadeOut(tween(180)))
                },
                contentKey = { it.id },
                label = "card",
            ) { c ->
                BcCard(Modifier.fillMaxWidth().padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusPill(TYPE_LABELS[c.type]?.let { stringResource(it) } ?: c.type, Tone.Accent)
                        Text(
                            c.conceptName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        if (c.isNew) StatusPill(stringResource(R.string.study_new), Tone.Info)
                    }
                    Text(c.front, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(vertical = 20.dp))
                    AnimatedVisibility(visible = state.revealed, enter = expandVertically() + fadeIn()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            Text(c.back, style = MaterialTheme.typography.bodyLarge)
                            c.quote?.let { quote ->
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { onSession(c.sessionId) }
                                        .padding(vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Icon(BcIcons.Play, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                    Text(
                                        stringResource(R.string.study_quote, quote, c.sessionTitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Column(Modifier.padding(horizontal = 16.dp)) {
                if (!state.revealed) {
                    Button(
                        onClick = { viewModel.onIntent(StudyIntent.Reveal) },
                        shape = MaterialTheme.shapes.small,
                        modifier = Modifier.fillMaxWidth().height(56.dp),
                    ) { Text(stringResource(R.string.study_reveal), style = MaterialTheme.typography.labelLarge) }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RATING_LABELS.forEach { (rating, label) ->
                            val (bg, fg) = ratingColors(rating)
                            Button(
                                onClick = { viewModel.onIntent(StudyIntent.Rate(rating)) },
                                shape = MaterialTheme.shapes.small,
                                colors = ButtonDefaults.buttonColors(containerColor = bg, contentColor = fg),
                                contentPadding = ButtonDefaults.TextButtonContentPadding,
                                modifier = Modifier.weight(1f).height(56.dp),
                            ) { Text(stringResource(label), maxLines = 1, style = MaterialTheme.typography.labelLarge) }
                        }
                    }
                }
                if (state.offline) {
                    Notice(
                        stringResource(R.string.study_offline_hint),
                        Modifier.padding(top = 12.dp),
                        Tone.Info,
                    )
                }
            }
        }
    }
}
