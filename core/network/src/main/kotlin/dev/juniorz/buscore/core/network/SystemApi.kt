package dev.juniorz.buscore.core.network

import dev.juniorz.buscore.core.network.generated.model.HealthOutput
import retrofit2.http.GET

/** BusCore backend system endpoints. The backend is the only server the app talks to. */
interface SystemApi {
    @GET("api/health")
    suspend fun health(): HealthOutput
}
