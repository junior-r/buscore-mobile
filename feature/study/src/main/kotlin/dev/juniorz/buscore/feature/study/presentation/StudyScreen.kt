package dev.juniorz.buscore.feature.study.presentation

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.juniorz.buscore.core.model.Rating
import org.koin.androidx.compose.koinViewModel

private val TYPE_LABELS = mapOf("DEFINITION" to "Definición", "CLOZE" to "Completar", "QA" to "Pregunta")
private val RATING_LABELS = listOf(Rating.AGAIN to "Otra vez", Rating.HARD to "Difícil", Rating.GOOD to "Bien", Rating.EASY to "Fácil")

@Composable
fun StudyRoute(
    onSession: (String) -> Unit,
    viewModel: StudyViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(16.dp)) {
            Text("Repasar", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f))
            TextButton(onClick = { viewModel.onIntent(StudyIntent.Refresh) }) { Text("Actualizar") }
        }
        if (state.refreshing) LinearProgressIndicator(Modifier.fillMaxWidth())
        val status =
            buildList {
                add("${state.remaining} por repasar")
                if (state.pending > 0) add("${state.pending} sin sincronizar")
                if (state.offline) add("sin conexión")
            }.joinToString(" · ")
        Text(status, Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.secondary)
        val card = state.current
        if (card == null) {
            Text("No hay tarjetas para repasar ahora.", Modifier.padding(16.dp))
            return@Column
        }
        Card(Modifier.fillMaxWidth().padding(16.dp)) {
            Column(Modifier.padding(16.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    "${TYPE_LABELS[card.type] ?: card.type} · ${card.conceptName}${if (card.isNew) " · nueva" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                )
                Text(card.front, style = MaterialTheme.typography.titleMedium)
                if (!state.revealed) {
                    Button(onClick = { viewModel.onIntent(StudyIntent.Reveal) }) { Text("Mostrar respuesta") }
                } else {
                    HorizontalDivider()
                    Text(card.back)
                    card.quote?.let { quote ->
                        TextButton(
                            onClick = { onSession(card.sessionId) },
                        ) { Text("«$quote» — ${card.sessionTitle}", style = MaterialTheme.typography.bodySmall) }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        RATING_LABELS.forEach { (rating, label) ->
                            OutlinedButton(
                                onClick = { viewModel.onIntent(StudyIntent.Rate(rating)) },
                                modifier = Modifier.weight(1f),
                            ) { Text(label, maxLines = 1) }
                        }
                    }
                }
            }
        }
    }
}
