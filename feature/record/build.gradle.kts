plugins { alias(libs.plugins.buscore.android.feature) }

android { namespace = "dev.juniorz.buscore.feature.record" }

dependencies { implementation(libs.androidx.activity.compose) }
