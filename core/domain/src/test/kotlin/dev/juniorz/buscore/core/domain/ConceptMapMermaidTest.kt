package dev.juniorz.buscore.core.domain

import dev.juniorz.buscore.core.model.ConceptMapData
import dev.juniorz.buscore.core.model.ConceptMapEdge
import dev.juniorz.buscore.core.model.ConceptMapNode
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ConceptMapMermaidTest {
    @Test
    fun `draws concepts, labelled relations and dashed unverified concepts with escaped labels`() {
        val map =
            ConceptMapData(
                nodes =
                    listOf(
                        ConceptMapNode("a", "Fase (VRM)", verified = true, firstMs = 0),
                        ConceptMapNode("b", "VCORE \"1.2 V\"", verified = false, firstMs = null),
                    ),
                edges = listOf(ConceptMapEdge("a", "b", "POWERS"), ConceptMapEdge("a", "zz", "PART_OF")),
            )
        val out = conceptMapMermaid(map) { if (it == "POWERS") "alimenta" else it }
        assertEquals(
            """
            flowchart LR
              c0("Fase VRM")
              c1("VCORE '1.2 V'")
              c0 -->|"alimenta"| c1
              classDef unverified stroke-dasharray: 5 4
              class c1 unverified

            """.trimIndent(),
            out,
        )
    }
}
