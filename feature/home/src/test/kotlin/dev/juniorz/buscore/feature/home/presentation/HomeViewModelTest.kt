package dev.juniorz.buscore.feature.home.presentation

import app.cash.turbine.test
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.CheckBackendHealthUseCase
import dev.juniorz.buscore.core.domain.LanguageRepository
import dev.juniorz.buscore.core.domain.SettingsRepository
import dev.juniorz.buscore.core.domain.SignOutUseCase
import dev.juniorz.buscore.core.domain.SystemRepository
import dev.juniorz.buscore.core.model.AppLanguage
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.SystemHealth
import dev.juniorz.buscore.core.model.ThemeMode
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModelTest {
    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    private val auth = mockk<AuthRepository>(relaxed = true) { every { state } returns MutableStateFlow(AuthState.SignedOut) }

    private val settings =
        object : SettingsRepository {
            val stored = MutableStateFlow(ThemeMode.SYSTEM)
            override val themeMode = stored

            override suspend fun setThemeMode(mode: ThemeMode) {
                stored.value = mode
            }

            override val permissionsIntroDone = MutableStateFlow(true)

            override suspend fun setPermissionsIntroDone() = Unit

            override val biometricLock = MutableStateFlow(false)

            override suspend fun setBiometricLock(enabled: Boolean) {
                biometricLock.value = enabled
            }
        }

    private val languages =
        object : LanguageRepository {
            var applied: AppLanguage = AppLanguage.SYSTEM

            override fun current() = applied

            override fun set(language: AppLanguage) {
                applied = language
            }
        }

    private fun viewModel(result: Result<SystemHealth> = Result.success(SystemHealth(true, "0.1.0"))) =
        HomeViewModel(
            CheckBackendHealthUseCase(
                object : SystemRepository {
                    override suspend fun health() = result
                },
            ),
            SignOutUseCase(auth),
            auth,
            settings,
            languages,
        )

    @Test
    fun `online backend shows its version`() =
        runTest {
            viewModel(Result.success(SystemHealth(true, "0.1.0"))).state.test {
                assertEquals(HomeUiState.Online("0.1.0"), awaitItem())
            }
        }

    @Test
    fun `failure shows offline, never crashes`() =
        runTest {
            viewModel(Result.failure(RuntimeException())).state.test {
                assertEquals(HomeUiState.Offline, awaitItem())
            }
        }

    @Test
    fun `choosing a theme stores it and exposes it`() =
        runTest {
            val vm = viewModel()
            vm.themeMode.test {
                assertEquals(ThemeMode.SYSTEM, awaitItem())
                vm.onIntent(HomeIntent.SetTheme(ThemeMode.DARK))
                assertEquals(ThemeMode.DARK, awaitItem())
            }
            assertEquals(ThemeMode.DARK, settings.stored.value)
        }

    @Test
    fun `choosing a language applies it and shows it selected`() {
        val vm = viewModel()
        vm.onIntent(HomeIntent.SetLanguage(AppLanguage.EN))
        assertEquals(AppLanguage.EN, languages.applied)
        assertEquals(AppLanguage.EN, vm.language.value)
    }

    @Test
    fun `the biometric lock setting is stored and exposed`() =
        runTest {
            val vm = viewModel()
            vm.biometricLock.test {
                assertEquals(false, awaitItem())
                vm.onIntent(HomeIntent.SetBiometricLock(true))
                assertEquals(true, awaitItem())
            }
        }
}
