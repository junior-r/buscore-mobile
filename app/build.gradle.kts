import java.util.Properties

plugins {
    alias(libs.plugins.buscore.android.application)
    alias(libs.plugins.kotlin.serialization)
}

// Release signing: the owner's keystore, referenced from keystore.properties (git-ignored; CI uses
// secrets). Never committed, never on the server (PROJECT_PROPOSAL §6.4).
val keystoreProps =
    Properties().apply {
        val file = rootProject.file("keystore.properties")
        if (file.exists()) file.inputStream().use(::load)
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
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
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
