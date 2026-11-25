package dev.juniorz.buscore.core.data

import dev.juniorz.buscore.core.domain.SystemRepository
import dev.juniorz.buscore.core.model.SystemHealth
import dev.juniorz.buscore.core.network.SystemApi
import dev.juniorz.buscore.core.network.generated.model.HealthOutput
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext

class SystemRepositoryImpl(
    private val api: SystemApi,
    private val io: CoroutineDispatcher,
) : SystemRepository {
    override suspend fun health(): Result<SystemHealth> =
        withContext(io) {
            try {
                Result.success(api.health().toModel())
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
}

internal fun HealthOutput.toModel() = SystemHealth(isUp = status == HealthOutput.Status.OK, version = version)
