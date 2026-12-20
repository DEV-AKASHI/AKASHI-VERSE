plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.hilt)
}

android {
    namespace = "com.akashiverse.iptv.source"
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":data:iptv:parser"))

    implementation(libs.okhttp)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.work.runtime.ktx)
}
