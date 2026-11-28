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
        {"id":"v-$kind","sessionId":"s1","kind":"$kind","status":"READY","statusReason":null,"title":"T $kind","focus":null,
         "graph":null,"mindMap":null,"diagnosticFlow":null,"timeline":null,"components":null,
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
                {"id":"r1","sessionId":"s1","status":"READY","statusReason":null,
                 "items":[{"kind":"SIMULATION","title":"Simular","reason":"r","focus":null},
                          {"kind":"MIND_MAP","title":"Mapa","reason":"r","focus":null}],
                 "retryAt":null,"createdAt":"2026-11-24T02:02:02.085Z","updatedAt":"2026-11-24T02:02:11.799Z"}
                """.trimIndent(),
            )

        assertEquals(listOf(VisualKind.MIND_MAP), run.toModel().items.map { it.kind })
    }
}
