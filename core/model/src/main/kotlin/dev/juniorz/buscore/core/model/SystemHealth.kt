package dev.juniorz.buscore.core.model

/** Liveness of the BusCore backend, as the app needs it. */
data class SystemHealth(
    val isUp: Boolean,
    val version: String,
)
