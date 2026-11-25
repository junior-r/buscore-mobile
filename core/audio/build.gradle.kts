plugins { alias(libs.plugins.buscore.android.library) }

android { namespace = "dev.juniorz.buscore.core.audio" }

dependencies {
    implementation(project(":core:domain"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
