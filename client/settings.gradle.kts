pluginManagement {
    repositories {
        mavenCentral()
        gradlePluginPortal()
        google {
            content {
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("androidx(\\..*)?")
                includeGroupByRegex("com\\.google\\.testing\\.platform(\\..*)?")
            }
        }
    }
    plugins {
        id("com.android.application") version "9.0.1"
        id("com.android.kotlin.multiplatform.library") version "9.0.1"
        id("org.jetbrains.kotlin.multiplatform") version "2.4.0"
        id("org.jetbrains.kotlin.jvm") version "2.4.0"
        id("org.jetbrains.kotlin.plugin.compose") version "2.4.0"
        id("org.jetbrains.kotlin.plugin.serialization") version "2.4.0"
        id("org.jetbrains.compose") version "1.10.3"
    }
}

dependencyResolutionManagement {
    repositories {
        mavenCentral()
        google {
            content {
                includeGroupByRegex("androidx(\\..*)?")
                includeGroupByRegex("com\\.android(\\..*)?")
                includeGroupByRegex("com\\.google\\.android(\\..*)?")
            }
        }
    }
}

rootProject.name = "pantryflow-client"
include(":shared", ":desktopApp")
if (!providers.gradleProperty("desktopOnly").isPresent) {
    include(":androidApp")
}
