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

// The extras folder is the whole difference between the two editions: the full one builds with
// it, the simple one is this repository with it deleted. So it is included only when it is here,
// and nothing else in the build refers to it by name.
if (file("extras").isDirectory) {
    include(":extras")
}
