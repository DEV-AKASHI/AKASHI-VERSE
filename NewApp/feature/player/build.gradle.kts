plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.player"
}

dependencies {
    implementation(project(":core:network"))
    testImplementation(project(":core:testing"))
    implementation(project(":core:player"))
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.ui.compose.material3)
}
