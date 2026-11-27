import java.util.Properties

plugins {
    alias(libs.plugins.buscore.android.application)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing: the owner's keystore. Locally from keystore.properties (git-ignored); in CI from
// BUSCORE_SIGNING_* environment variables, which win when set (GitHub secrets, keystore decoded into
// $RUNNER_TEMP, never the workspace). Never committed, never on the server (PROJECT_PROPOSAL §6.4).
val keystoreProps =
    Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (!providers.environmentVariable("BUSCORE_SIGNING_STORE_FILE").orNull.isNullOrBlank()) {
            mapOf(
                "storeFile" to "BUSCORE_SIGNING_STORE_FILE",
                "storePassword" to "BUSCORE_SIGNING_STORE_PASSWORD",
                "keyAlias" to "BUSCORE_SIGNING_KEY_ALIAS",
                "keyPassword" to "BUSCORE_SIGNING_KEY_PASSWORD",
            ).forEach { (key, env) -> providers.environmentVariable(env).orNull?.let { setProperty(key, it) } }
        } else if (file.exists()) {
            file.inputStream().use(::load)
            getProperty("storeFile")?.let { setProperty("storeFile", rootProject.file(it).absolutePath) }
        }
    }

android {
    namespace = "dev.juniorz.buscore"
    defaultConfig {
        applicationId = "dev.juniorz.buscore"
        versionCode = providers.gradleProperty("buscore.versionCode").get().toInt()
        versionName = providers.gradleProperty("buscore.versionName").get()
        buildConfigField("String", "BASE_URL", "\"${providers.gradleProperty("buscore.baseUrl").get()}\"")
    }
    signingConfigs {
        if (keystoreProps.getProperty("storeFile") != null) {
            create("release") {
                storeFile = file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // Emulator -> host: the web dev server (:3001) proxies /api and /files like Cloudflare does.
            buildConfigField("String", "BASE_URL", "\"${providers.gradleProperty("buscore.debugBaseUrl").get()}\"")
        }
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:data"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:security"))
    implementation(project(":core:upload"))
    implementation(project(":core:audio"))
    implementation(project(":core:designsystem"))
    implementation(project(":feature:home"))
    implementation(project(":feature:auth"))
    implementation(project(":feature:library"))
    implementation(project(":feature:knowledge"))
    implementation(project(":feature:study"))
    implementation(project(":feature:photos"))
    implementation(project(":feature:session"))
    implementation(project(":feature:record"))
    implementation(project(":feature:update"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.appcompat)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.compose.material3)
    implementation(libs.koin.android)
    implementation(libs.koin.androidx.compose)
    implementation(libs.koin.androidx.workmanager)
    implementation(libs.work.runtime.ktx)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.core)
}
