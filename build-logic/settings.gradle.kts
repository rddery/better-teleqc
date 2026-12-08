pluginManagement {
    // Same order as the main build: Google's Maven Central mirror before Central and the plugin portal
    // (the portal redirects to repo.maven.apache.org, which rate-limits the cloud proxy).
    repositories {
        // kotlin-dsl lives only on the plugin portal; ask it first for exactly that.
        gradlePluginPortal {
            content {
                includeGroup("org.gradle.kotlin.kotlin-dsl")
                includeGroup("org.gradle.kotlin")
            }
        }
        maven("https://maven-central.storage-download.googleapis.com/maven2/")
        mavenCentral()
    }
}

dependencyResolutionManagement {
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
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") { from(files("../gradle/libs.versions.toml")) }
    }
}

rootProject.name = "build-logic"
include(":convention")
