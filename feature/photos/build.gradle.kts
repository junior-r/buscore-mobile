plugins { alias(libs.plugins.buscore.android.feature) }

android { namespace = "dev.juniorz.buscore.feature.photos" }

// CameraX (Apache-2.0): capture straight into MediaStore (Pictures/BusCore).
dependencies {
    implementation(libs.camera.core)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
}
