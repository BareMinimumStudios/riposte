plugins {
    idea
    id("fabric-loom")
    kotlin("jvm")
    id("dev.mixinmcp.decompile") version "1.5.0"
    id("maven-publish")
}

fun versionProperty(name: String): String = providers.gradleProperty(name).get()

version = versionProperty("mod_version") + "+" + versionProperty("minecraft_version") + "-fabric"
group = versionProperty("maven_group")

base.archivesName.set(versionProperty("archives_base_name"))

repositories {
    exclusiveContent {
        forRepository { maven("https://api.modrinth.com/maven") }
        filter { includeGroup("maven.modrinth") }
    }
    mavenCentral()
    maven("https://repo.redlance.org/public") {
        content {
            includeGroup("com.zigythebird.playeranim")
            includeGroup("com.zigythebird")
        }
    }
    maven("https://maven.fzzyhmstrs.me/")
    maven("https://maven.fabricmc.net/")
    maven("https://maven.terraformersmc.com/releases/")
    maven("https://maven.ladysnake.org/releases")
}

loom {
    splitEnvironmentSourceSets()
    mods {
        create("riposte") {
            sourceSet(sourceSets.main.get())
            sourceSet(sourceSets.named("client").get())
        }
    }
}

dependencies {
    minecraft("com.mojang:minecraft:" + versionProperty("minecraft_version"))
    mappings("net.fabricmc:yarn:" + versionProperty("yarn_mappings") + ":v2")
    modImplementation("net.fabricmc:fabric-loader:" + versionProperty("loader_version"))
    modImplementation("net.fabricmc.fabric-api:fabric-api:" + versionProperty("fabric_api_version"))
    modImplementation("net.fabricmc:fabric-language-kotlin:" + versionProperty("fabric_kotlin_version"))
    modImplementation("me.fzzyhmstrs:fzzy_config:" + versionProperty("fzzy_config_version"))
    modImplementation("dev.emi:trinkets:" + versionProperty("trinkets_version"))
    modLocalRuntime("com.terraformersmc:modmenu:" + versionProperty("modmenu_version"))
    modImplementation("com.zigythebird.playeranim:PlayerAnimationLibFabric:1.1.6+mc.1.21.1")

    modCompileOnly("maven.modrinth:first-person-model:" + versionProperty("first_person_model_version"))
    if (providers.gradleProperty("testWithBetterCombat").isPresent) {
        modLocalRuntime("maven.modrinth:5sy6g3kz:JJQpBecL")
        modLocalRuntime("maven.modrinth:gedNE4y2:CkedfDp3")
        modLocalRuntime("maven.modrinth:9s6osm5g:15.0.140+fabric")
    }
    if (providers.gradleProperty("testWithFirstPersonModel").isPresent) {
        modLocalRuntime("maven.modrinth:first-person-model:" + versionProperty("first_person_model_version"))
    }
    modLocalRuntime("maven.modrinth:entitytexturefeatures:" + versionProperty("etf_version"))
    modLocalRuntime("maven.modrinth:entity-model-features:" + versionProperty("emf_version"))
}

tasks.processResources {
    val metadata = mapOf("version" to project.version.toString())
    inputs.properties(metadata)
    filesMatching("fabric.mod.json") { expand(metadata) }
}

java {
    toolchain.languageVersion.set(JavaLanguageVersion.of(21))
    withSourcesJar()
}

kotlin.jvmToolchain(21)

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
    options.encoding = "UTF-8"
}

tasks.jar {
    from("LICENSE", "LICENSE.upstream", "NOTICE.md")
}

publishing {
    publications {
        create<MavenPublication>("mavenJava") { from(components["java"]) }
    }
}


tasks.register("buildAllReleases") {
    group = "build"
    description = "Builds the release artifacts for all supported Minecraft versions and loaders."
    dependsOn(":build", ":neoforge:build", ":fabric-1.20.1:build", ":minecraft-26.3:packageTargets")
}
