plugins {
    id("fabric-loom")
    kotlin("jvm")
    id("dev.mixinmcp.decompile") version "1.5.0"
}

group = rootProject.group
base.archivesName.set(providers.gradleProperty("archives_base_name"))
val minecraftVersion = "1.20.1"
version = providers.gradleProperty("mod_version").get() + "+$minecraftVersion-fabric"

repositories {
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") }
        filter { includeGroup("maven.modrinth") }
    }
    mavenCentral()
    maven("https://maven.fzzyhmstrs.me/")
    maven("https://maven.fabricmc.net/")
    maven("https://maven.terraformersmc.com/releases/")
    maven("https://maven.ladysnake.org/releases")
    maven("https://maven.kosmx.dev/")
}

loom {
    splitEnvironmentSourceSets()
    mods.create("riposte") {
        sourceSet(sourceSets.main.get())
        sourceSet(sourceSets.named("client").get())
    }
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    mappings("net.fabricmc:yarn:1.20.1+build.10:v2")
    modImplementation("net.fabricmc:fabric-loader:0.19.3")
    modImplementation("net.fabricmc.fabric-api:fabric-api:0.92.9+1.20.1")
    modImplementation("net.fabricmc:fabric-language-kotlin:1.13.7+kotlin.2.2.21")
    modImplementation("me.fzzyhmstrs:fzzy_config:0.7.6+1.20.1")
    modImplementation("dev.emi:trinkets:3.7.2")
    modImplementation("dev.kosmx.player-anim:player-animation-lib-fabric:1.0.2-rc1+1.20")
    modCompileOnly("com.terraformersmc:modmenu:7.2.2")
    modLocalRuntime("com.terraformersmc:modmenu:7.2.2")
    modCompileOnly("maven.modrinth:better-combat:1.9.0+1.20.1-fabric")
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(17))
    withSourcesJar()
}
kotlin.jvmToolchain(17)

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("fabric.mod.json") { expand("version" to project.version) }
}

tasks.jar {
    from(rootProject.file("LICENSE"), rootProject.file("LICENSE.upstream"), rootProject.file("NOTICE.md"))
}
