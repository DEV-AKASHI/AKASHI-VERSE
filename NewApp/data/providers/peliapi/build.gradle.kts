plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.akashiverse.providers.peliapi"
}

dependencies {
    api(project(":data:providers:api"))
    implementation(project(":core:common"))
    implementation(project(":core:network"))

    implementation(libs.okhttp)
    implementation(libs.retrofit2)
    implementation(libs.kotlinx.serialization)
    implementation(libs.kotlinx.coroutines.android)
}
