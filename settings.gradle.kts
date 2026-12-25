pluginManagement {
    repositories {
        gradlePluginPortal()
        // The live-server tests' plugwright: MCCitiesNetwork's fork, whose bots speak 26.3.
        maven("https://maven.minecraftcitiesnetwork.com/snapshots") {
            content { includeGroupAndSubgroups("com.minecraftcitiesnetwork") }
        }
    }
}

rootProject.name = "exams-parent"

enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include("api", "core")
include("platform:paper-plugin")
