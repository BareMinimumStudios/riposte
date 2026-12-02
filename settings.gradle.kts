pluginManagement {
    repositories {
        maven("https://maven.fabricmc.net/")
        maven("https://maven.muon.rip/releases")
        mavenCentral()
        gradlePluginPortal()
    }

    plugins {
        id("fabric-loom") version providers.gradleProperty("loom_version").get()
        kotlin("jvm") version providers.gradleProperty("kotlin_version").get()
    }
}

rootProject.name = "riposte"
