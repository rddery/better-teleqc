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
        // Maven Central rate-limits (HTTP 429) the cloud-container proxy; Google's
        // mirror of Central is fast and current, so it goes first everywhere.
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        gradlePluginPortal()
        // Last resort: a 429 from Central is a hard failure, not a "not found".
        mavenCentral()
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
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

rootProject.name = "better-teleqc"

include(":app")
include(":core:model")
include(":core:network")
include(":core:data")
include(":core:designsystem")
include(":core:player")
include(":core:testing")
include(":feature:home")
include(":feature:browse")
include(":feature:details")
include(":feature:search")
include(":feature:player")
include(":feature:live")
include(":feature:settings")
