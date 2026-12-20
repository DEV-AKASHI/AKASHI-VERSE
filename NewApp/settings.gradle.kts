@file:Suppress("UnstableApiUsage")

pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "AkashiVerse"

// Aplicaciones independientes que comparten módulos.
include(":app-mobile")
include(":app-tv")

// Núcleo compartido.
include(":core:common")
include(":core:model")
include(":core:domain")
include(":core:network")
include(":core:database")
include(":core:data")
include(":core:designsystem")
include(":core:ui")
include(":core:player")
include(":core:testing")

// Proveedores web de catálogo VOD.
include(":data:providers:api")
include(":data:providers:registry")
include(":data:providers:peliapi")
include(":data:providers:explore")

// IPTV nativo (M3U/M3U8).
include(":data:iptv:parser")
include(":data:iptv:source")

// Features de presentación.
include(":feature:home")
include(":feature:search")
include(":feature:detail")
include(":feature:player")
include(":feature:favorites")
include(":feature:history")
include(":feature:settings")
include(":feature:livetv")
include(":feature:explore")
