import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

object BuildConstants {
    const val COMPILE_SDK = 37
    const val COMPILE_SDK_MINOR = 2 // AndroidX (Compose 1.13) requires 37.1+
    const val TARGET_SDK = 37
    const val MIN_SDK = 29 // D-10 (open)
    const val JVM_TARGET = 21
}

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.lib(alias: String) = findLibrary(alias).get()
