package dev.juniorz.buscore.feature.knowledge.presentation

/** Spanish labels for the backend enums (unknown values fall back to the raw value). */
private val KINDS =
    mapOf(
        "COMPONENT" to "Componente",
        "RAIL" to "Línea de alimentación",
        "SIGNAL" to "Señal",
        "CIRCUIT_STAGE" to "Etapa",
        "TOPOLOGY" to "Topología",
        "PROCEDURE" to "Procedimiento",
        "MEASUREMENT_POINT" to "Punto de medición",
        "FAILURE_MODE" to "Falla",
        "TOOL" to "Herramienta",
        "PRINCIPLE" to "Principio",
    )

private val RELATIONS =
    mapOf(
        "PART_OF" to ("es parte de" to "incluye"),
        "POWERS" to ("alimenta a" to "es alimentado por"),
        "ENABLES" to ("habilita" to "es habilitado por"),
        "DRIVES" to ("excita a" to "es excitado por"),
        "CONTROLS" to ("controla" to "es controlado por"),
        "FEEDS_BACK" to ("realimenta a" to "recibe realimentación de"),
        "PRECEDES" to ("va antes de" to "va después de"),
        "MEASURED_AT" to ("se mide en" to "es punto de medición de"),
        "FAILS_AS" to ("falla como" to "es falla de"),
        "DIAGNOSED_BY" to ("se diagnostica con" to "sirve para diagnosticar"),
        "SIMILAR_TO" to ("se parece a" to "se parece a"),
        "IS_A" to ("es un(a)" to "tipo:"),
    )

fun kindLabel(kind: String): String = KINDS[kind] ?: kind

/** Relation read from the current concept's side. */
fun relationLabel(
    type: String,
    outgoing: Boolean,
): String = RELATIONS[type]?.let { if (outgoing) it.first else it.second } ?: type

/** mm:ss (h:mm:ss past one hour). */
fun formatClock(ms: Long): String {
    val total = ms / 1000
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}
