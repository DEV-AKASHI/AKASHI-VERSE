plugins {
    alias(libs.plugins.akashi.jvm.library)
}

dependencies {
    api(libs.kotlinx.collections.immutable)
    implementation(libs.kotlinx.datetime)
}
