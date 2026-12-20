plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.compose)
}

android {
    namespace = "com.akashiverse.core.designsystem"
}

dependencies {
    implementation(libs.bundles.compose)
}
