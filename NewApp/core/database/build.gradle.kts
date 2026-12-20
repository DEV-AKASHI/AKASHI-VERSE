plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.hilt)
    alias(libs.plugins.akashi.android.room)
}

android {
    namespace = "com.akashiverse.core.database"
}

dependencies {
    api(project(":core:model"))
    implementation(libs.kotlinx.coroutines.android)
}
