package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.SystemHealth
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

class CheckBackendHealthUseCaseTest {
    @Test
    fun `returns repository result`() =
        runTest {
            val up = SystemHealth(isUp = true, version = "0.1.0")
            val useCase = CheckBackendHealthUseCase(FakeRepository(Result.success(up)))
            assertEquals(up, useCase().getOrThrow())
        }

    @Test
    fun `propagates failures`() =
        runTest {
            val useCase = CheckBackendHealthUseCase(FakeRepository(Result.failure(IllegalStateException("down"))))
            assertTrue(useCase().isFailure)
        }

    private class FakeRepository(
        private val result: Result<SystemHealth>,
    ) : SystemRepository {
        override suspend fun health() = result
    }
}
