plugins {
    alias(libs.plugins.akashi.android.feature)
}

android {
    namespace = "com.akashiverse.feature.explore"
}

dependencies {
    implementation(project(":core:player"))
    testImplementation(project(":core:testing"))
}
