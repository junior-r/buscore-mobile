plugins { alias(libs.plugins.buscore.android.library) }

android { namespace = "dev.juniorz.buscore.core.data" }

dependencies {
    implementation(project(":core:domain"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:security"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.koin.android)
    implementation(libs.datastore.preferences)
    implementation(libs.kotlinx.serialization.json)
    // Player data source on the authenticated OkHttp client (bearer + refresh); features only see
    // media3's DataSource.Factory interface.
    api(libs.media3.datasource)
    implementation(libs.media3.datasource.okhttp)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.okhttp)
    testImplementation(libs.retrofit)
}
