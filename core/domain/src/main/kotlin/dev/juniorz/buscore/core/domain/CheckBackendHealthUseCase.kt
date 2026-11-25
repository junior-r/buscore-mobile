package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.SystemHealth

/**
 * Checks whether the BusCore backend is reachable. The upload worker (Phase 2) calls this before
 * each attempt and backs off when the backend is down.
 */
class CheckBackendHealthUseCase(
    private val repository: SystemRepository,
) {
    suspend operator fun invoke(): Result<SystemHealth> = repository.health()
}
