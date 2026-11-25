plugins { alias(libs.plugins.buscore.android.library) }

android { namespace = "dev.juniorz.buscore.core.security" }

dependencies {
    implementation(libs.datastore.preferences)
    implementation(libs.koin.android)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
