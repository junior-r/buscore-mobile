package dev.juniorz.buscore.feature.auth.presentation

import dev.juniorz.buscore.core.domain.AuthRepository
import dev.juniorz.buscore.core.domain.SignInUseCase
import dev.juniorz.buscore.core.model.AppException
import dev.juniorz.buscore.core.model.AuthState
import io.mockk.coEvery
import io.mockk.coVerify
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
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SignInViewModelTest {
    private val auth = mockk<AuthRepository>()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        every { auth.state } returns MutableStateFlow(AuthState.SignedOut)
    }

    @AfterEach
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `wrong password shows the server code and keeps the form`() =
        runTest {
            coEvery { auth.signIn("ana@example.test", "bad") } returns Result.failure(AppException("INVALID_CREDENTIALS"))
            val vm = SignInViewModel(SignInUseCase(auth))
            vm.onIntent(SignInIntent.EmailChanged(" ana@example.test "))
            vm.onIntent(SignInIntent.PasswordChanged("bad"))
            vm.onIntent(SignInIntent.Submit)
            assertEquals("INVALID_CREDENTIALS", vm.state.value.errorCode)
            assertFalse(vm.state.value.loading)
            assertEquals("bad", vm.state.value.password)
        }

    @Test
    fun `invalid input never reaches the server`() =
        runTest {
            val vm = SignInViewModel(SignInUseCase(auth))
            vm.onIntent(SignInIntent.Submit)
            assertEquals("INVALID_INPUT", vm.state.value.errorCode)
            coVerify(exactly = 0) { auth.signIn(any(), any()) }
        }
}
