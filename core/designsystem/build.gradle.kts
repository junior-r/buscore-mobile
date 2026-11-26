plugins {
    alias(libs.plugins.buscore.android.library)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "dev.juniorz.buscore.core.designsystem"
    buildFeatures { compose = true }
}

dependencies {
    api(platform(libs.compose.bom))
    api(libs.compose.ui)
    api(libs.compose.material3)
    implementation(libs.kotlinx.coroutines.core)
}
