package dev.juniorz.buscore.core.data

import dev.juniorz.buscore.core.network.SystemApi
import dev.juniorz.buscore.core.network.generated.model.HealthOutput
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.IOException

class SystemRepositoryImplTest {
    private val api = mockk<SystemApi>()

    @Test
    fun `maps the generated DTO to the domain model`() =
        runTest {
            coEvery { api.health() } returns
                HealthOutput(
                    status = HealthOutput.Status.OK,
                    service = HealthOutput.Service.BUSCORE_MINUS_API,
                    version = "0.1.0",
                    uptimeSeconds = 5,
                    time = "2026-11-22T00:00:00.000Z",
                )
            val result = SystemRepositoryImpl(api, StandardTestDispatcher(testScheduler)).health()
            assertEquals("0.1.0", result.getOrThrow().version)
            assertTrue(result.getOrThrow().isUp)
        }

    @Test
    fun `network errors become failures`() =
        runTest {
            coEvery { api.health() } throws IOException("offline")
            val result = SystemRepositoryImpl(api, StandardTestDispatcher(testScheduler)).health()
            assertTrue(result.isFailure)
        }
}
