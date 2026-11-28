package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.ConceptMapData

/**
 * The concept map as Mermaid text (static map on mobile, PROJECT_PROPOSAL §5.4): concepts as
 * rounded nodes, relations as labelled arrows; unverified concepts dashed. [relationLabel] gives
 * the user's language. Labels are escaped so server text never becomes Mermaid syntax.
 */
fun conceptMapMermaid(
    map: ConceptMapData,
    relationLabel: (String) -> String,
): String {
    val ids = map.nodes.mapIndexed { i, n -> n.id to "c$i" }.toMap()
    val lines = mutableListOf("flowchart LR")
    map.nodes.forEach { n -> lines += "  ${ids.getValue(n.id)}(\"${mermaidText(n.name)}\")" }
    map.edges.forEach { e ->
        val from = ids[e.from] ?: return@forEach
        val to = ids[e.to] ?: return@forEach
        lines += "  $from -->|\"${mermaidText(relationLabel(e.type))}\"| $to"
    }
    val unverified = map.nodes.filterNot { it.verified }.map { ids.getValue(it.id) }
    if (unverified.isNotEmpty()) {
        lines += "  classDef unverified stroke-dasharray: 5 4"
        lines += "  class ${unverified.joinToString(",")} unverified"
    }
    return lines.joinToString("\n", postfix = "\n")
}

private fun mermaidText(s: String) =
    s
        .replace(Regex("[\"`]"), "'")
        .replace("<", "＜")
        .replace(">", "＞")
        .replace(Regex("[{}\\[\\]()|#;]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
