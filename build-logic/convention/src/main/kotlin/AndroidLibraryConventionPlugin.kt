import com.android.build.api.dsl.LibraryExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        extensions.configure<LibraryExtension> {
            compileSdk {
                version = release(BuildConstants.COMPILE_SDK) { minorApiLevel = BuildConstants.COMPILE_SDK_MINOR }
            }
            defaultConfig { minSdk = BuildConstants.MIN_SDK }
        }
        configureKotlinAndroid()
        dependencies {
            add("implementation", platform(libs.lib("koin-bom")))
            add("implementation", libs.lib("koin-core"))
        }
    }
}
