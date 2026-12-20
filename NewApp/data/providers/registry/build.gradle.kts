plugins {
    alias(libs.plugins.akashi.jvm.library)
}

dependencies {
    api(project(":data:providers:api"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.core)
}
