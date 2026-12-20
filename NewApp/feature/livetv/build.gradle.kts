plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.livetv"
}

dependencies {
    implementation(project(":core:network"))
    implementation(project(":core:player"))
    implementation(libs.androidx.media3.ui.compose)
    implementation(libs.androidx.media3.ui.compose.material3)
    testImplementation(project(":core:testing"))
}
