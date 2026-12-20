plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.detail"
}

dependencies {
    implementation(project(":core:network"))
    implementation(project(":core:player"))
    implementation(libs.androidx.media3.ui.compose)
    testImplementation(project(":core:testing"))
}
