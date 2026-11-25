import com.android.build.api.dsl.ApplicationExtension
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        extensions.configure<ApplicationExtension> {
            compileSdk {
                version = release(BuildConstants.COMPILE_SDK) { minorApiLevel = BuildConstants.COMPILE_SDK_MINOR }
            }
            defaultConfig {
                minSdk = BuildConstants.MIN_SDK
                targetSdk = BuildConstants.TARGET_SDK
            }
            buildFeatures {
                compose = true
                buildConfig = true
            }
        }
        configureKotlinAndroid()
        dependencies {
            add("implementation", platform(libs.lib("compose-bom")))
            add("implementation", platform(libs.lib("koin-bom")))
        }
    }
}
