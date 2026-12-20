import java.util.Properties

plugins {
    alias(libs.plugins.akashi.android.application)
    alias(libs.plugins.akashi.android.compose)
    alias(libs.plugins.akashi.android.hilt)
}

val envProps = Properties().apply {
    val envFile = rootProject.file(".env")
    if (envFile.exists()) envFile.inputStream().use { load(it) }
}
val havenVersionCode = (findProperty("havenVersionCode") as? String)?.toIntOrNull()
    ?: System.getenv("HAVEN_VERSION_CODE")?.toIntOrNull()
    ?: 1
val havenVersionName = (findProperty("havenVersionName") as? String)?.trim()?.takeIf { it.isNotEmpty() }
    ?: System.getenv("HAVEN_VERSION_NAME")?.trim()?.takeIf { it.isNotEmpty() }
    ?: "0.1.0"
val githubUpdatesRepo = (
    (findProperty("githubUpdatesRepo") as? String)?.trim()?.takeIf { it.isNotEmpty() }
        ?: envProps.getProperty("GITHUB_UPDATES_REPO")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "SCARLXRD-1/AKASHI-VERSE"
    ).replace("\"", "\\\"")

val releaseKeystorePath = System.getenv("HAVEN_KEYSTORE_PATH")?.trim().orEmpty()
val hasReleaseSigning = releaseKeystorePath.isNotEmpty() && file(releaseKeystorePath).exists()

android {
    namespace = "com.akashiverse.tv"

    buildFeatures {
        buildConfig = true
    }

    defaultConfig {
        applicationId = "com.akashidevhaven.tv"
        versionCode = havenVersionCode
        versionName = havenVersionName
        buildConfigField("String", "GITHUB_UPDATES_REPO", "\"$githubUpdatesRepo\"")
    }

    if (hasReleaseSigning) {
        signingConfigs {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("HAVEN_KEYSTORE_PASSWORD").orEmpty()
                keyAlias = System.getenv("HAVEN_KEY_ALIAS").orEmpty()
                keyPassword = System.getenv("HAVEN_KEY_PASSWORD").orEmpty()
            }
        }
        buildTypes {
            getByName("release") {
                signingConfig = signingConfigs.getByName("release")
            }
        }
    } else {
        // Permite compilar e instalar release optimizado con R8 en pruebas locales conservando datos del APK debug.
        buildTypes {
            getByName("release") {
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
}

dependencies {
    implementation(project(":core:common"))
    implementation(project(":core:model"))
    implementation(project(":core:domain"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))
    implementation(project(":core:data"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:ui"))
    implementation(project(":core:player"))

    implementation(project(":data:providers:api"))
    implementation(project(":data:providers:registry"))
    implementation(project(":data:providers:peliapi"))
    implementation(project(":data:iptv:parser"))
    implementation(project(":data:iptv:source"))

    implementation(project(":feature:home"))
    implementation(project(":feature:search"))
    implementation(project(":feature:detail"))
    implementation(project(":feature:player"))
    implementation(project(":feature:favorites"))
    implementation(project(":feature:history"))
    implementation(project(":feature:settings"))
    implementation(project(":feature:livetv"))
    implementation(project(":feature:explore"))

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.bundles.compose)
}
