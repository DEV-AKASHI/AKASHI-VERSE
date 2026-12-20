plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.compose)
}

android {
    namespace = "com.akashiverse.core.ui"
}

dependencies {
    api(project(":core:designsystem"))

    implementation(libs.androidx.core)
    implementation(libs.bundles.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)

    // Coil expuesto como api: las features piden imagenes con el mismo componente.
    api(libs.coil.compose)
    api(libs.coil.network.okhttp)
}
