package dev.juniorz.buscore.core.data.visuals

import dev.juniorz.buscore.core.model.VisualKind
import dev.juniorz.buscore.core.model.VisualStatus
import dev.juniorz.buscore.core.network.generated.model.SchematicListOutput
import dev.juniorz.buscore.core.network.generated.model.VisualSuggestionRunOutput
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/** A newer backend may send visual kinds this app version does not know (e.g. SIMULATION). */
class VisualsMappingTest {
    private val json = Json { ignoreUnknownKeys = true }

    private fun item(kind: String) =
        """
        {"id":"v-$kind","sessionId":"s1","kind":"$kind","status":"READY","statusReason":null,"statusCode":null,"title":"T $kind","focus":null,
         "graph":null,"mindMap":null,"diagnosticFlow":null,"timeline":null,"components":null,"simulation":null,
         "mermaid":"flowchart TD\n a --> b","dot":null,"wavedrom":null,"retryAt":null,
         "createdAt":"2026-11-24T02:02:02.085Z","updatedAt":"2026-11-24T02:02:11.799Z"}
        """.trimIndent()

    @Test
    fun `unknown kinds stay in the list as unsupported, without content`() {
        val list = json.decodeFromString<SchematicListOutput>("""{"items":[${item("SIMULATION")},${item("BLOCK")}]}""")

        val visuals = list.items.map { it.toModel() }

        assertEquals(2, visuals.size)
        val unknown = visuals.first { it.id == "v-SIMULATION" }
        assertTrue(unknown.unsupported)
        assertNull(unknown.kind)
        assertNull(unknown.mermaid)
        assertEquals(VisualStatus.READY, unknown.status)
        assertEquals("T SIMULATION", unknown.title)
        val known = visuals.first { it.id == "v-BLOCK" }
        assertFalse(known.unsupported)
        assertEquals(VisualKind.BLOCK, known.kind)
        assertEquals("flowchart TD\n a --> b", known.mermaid)
    }

    @Test
    fun `suggestions of unknown kinds are skipped (the app cannot request them)`() {
        val run =
            json.decodeFromString<VisualSuggestionRunOutput>(
                """
                {"id":"r1","sessionId":"s1","status":"READY","statusReason":null,"statusCode":null,
                 "items":[{"kind":"SIMULATION","title":"Simular","reason":"r","focus":null},
                          {"kind":"MIND_MAP","title":"Mapa","reason":"r","focus":null}],
                 "retryAt":null,"createdAt":"2026-11-24T02:02:02.085Z","updatedAt":"2026-11-24T02:02:11.799Z"}
                """.trimIndent(),
            )

        assertEquals(listOf(VisualKind.MIND_MAP), run.toModel().items.map { it.kind })
    }

    @Test
    fun `circuit graphs keep pieces with symbol and package, and power trees read top-down`() {
        val graph =
            """
            {"schema":"bsg.v1","kind":"POWER_TREE","title":"VRM",
             "nodes":[{"id":"b","label":"B+","type":"RAIL","symbol":null,"package":null,"level":0,"voltage":"19 V","conceptName":null,"evidence":null,"startMs":null},
                      {"id":"q","label":"Q1","type":"COMPONENT","symbol":"MOSFET_N","package":"TO_252","level":1,"voltage":null,"conceptName":null,"evidence":null,"startMs":null}],
             "edges":[{"from":"b","to":"q","type":"POWERS","label":null}],"sequence":[],"sources":[]}
            """.trimIndent()
        val list =
            json.decodeFromString<SchematicListOutput>(
                """{"items":[${item("POWER_TREE").replace("\"graph\":null", "\"graph\":$graph")}]}""",
            )

        val g =
            list.items
                .single()
                .toModel()
                .graph!!

        assertTrue(g.topDown)
        assertEquals("TO_252", g.nodes[1].pkg)
        assertEquals("MOSFET_N", g.nodes[1].symbol)
        assertNull(g.nodes[0].pkg)
        assertEquals("POWERS", g.edges.single().type)
    }
}
