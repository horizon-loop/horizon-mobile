pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        // CI publishes the library to Maven Local first (`./gradlew :horizon:publishToMavenLocal` in android/), so
        // the sample builds against this commit. Your app needs only google() and mavenCentral().
        mavenLocal {
            content { includeGroup("com.horizonloop") }
        }
        google()
        mavenCentral()
    }
}

rootProject.name = "horizon-sample-kmp"
include(":shared", ":androidApp")
