package dev.juniorz.buscore.app.presentation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.juniorz.buscore.BuildConfig
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.feature.auth.presentation.SignInRoute
import dev.juniorz.buscore.feature.home.navigation.HomeDestination
import dev.juniorz.buscore.feature.home.navigation.homeScreen
import dev.juniorz.buscore.feature.knowledge.navigation.AskDestination
import dev.juniorz.buscore.feature.knowledge.navigation.ConceptsDestination
import dev.juniorz.buscore.feature.knowledge.navigation.SearchDestination
import dev.juniorz.buscore.feature.knowledge.navigation.knowledgeScreens
import dev.juniorz.buscore.feature.library.navigation.LibraryDestination
import dev.juniorz.buscore.feature.library.navigation.libraryScreens
import dev.juniorz.buscore.feature.record.navigation.RecordDestination
import dev.juniorz.buscore.feature.record.navigation.recordScreen
import dev.juniorz.buscore.feature.session.navigation.SessionDestination
import dev.juniorz.buscore.feature.session.navigation.sessionScreen
import dev.juniorz.buscore.feature.study.navigation.StudyDestination
import dev.juniorz.buscore.feature.study.navigation.studyScreen
import dev.juniorz.buscore.feature.update.presentation.UpdateGate
import kotlin.reflect.KClass

private data class Tab(
    val label: String,
    val route: Any,
    val routeClass: KClass<*>,
    val icon: Int,
)

private val tabs =
    listOf(
        Tab("Biblioteca", LibraryDestination, LibraryDestination::class, android.R.drawable.ic_menu_agenda),
        Tab("Buscar", SearchDestination, SearchDestination::class, android.R.drawable.ic_menu_search),
        Tab("Repasar", StudyDestination, StudyDestination::class, android.R.drawable.ic_menu_today),
        Tab("Grabar", RecordDestination, RecordDestination::class, android.R.drawable.ic_btn_speak_now),
        Tab("Cuenta", HomeDestination, HomeDestination::class, android.R.drawable.ic_menu_preferences),
    )

@Composable
fun AppRoot(viewModel: MainViewModel) {
    val auth by viewModel.auth.collectAsStateWithLifecycle()
    when (auth) {
        AuthState.Loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        AuthState.SignedOut -> SignInRoute()
        is AuthState.SignedIn -> UpdateGate { SignedInApp(viewModel) }
    }
}

@Composable
private fun SignedInApp(viewModel: MainViewModel) {
    val nav = rememberNavController()
    val shared by viewModel.sharedUri.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    LaunchedEffect(shared) { if (shared != null) nav.navigate(RecordDestination) { launchSingleTop = true } }

    Scaffold(
        bottomBar = {
            NavigationBar {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = entry?.destination?.hasRoute(tab.routeClass) == true,
                        onClick = {
                            nav.navigate(tab.route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(painterResource(tab.icon), contentDescription = null) },
                        label = { Text(tab.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(navController = nav, startDestination = LibraryDestination, modifier = Modifier.padding(padding)) {
            libraryScreens(onTopic = { nav.navigate(it) }, onSession = { nav.navigate(SessionDestination(it)) })
            sessionScreen()
            knowledgeScreens(
                onSession = { nav.navigate(SessionDestination(it)) },
                onConcept = { nav.navigate(it) },
                onConcepts = { nav.navigate(ConceptsDestination) },
                onAsk = { nav.navigate(AskDestination) },
            )
            studyScreen(onSession = { nav.navigate(SessionDestination(it)) })
            recordScreen(
                sharedUri = { shared },
                onSharedConsumed = viewModel::consumeShared,
                onOpenSession = { nav.navigate(SessionDestination(it)) },
            )
            homeScreen(appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        }
    }
}
