pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        maven("https://maven.msrandom.net/repository/cloche/")
        maven("https://maven.neoforged.net/releases")
        maven("https://maven.muon.rip/releases")
        mavenCentral()
        gradlePluginPortal()
    }

    plugins {
        id("fabric-loom") version providers.gradleProperty("loom_version").get()
        id("net.neoforged.moddev") version "2.0.148"
        kotlin("jvm") version providers.gradleProperty("kotlin_version").get()
    }
}

rootProject.name = "riposte"
include("neoforge")
include("fabric-1.20.1")
include("minecraft-26.3")
