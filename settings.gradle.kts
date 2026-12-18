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
        google()
        mavenCentral()
    }
}

rootProject.name = "FileFlow"

include(
    ":app",
    ":core:model",
    ":core:storage",
    ":core:operations",
    ":core:archive",
    ":core:automation",
    ":core:bin",
    ":core:secret",
    ":core:index",
    ":core:storage-android",
    ":core:storage-filesystem",
    ":feature:browser",
)
