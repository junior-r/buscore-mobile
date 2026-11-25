package dev.juniorz.buscore.konsist

import com.lemonappdev.konsist.api.Konsist
import com.lemonappdev.konsist.api.ext.list.withNameEndingWith
import com.lemonappdev.konsist.api.verify.assertFalse
import com.lemonappdev.konsist.api.verify.assertTrue
import org.junit.jupiter.api.Test

class ArchitectureTest {
    private val production = Konsist.scopeFromProduction()

    @Test
    fun `features only see domain, model and design system (never data, network, database, upload, audio, security)`() {
        val forbidden = listOf("data", "network", "database", "upload", "audio", "security").map { "dev.juniorz.buscore.core.$it." }
        production.files
            .filter { it.path.contains("/feature/") }
            .assertFalse { file -> file.imports.any { import -> forbidden.any { import.name.startsWith(it) } } }
    }

    @Test
    fun `repository implementations live in core data`() {
        production
            .classes()
            .withNameEndingWith("RepositoryImpl")
            .assertTrue { it.resideInPackage("dev.juniorz.buscore.core.data..") }
    }

    @Test
    fun `tokens are never logged`() {
        production.files.assertFalse { file ->
            Regex("Log\\.[dviwe]\\([^)]*(accessToken|refreshToken|password)").containsMatchIn(file.text)
        }
    }

    @Test
    fun `domain and model are pure Kotlin`() {
        production.files
            .filter { it.path.contains("/core/domain/") || it.path.contains("/core/model/") }
            .assertFalse { file ->
                file.imports.any { it.name.startsWith("android.") || it.name.startsWith("androidx.") || it.name.startsWith("retrofit2") }
            }
    }

    @Test
    fun `view models live in presentation and never take an Android Context`() {
        production
            .classes()
            .withNameEndingWith("ViewModel")
            .assertTrue { vm ->
                vm.resideInPackage("..presentation..") &&
                    vm.primaryConstructor?.parameters?.none { it.type.name == "Context" } ?: true
            }
    }

    @Test
    fun `no API keys or AI endpoints in the app`() {
        val forbidden = listOf("openrouter.ai", "avra.juniorz.dev", "api.anthropic.com", "sk-or-", "avra_")
        production.files.assertFalse { file -> forbidden.any { file.text.contains(it) } }
    }
}
