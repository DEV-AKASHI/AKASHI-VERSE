plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.compose)
    alias(libs.plugins.akashi.android.hilt)
}

android {
    namespace = "com.akashiverse.core.player"
}

dependencies {
    androidTestImplementation(libs.androidx.test.runner)
    api(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:network"))

    api(libs.bundles.media3.playback)
    implementation(libs.androidx.media3.effect)
    api(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.ui)
    implementation(libs.bundles.compose)
    implementation(libs.kotlinx.coroutines.android)
}
