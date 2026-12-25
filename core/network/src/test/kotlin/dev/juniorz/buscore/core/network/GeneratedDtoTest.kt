package dev.juniorz.buscore.core.network

import dev.juniorz.buscore.core.network.generated.model.AudioJobDetailOutput
import dev.juniorz.buscore.core.network.generated.model.ConceptMapOutput
import dev.juniorz.buscore.core.network.generated.model.LatestVisualSuggestionsOutput
import dev.juniorz.buscore.core.network.generated.model.PhotoAnalysisResultOutput
import dev.juniorz.buscore.core.network.generated.model.SchematicListOutput
import dev.juniorz.buscore.core.network.generated.model.SchematicListOutputItemsInner
import dev.juniorz.buscore.core.network.generated.model.SearchResultOutput
import dev.juniorz.buscore.core.network.generated.model.SessionDetailOutput
import dev.juniorz.buscore.core.network.generated.model.SessionPageOutput
import kotlinx.serialization.json.Json
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Test

/**
 * Guards the generated DTOs against the real JSON shapes of the contract (nullable fields,
 * uuids, numbers), so a generator regression fails here and not at runtime in the app.
 */
class GeneratedDtoTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `audio job detail with nulls decodes`() {
        val dto =
            json.decodeFromString<AudioJobDetailOutput>(
                """
                {"id":"01a205e8-ac8e-7fa6-9804-d2836e678e1b","state":"WAITING_TRANSCRIPTION_API",
                 "stateReason":null,"attempt":0,"remoteStatus":null,"remoteProgress":null,
                 "lastErrorCode":null,"submittedAt":null,"createdAt":"2026-11-23T00:59:44.511Z",
                 "updatedAt":"2026-11-23T00:59:44.511Z","sessionId":null,
                 "events":[{"fromState":null,"toState":"UPLOADING","reason":null,"at":"2026-11-23T00:59:44.511Z"}]}
                """.trimIndent(),
            )
        assertNull(dto.stateReason)
        assertNull(dto.sessionId)
        assertNull(dto.events.single().fromState)
    }

    @Test
    fun `session page with progress numbers and nullable job decodes`() {
        val dto =
            json.decodeFromString<SessionPageOutput>(
                """
                {"items":[{"id":"01a205b7-4f8b-79cb-827f-4ce48db3e81e","title":"Demo","status":"PROCESSING",
                 "language":"es","heldOn":"2026-11-20","durationSec":60.0065,"createdAt":"2026-11-23T00:00:00.000Z",
                 "topic":{"id":"01a2059f-a732-7e85-b4a3-52be6bb10fc4","name":"Clases"},
                 "categoryId":"01a2059f-a732-7e85-b4a3-52be6bb10fc5","transcriptReady":true,"latestJob":null}],
                 "nextCursor":null}
                """.trimIndent(),
            )
        val item = dto.items.single()
        assertEquals("2026-11-20", item.heldOn)
        assertEquals(60.0065, item.durationSec)
        assertNull(item.latestJob)
        assertNull(dto.nextCursor)
    }

    @Test
    fun `search hit with a title match (no segment) decodes`() {
        val dto =
            json.decodeFromString<SearchResultOutput>(
                """
                {"query":"vrm","terms":[],"concepts":[],"degraded":["semantic"],"hits":[{"sessionId":"01a205b7-4f8b-79cb-827f-4ce48db3e81e","sessionTitle":"VRM",
                 "topic":{"id":"01a2059f-a732-7e85-b4a3-52be6bb10fc4","name":"Clases"},"chunkId":null,"segment":null,"segmentTo":null,
                 "snippet":"VRM","rank":0.2,"matchedBy":["title"]}]}
                """.trimIndent(),
            )
        assertNull(dto.hits.single().segment)
        assertNull(dto.hits.single().chunkId)
        assertEquals(0.2, dto.hits.single().rank)
    }

    @Test
    fun `concept detail decodes with relations, mentions and measurements`() {
        val dto =
            json.decodeFromString<dev.juniorz.buscore.core.network.generated.model.ConceptDetailOutput>(
                """
                {"id":"c1","canonicalName":"VRM phase","kind":"CIRCUIT_STAGE","definition":"Etapa buck","status":"VERIFIED",
                 "mentionCount":1,"sessionCount":1,"suggestedMerge":null,"partNumbers":[],"aliases":["fase"],"reviewed":false,
                 "mentions":[{"sessionId":"s1","sessionTitle":"Clase","topic":{"id":"t1","name":"VRM"},"segmentFrom":1,"startMs":5000,"quote":"cada fase","groundingScore":1}],
                 "relations":[{"type":"POWERS","direction":"OUT","status":"VERIFIED","concept":{"id":"c2","canonicalName":"VCORE","kind":"RAIL"}}],
                 "measurements":[{"subject":"VCORE","quantity":"voltage","value":1.2,"unit":"V","condition":null,"sessionId":"s1","startMs":35000}]}
                """.trimIndent(),
            )
        assertEquals(
            "VCORE",
            dto.relations
                .single()
                .concept.canonicalName,
        )
        assertEquals(1.2, dto.measurements.single().`value`)
    }

    @Test
    fun `study queue and grounded answer decode`() {
        val q =
            json.decodeFromString<dev.juniorz.buscore.core.network.generated.model.StudyQueueOutput>(
                """
                {"now":"2026-11-24T10:00:00.000Z","dueCount":1,"newCount":0,"reviewedToday":2,
                 "items":[{"id":"k1","conceptId":"c1","conceptName":"VCORE","type":"CLOZE","front":"Completa","back":"VCORE",
                   "source":{"sessionId":"s1","sessionTitle":"Clase","quote":"el VCORE ronda","startMs":35000},
                   "state":{"due":"2026-11-24T09:00:00.000Z","state":"REVIEW","reps":3,"lapses":0,"stability":4.2,"scheduledDays":3}}]}
                """.trimIndent(),
            )
        assertEquals(
            35000,
            q.items
                .single()
                .source.startMs,
        )
        val a =
            json.decodeFromString<dev.juniorz.buscore.core.network.generated.model.QaResultOutput>(
                """
                {"question":"q","mode":"EXCERPTS_ONLY","answer":null,"short":null,"citations":[],
                 "excerpts":[{"n":1,"sessionId":"s1","sessionTitle":"Clase","startMs":null,"snippet":"x"}],"degradedReason":"Sin cuota"}
                """.trimIndent(),
            )
        assertEquals("EXCERPTS_ONLY", a.mode.value)
    }

    @Test
    fun `voice answer without server audio decodes`() {
        val dto =
            json.decodeFromString<dev.juniorz.buscore.core.network.generated.model.VoiceAnswerOutput>(
                """
                {"question":"qué es el vcore","mode":"ANSWER","answer":"El VCORE [1].","short":"El VCORE.",
                 "citations":[{"n":1,"sessionId":"s1","sessionTitle":"Clase","startMs":4200,"snippet":"vcore"}],
                 "excerpts":[],"degradedReason":null,"transcript":"qué es el vcore","spokenText":"El VCORE.","audioUrl":null}
                """.trimIndent(),
            )
        assertEquals("qué es el vcore", dto.transcript)
        assertEquals(4200, dto.citations.single().startMs)
        assertNull(dto.audioUrl)
    }

    @Test
    fun `photo analysis with null designators decodes`() {
        val dto =
            json.decodeFromString<PhotoAnalysisResultOutput>(
                """
                {"analysis":{"title":"Fase VRM","summary":"Dos MOSFET.","components":[{"kind":"MOSFET","designator":null,"marking":"4C10N","notes":null}],
                "observations":["Flux"],"possibleIssues":[{"issue":"Corto","reason":"Quemadura"}],"suggestedTags":["vrm"],"confidence":0.7},
                "provider":"openrouter","modelId":null,"analyzedAt":"2026-11-25T21:00:00.000Z"}
                """.trimIndent(),
            )
        assertNull(dto.analysis.components[0].designator)
        assertEquals("4C10N", dto.analysis.components[0].marking)
        assertEquals(0.7, dto.analysis.confidence)
        assertNull(dto.modelId)
    }

    /** Real responses of the dev API (study visuals, suggestions, concept map, job progress). */
    private fun fixture(name: String) = checkNotNull(javaClass.getResource("/contract/$name.json")).readText()

    @Test
    fun `visuals with typed study content decode`() {
        val dto = json.decodeFromString<SchematicListOutput>(fixture("visuals"))
        val components = dto.items.first { it.kind.value == "KEY_COMPONENTS" }.components
        assertNotNull(components)
        assertEquals("components.v1", components!!.schema.value)
        assertNotNull(dto.items.first { it.kind.value == "MIND_MAP" }.mindMap)
        assertNotNull(dto.items.first { it.kind.value == "DIAGNOSTIC_FLOW" }.diagnosticFlow)
        assertNull(dto.items.first { it.kind.value == "POWER_TREE" }.timeline)
    }

    @Test
    fun `visual kinds unknown to this app version decode instead of failing the list`() {
        val dto =
            json.decodeFromString<SchematicListOutput>(
                """
                {"items":[{"id":"01a20b49-e5e3-7d41-b011-0b2b050767c9","sessionId":"01a205b7-4f8b-79cb-827f-4ce48db3e81e",
                 "kind":"FUTURE_KIND","status":"READY","statusReason":null,"statusCode":null,"title":"Secuencia de encendido","focus":null,
                 "graph":null,"mindMap":null,"diagnosticFlow":null,"timeline":null,"components":null,"simulation":null,
                 "mermaid":null,"dot":null,"wavedrom":null,"retryAt":null,
                 "createdAt":"2026-11-24T02:02:02.085Z","updatedAt":"2026-11-24T02:02:11.799Z"}]}
                """.trimIndent(),
            )
        assertEquals(SchematicListOutputItemsInner.Kind.UNKNOWN_DEFAULT_OPEN_API, dto.items.single().kind)
        assertEquals("Secuencia de encendido", dto.items.single().title)
    }

    @Test
    fun `suggestions, concept map and job progress decode`() {
        assertEquals(
            "READY",
            json
                .decodeFromString<LatestVisualSuggestionsOutput>(fixture("suggestions"))
                .run
                ?.status
                ?.value,
        )
        val map = json.decodeFromString<ConceptMapOutput>(fixture("map"))
        assertEquals(11, map.nodes.size)
        assertEquals(1.0, json.decodeFromString<SessionDetailOutput>(fixture("session")).latestJob?.progress)
    }
}
