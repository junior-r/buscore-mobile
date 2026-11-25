package dev.juniorz.buscore.feature.home.presentation

import app.cash.turbine.test
import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.CheckBackendHealthUseCase
import dev.juniorz.buscore.core.domain.SignOutUseCase
import dev.juniorz.buscore.core.domain.SystemRepository
import dev.juniorz.buscore.core.model.AuthState
import dev.juniorz.buscore.core.model.SystemHealth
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

    private fun viewModel(result: Result<SystemHealth>) =
        HomeViewModel(
            CheckBackendHealthUseCase(
                object : SystemRepository {
                    override suspend fun health() = result
                },
            ),
            SignOutUseCase(auth),
            auth,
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
}
