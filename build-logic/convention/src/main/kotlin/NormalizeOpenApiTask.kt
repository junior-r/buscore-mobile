import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import org.gradle.api.DefaultTask
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.InputFile
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction

/**
 * openapi-generator 7.x handles OpenAPI 3.1 nullability badly (`type: [T, "null"]` and
 * `anyOf: [T, {type: null}]` become non-null fields or wrapper classes). This writes a copy of the
 * pinned contract in the equivalent 3.0 form (`nullable: true`, nullable `$ref` as
 * `allOf + nullable`, `const` → one-value `enum`) for the generator only. The pinned
 * contract (contracts/openapi.json, contracts.lock) never changes.
 */
@CacheableTask
abstract class NormalizeOpenApiTask : DefaultTask() {
    @get:InputFile
    @get:PathSensitive(PathSensitivity.NONE)
    abstract val contract: RegularFileProperty

    @get:OutputFile
    abstract val normalized: RegularFileProperty

    @TaskAction
    fun normalize() {
        @Suppress("UNCHECKED_CAST")
        val doc = normalizeNode(JsonSlurper().parse(contract.get().asFile)) as MutableMap<String, Any?>
        doc["openapi"] = "3.0.3"
        normalized.get().asFile.writeText(JsonOutput.prettyPrint(JsonOutput.toJson(doc)))
    }

    companion object {
        private fun isNull(node: Any?) = node is Map<*, *> && node["type"] == "null"

        fun normalizeNode(node: Any?): Any? =
            when (node) {
                is List<*> -> node.map(::normalizeNode)
                is Map<*, *> -> {
                    val out = LinkedHashMap<String, Any?>()
                    node.forEach { (k, v) -> out[k as String] = v }
                    (out["type"] as? List<*>)?.let { types ->
                        val concrete = types.filter { it != "null" }
                        if (concrete.size == 1) out["type"] = concrete.single()
                        if (types.contains("null")) out["nullable"] = true
                    }
                    for (key in listOf("anyOf", "oneOf")) {
                        val options = out[key] as? List<*> ?: continue
                        val others = options.filterNot(::isNull)
                        if (others.size == 1 && options.size == 2) {
                            out.remove(key)
                            val only = others.single() as Map<*, *>
                            // 3.0 ignores siblings of $ref, so a nullable reference is allOf + nullable.
                            if (only.containsKey("\$ref")) {
                                out["allOf"] = listOf(only)
                            } else {
                                only.forEach { (k, v) -> out.putIfAbsent(k as String, v) }
                            }
                            out["nullable"] = true
                        }
                    }
                    out.remove("const")?.let { out["enum"] = listOf(it) }
                    out.remove("propertyNames") // 3.1 only; maps stay string-keyed
                    out.mapValues { (_, v) -> normalizeNode(v) }
                }
                else -> node
            }
    }
}
