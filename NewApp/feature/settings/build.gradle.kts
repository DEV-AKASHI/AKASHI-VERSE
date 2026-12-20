plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.settings"
}

dependencies {
    implementation(libs.zxing.core)
    implementation(project(":core:network"))
    testImplementation(project(":core:testing"))
}
