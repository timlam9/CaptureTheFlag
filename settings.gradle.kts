rootProject.name = "CaptureTheFlag"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

pluginManagement {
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
        google()
        mavenCentral()
    }
}

include(":core")
include(":server")
// The server's Docker image has no Android SDK: ./gradlew :server:installDist -PserverOnly
if (!providers.gradleProperty("serverOnly").isPresent) {
    include(":shared")
    include(":androidApp")
}
