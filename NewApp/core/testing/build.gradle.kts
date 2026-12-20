plugins {
    alias(libs.plugins.akashi.jvm.library)
}

dependencies {
    api(project(":core:model"))
    api(project(":core:domain"))
    api(libs.junit)
    api(libs.kotlin.test)
    api(libs.kotlinx.coroutines.test)
    api(libs.turbine)
    api(libs.google.truth)
    api(libs.mockk)
}
