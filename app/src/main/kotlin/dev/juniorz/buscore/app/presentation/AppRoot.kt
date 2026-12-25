package dev.juniorz.buscore.app.presentation

import androidx.annotation.StringRes
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.juniorz.buscore.BuildConfig
import dev.juniorz.buscore.R
import dev.juniorz.buscore.core.designsystem.BcIcons
import dev.juniorz.buscore.core.designsystem.BcMessageHost
import dev.juniorz.buscore.core.designsystem.BrandMark
import dev.juniorz.buscore.core.designsystem.UserMessages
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
import dev.juniorz.buscore.feature.photos.navigation.CameraDestination
import dev.juniorz.buscore.feature.photos.navigation.PhotoDestination
import dev.juniorz.buscore.feature.photos.navigation.PhotosDestination
import dev.juniorz.buscore.feature.photos.navigation.photosScreens
import dev.juniorz.buscore.feature.record.navigation.RecordDestination
import dev.juniorz.buscore.feature.record.navigation.recordScreen
import dev.juniorz.buscore.feature.session.navigation.SessionDestination
import dev.juniorz.buscore.feature.session.navigation.sessionScreen
import dev.juniorz.buscore.feature.study.navigation.StudyDestination
import dev.juniorz.buscore.feature.study.navigation.studyScreen
import dev.juniorz.buscore.feature.update.presentation.UpdateGate
import org.koin.compose.koinInject

private data class Tab(
    @param:StringRes val label: Int,
    val route: Any,
    val icon: ImageVector,
)

private val tabs =
    listOf(
        Tab(R.string.tab_library, LibraryDestination, BcIcons.Library),
        Tab(R.string.tab_search, SearchDestination, BcIcons.Search),
        Tab(R.string.tab_study, StudyDestination, BcIcons.Study),
        Tab(R.string.tab_record, RecordDestination, BcIcons.Mic),
        Tab(R.string.tab_account, HomeDestination, BcIcons.Account),
    )

private val BOTTOM_BAR_HEIGHT = 88.dp
private const val ENTER_MS = 260
private const val EXIT_MS = 160

@Composable
fun AppRoot(viewModel: MainViewModel) {
    val auth by viewModel.auth.collectAsStateWithLifecycle()
    val introDone by viewModel.permissionsIntroDone.collectAsStateWithLifecycle()
    val messages = koinInject<UserMessages>()
    // One themed surface under everything, so text and icons default to the theme's ink colour.
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background, contentColor = MaterialTheme.colorScheme.onBackground) {
        Box(Modifier.fillMaxSize()) {
            when {
                introDone == false -> PermissionsIntro(onDone = viewModel::onPermissionsIntroDone)
                introDone == null || auth == AuthState.Loading ->
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        BrandMark(size = 64.dp)
                    }
                auth == AuthState.SignedOut -> SignInRoute()
                else -> AppLockGate(viewModel) { UpdateGate { SignedInApp(viewModel) } }
            }
            // App-wide messages: above the bottom bar when signed in, above the keyboard when typing.
            BcMessageHost(
                messages,
                Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(bottom = if (auth is AuthState.SignedIn) BOTTOM_BAR_HEIGHT else 16.dp),
            )
        }
    }
}

@Composable
private fun SignedInApp(viewModel: MainViewModel) {
    val nav = rememberNavController()
    val shared by viewModel.sharedUri.collectAsStateWithLifecycle()
    val entry by nav.currentBackStackEntryAsState()
    // The tab that owns the screen on top (Photos and Camera belong to Record, a session to
    // Library…). Tab switches pop to the start (Library), so at most one other tab is stacked.
    val activeTab =
        remember(entry) {
            tabs.drop(1).firstOrNull { tab -> runCatching { nav.getBackStackEntry(tab.route) }.isSuccess } ?: tabs.first()
        }
    val openTab = { route: Any ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }
    LaunchedEffect(shared) { if (shared != null) openTab(RecordDestination) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        // The top inset is applied by UpdateGate above the banner.
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLow, tonalElevation = 0.dp) {
                tabs.forEach { tab ->
                    NavigationBarItem(
                        selected = tab == activeTab,
                        onClick = {
                            if (tab == activeTab) {
                                // Re-selecting the current tab goes back to its root screen.
                                nav.popBackStack(tab.route, inclusive = false)
                            } else {
                                openTab(tab.route)
                            }
                        },
                        icon = { Icon(tab.icon, contentDescription = null) },
                        label = { Text(stringResource(tab.label), style = MaterialTheme.typography.labelMedium) },
                        colors =
                            NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                            ),
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = LibraryDestination,
            modifier = Modifier.padding(padding),
            enterTransition = { fadeIn(tween(ENTER_MS)) + slideInVertically(tween(ENTER_MS)) { it / 24 } },
            exitTransition = { fadeOut(tween(EXIT_MS)) },
            popEnterTransition = { fadeIn(tween(ENTER_MS)) },
            popExitTransition = { fadeOut(tween(EXIT_MS)) + slideOutVertically(tween(EXIT_MS)) { it / 24 } },
        ) {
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
                onPhotos = { nav.navigate(PhotosDestination) },
            )
            photosScreens(
                onCamera = { nav.navigate(CameraDestination) },
                onPhoto = { nav.navigate(PhotoDestination(it)) },
                onCaptured = { id -> nav.navigate(PhotoDestination(id)) { popUpTo<CameraDestination> { inclusive = true } } },
                onBack = { nav.popBackStack() },
            )
            homeScreen(appVersion = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
        }
    }
}
