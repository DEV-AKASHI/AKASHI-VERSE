plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.hilt)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "com.akashiverse.core.network"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))

    api(libs.okhttp)
    api(libs.retrofit2)
    implementation(libs.okhttp.logging.interceptor)
    implementation(libs.retrofit2.kotlinx.serialization.converter)
    api(libs.kotlinx.serialization)
    implementation(libs.kotlinx.coroutines.android)
}
