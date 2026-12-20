plugins {
    alias(libs.plugins.akashi.jvm.library)
}

dependencies {
    api(project(":core:model"))
    implementation(project(":core:common"))
}
