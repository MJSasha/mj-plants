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
rootProject.name = "MJPlants"
include(":app")
check(file("vendor/mj-base/settings.gradle.kts").isFile) {
    "Run git submodule update --init --recursive"
}
includeBuild("vendor/mj-base") {
    dependencySubstitution {
        substitute(module("dev.mjbase:mj-ui")).using(project(":mj-ui"))
        substitute(module("dev.mjbase:mj-foundation")).using(project(":mj-foundation"))
    }
}
