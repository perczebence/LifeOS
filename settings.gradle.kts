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

rootProject.name = "LifeOS"

include(":androidApp")
include(":core:common")
include(":core:ui")
include(":core:database")
include(":features:dashboard")
include(":features:home_tasks")
include(":features:weight_diet")
include(":features:routine")
include(":features:fasting")