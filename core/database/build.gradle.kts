plugins {
    alias(libs.plugins.buscore.android.library)
    alias(libs.plugins.ksp)
}

android { namespace = "dev.juniorz.buscore.core.database" }

ksp { arg("room.schemaLocation", "$projectDir/schemas") }

dependencies {
    api(libs.room.runtime)
    ksp(libs.room.compiler)
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.koin.android)
}
