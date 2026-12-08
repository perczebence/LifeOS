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

include(":desktopApp")
include(":core:common")
include(":core:ui")
include(":core:database")
include(":features:dashboard")
include(":features:home_tasks")
include(":features:weight_diet")
include(":features:routine")
include(":features:fasting")

val hasAndroidSdk = !System.getenv("ANDROID_HOME").isNullOrBlank() ||
    !System.getenv("ANDROID_SDK_ROOT").isNullOrBlank() ||
    file("local.properties").exists()

if (hasAndroidSdk) {
    include(":androidApp")
}