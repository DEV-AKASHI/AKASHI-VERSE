import java.util.Properties

plugins {
    alias(libs.plugins.akashi.android.library)
    alias(libs.plugins.akashi.android.hilt)
}

val envFile = rootProject.file(".env")
val envProps = Properties().apply {
    if (envFile.exists()) {
        envFile.inputStream().use { load(it) }
    }
}
val debugPeliapiUrl = (
    envProps.getProperty("PELIAPI_URL")?.trim()?.trimEnd('/')?.takeIf { it.isNotEmpty() } ?: ""
).replace("\"", "\\\"")

val endpointDiscoveryUrl = (
    (findProperty("havenDiscoveryUrl") as? String)?.trim()?.takeIf { it.isNotEmpty() }
        ?: envProps.getProperty("HAVEN_DISCOVERY_URL")?.trim()?.takeIf { it.isNotEmpty() }
        ?: "https://api.github.com/gists/fd46e3847cbcc092735113c7ccff87aa"
).replace("\"", "\\\"")

android {
    namespace = "com.akashiverse.core.data"

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        getByName("debug") {
            buildConfigField("String", "DEFAULT_PELIAPI_URL", "\"$debugPeliapiUrl\"")
            buildConfigField("String", "ENDPOINT_DISCOVERY_URL", "\"$endpointDiscoveryUrl\"")
        }
        getByName("release") {
            buildConfigField("String", "DEFAULT_PELIAPI_URL", "\"\"")
            buildConfigField("String", "ENDPOINT_DISCOVERY_URL", "\"$endpointDiscoveryUrl\"")
        }
    }
}

dependencies {
    api(project(":core:domain"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:network"))
    implementation(project(":core:database"))

    implementation(project(":data:providers:api"))
    implementation(project(":data:providers:registry"))
    implementation(project(":data:providers:peliapi"))
    implementation(project(":data:providers:explore"))

    implementation(project(":data:iptv:parser"))
    implementation(project(":data:iptv:source"))

    implementation(libs.kotlinx.coroutines.android)

    testImplementation(project(":core:testing"))
}
