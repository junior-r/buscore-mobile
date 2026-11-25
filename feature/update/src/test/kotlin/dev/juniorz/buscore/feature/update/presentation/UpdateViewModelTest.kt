package dev.juniorz.buscore.feature.update.presentation

import dev.juniorz.buscore.core.domain.ApkInstaller
import dev.juniorz.buscore.core.domain.InstallUpdateUseCase
import dev.juniorz.buscore.core.domain.UpdateRepository
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AppUpdate
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class UpdateViewModelTest {
    private val updates = mockk<UpdateRepository>()
    private val installer = mockk<ApkInstaller>()
    private val mandatory =
        AppUpdate(43, "0.43.0", 1_000, "a".repeat(64), "Notas", mandatory = true, downloadPath = "/api/v1/apk/download/x.y")

    @BeforeEach
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `a mandatory update blocks and cannot be dismissed`() =
        runTest {
            coEvery { updates.check() } returns Result.success(mandatory)
            val vm = UpdateViewModel(updates, InstallUpdateUseCase(updates, installer))
            assertTrue(vm.state.value.blocking)
            vm.onIntent(UpdateIntent.Dismiss)
            assertTrue(vm.state.value.blocking)
        }

    @Test
    fun `without install permission nothing is downloaded`() =
        runTest {
            coEvery { updates.check() } returns Result.success(mandatory.copy(mandatory = false))
            every { installer.canInstall() } returns false
            val vm = UpdateViewModel(updates, InstallUpdateUseCase(updates, installer))
            vm.onIntent(UpdateIntent.Install)
            assertTrue(vm.state.value is UpdateUiState.NeedsPermission)
            coVerify(exactly = 0) { updates.download(any(), any()) }
        }

    @Test
    fun `a checksum mismatch is never installed`() =
        runTest {
            coEvery { updates.check() } returns Result.success(mandatory.copy(mandatory = false))
            every { installer.canInstall() } returns true
            coEvery { updates.download(any(), any()) } returns Result.failure(AppException("CHECKSUM_MISMATCH"))
            val vm = UpdateViewModel(updates, InstallUpdateUseCase(updates, installer))
            vm.onIntent(UpdateIntent.Install)
            assertEquals(UpdateUiState.Failed(mandatory.copy(mandatory = false), "CHECKSUM_MISMATCH"), vm.state.value)
            coVerify(exactly = 0) { installer.install(any()) }
        }
}
