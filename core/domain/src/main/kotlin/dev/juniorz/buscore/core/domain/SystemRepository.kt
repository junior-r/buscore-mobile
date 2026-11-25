package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.SystemHealth

/** Port implemented in core:data. Domain code never sees HTTP or DTOs. */
interface SystemRepository {
    suspend fun health(): Result<SystemHealth>
}
