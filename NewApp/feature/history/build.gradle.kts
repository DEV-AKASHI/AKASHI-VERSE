plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.history"
}

dependencies {
    testImplementation(project(":core:testing"))
}
