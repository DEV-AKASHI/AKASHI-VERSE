plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.search"
}

dependencies {
    testImplementation(project(":core:testing"))
}
