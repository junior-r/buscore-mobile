package dev.juniorz.buscore.feature.knowledge.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import dev.juniorz.buscore.feature.knowledge.presentation.AskRoute
import dev.juniorz.buscore.feature.knowledge.presentation.ConceptDetailRoute
import dev.juniorz.buscore.feature.knowledge.presentation.ConceptsRoute
import dev.juniorz.buscore.feature.knowledge.presentation.SearchRoute
import kotlinx.serialization.Serializable

@Serializable
data object SearchDestination

@Serializable
data object ConceptsDestination

@Serializable
data object AskDestination

@Serializable
data class ConceptDestination(
    val conceptId: String,
)

fun NavGraphBuilder.knowledgeScreens(
    onSession: (String) -> Unit,
    onConcept: (ConceptDestination) -> Unit,
    onConcepts: () -> Unit,
    onAsk: () -> Unit,
) {
    composable<SearchDestination> {
        SearchRoute(onSession = onSession, onConcept = { onConcept(ConceptDestination(it)) }, onConcepts = onConcepts, onAsk = onAsk)
    }
    composable<AskDestination> { AskRoute(onSession = onSession) }
    composable<ConceptsDestination> { ConceptsRoute(onConcept = { onConcept(ConceptDestination(it)) }) }
    composable<ConceptDestination> { entry ->
        ConceptDetailRoute(
            entry.toRoute<ConceptDestination>().conceptId,
            onSession = onSession,
            onConcept = { onConcept(ConceptDestination(it)) },
        )
    }
}
