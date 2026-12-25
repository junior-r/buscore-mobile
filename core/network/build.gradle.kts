plugins {
    alias(libs.plugins.buscore.android.library)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.openapi.generator)
}

android { namespace = "dev.juniorz.buscore.core.network" }

// DTOs are generated from the pinned backend contract (contracts/openapi.json, see
// contracts.lock). Never edit generated code: run `./gradlew :core:network:openApiGenerate`.
val generatedDir = layout.buildDirectory.dir("generated/openapi")
val pinnedContract = rootProject.file("contracts/openapi.json")
val normalizedContract = layout.buildDirectory.file("contract/openapi.normalized.json")

// 3.1 → 3.0 nullability rewrite for the generator only (see build-logic NormalizeOpenApiTask).
val normalizeContract =
    tasks.register<NormalizeOpenApiTask>("normalizeContract") {
        contract.set(pinnedContract)
        normalized.set(normalizedContract)
    }

openApiGenerate {
    generatorName.set("kotlin")
    cleanupOutput.set(true) // no stale models from older contracts
    inputSpec.set(normalizedContract.map { it.asFile.absolutePath })
    outputDir.set(generatedDir.map { it.asFile.absolutePath })
    packageName.set("dev.juniorz.buscore.core.network.generated")
    modelPackage.set("dev.juniorz.buscore.core.network.generated.model")
    globalProperties.set(mapOf("models" to "", "modelDocs" to "false", "modelTests" to "false"))
    configOptions.set(
        mapOf(
            "serializationLibrary" to "kotlinx_serialization",
            "dateLibrary" to "string",
            "enumPropertyNaming" to "UPPERCASE",
            "sourceFolder" to "src/main/kotlin",
        ),
    )
    // Values added by newer backends (e.g. a new visual kind) decode as UNKNOWN_DEFAULT_OPEN_API
    // instead of failing the whole response in installed app versions.
    additionalProperties.set(mapOf("enumUnknownDefaultCase" to "true"))
    // kotlinx.serialization has no built-in serializers for java.util.UUID / BigDecimal.
    // Free-form objects (passkey ceremony JSON) stay raw JSON: kotlinx.serialization cannot encode kotlin.Any.
    typeMappings.set(
        mapOf(
            "UUID" to "kotlin.String",
            "number" to "kotlin.Double",
            "decimal" to "kotlin.Double",
            "AnyType" to "JsonElement",
        ),
    )
    importMappings.set(
        mapOf(
            "java.util.UUID" to "kotlin.String",
            "java.math.BigDecimal" to "kotlin.Double",
            "JsonElement" to "kotlinx.serialization.json.JsonElement",
        ),
    )
    // `package` is a Kotlin keyword: the generator escapes it badly in enum serializer names.
    nameMappings.set(mapOf("package" to "pkg"))
}
tasks.named("openApiGenerate") { dependsOn(normalizeContract) }

// AGP 9 rejects Provider dirs in source sets; a fixed path is fine (generated, read-only).
android.sourceSets
    .getByName("main")
    .kotlin.directories
    .add("build/generated/openapi/src/main/kotlin")
tasks.named("preBuild") { dependsOn("openApiGenerate") } // upstream of every Android task
tasks.matching { it.name.startsWith("runKtlint") }.configureEach { dependsOn("openApiGenerate") }

ktlint { filter { exclude { it.file.path.contains("generated") } } }

dependencies {
    implementation(project(":core:security"))
    api(libs.retrofit)
    api(libs.okhttp)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.serialization.json)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.kotlinx.coroutines.test)
}
