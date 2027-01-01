pluginManagement {
    repositories {
        maven("https://maven.kikugie.dev/releases/") {
            content { includeGroupByRegex("dev\\.kikugie(\\..*)?") }
        }
        maven("https://maven.architectury.dev/") {
            content { includeGroupByRegex("dev\\.architectury(\\..*)?") }
        }
        maven("https://maven.fabricmc.net/") {
            content { includeGroup("net.fabricmc") }
        }
        maven("https://maven.minecraftforge.net/") {
            content {
                includeGroupByRegex("net\\.minecraftforge(\\..*)?")
                includeGroup("de.oceanlabs.mcp")
            }
        }
        maven("https://maven.neoforged.net/releases/") {
            content { includeGroupByRegex("net\\.neoforged(\\..*)?") }
        }
        maven("https://libraries.minecraft.net/") {
            content { includeGroup("com.mojang") }
        }
        mavenCentral()
        gradlePluginPortal()
    }
    plugins {
        id("dev.architectury.loom") version "1.7.435"
    }
}

plugins {
    id("dev.kikugie.stonecutter") version "0.5.2"
}

rootProject.name = "universal-recipe-viewer"
include("core", "api", "mc")

stonecutter {
    kotlinController = true
    centralScript = "build.gradle.kts"
    create("mc") {
        vers("1.20.1-forge", "1.20.1")
        vers("1.20.1-fabric", "1.20.1")
        vers("1.21.1-neoforge", "1.21.1")
        vers("1.21.1-fabric", "1.21.1")
        vcsVersion = "1.21.1-fabric"
    }
}
