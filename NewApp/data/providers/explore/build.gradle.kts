plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.hilt)
}

android {
    namespace = "com.akashiverse.providers.explore"
}

dependencies {
    api(project(":data:providers:api"))
    implementation(project(":core:common"))
    implementation(project(":core:network"))

    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
