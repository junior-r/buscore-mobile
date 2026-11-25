plugins { alias(libs.plugins.buscore.android.feature) }

android { namespace = "dev.juniorz.buscore.feature.knowledge" }

dependencies { implementation(libs.media3.exoplayer) }
