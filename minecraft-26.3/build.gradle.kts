plugins {
    id("earth.terrarium.cloche") version "0.19.13"
    kotlin("jvm")
}

group = rootProject.group
version = providers.gradleProperty("mod_version").get() + "+26.3"
base.archivesName.set(providers.gradleProperty("archives_base_name"))

repositories {
    cloche.librariesMinecraft()
    mavenCentral()
    cloche {
        main()
        mavenFabric()
        mavenNeoforgedMeta()
        mavenNeoforged()
    }
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
}

kotlin {
    jvmToolchain(25)
    sourceSets.matching { it.name == "fabric" || it.name == "neoforge" }.configureEach {
        kotlin.srcDir("src/client/kotlin")
    }
    sourceSets.named("main") {
        kotlin.srcDir(rootProject.file("src/main/kotlin/nel/riposte/config"))
        kotlin.srcDir(rootProject.file("src/main/kotlin/nel/riposte/combat"))
    }
}

cloche {
    minecraftVersion = "26.3"

    metadata {
        modId = "riposte"
        name = "Riposte"
        description = "Timed parries, kick counters, and finishers for Minecraft combat."
        license = "BML-1.1"
        icon = "assets/riposte/icon.png"
        author("pokesmells")
        author("NelA470")
        dependencies {
            dependency {
                modId = "minecraft"
                version {
                    start = "26.3"
                    end = "26.4"
                    endExclusive = true
                }
            }
            dependency { modId = "fzzy_config"; version("0.7.7") }
            dependency { modId = "player_animation_library"; version("1.2.10") }
            dependency {
                modId = "trinkets_updated"
                version("4.2.1")
            }
        }
    }

    common {
        dependencies {
            implementation("maven.modrinth:trinkets-updated:lVR1OKgV")
            implementation("maven.modrinth:ha1mEyJS:caGZhbw9")
        }
    }

    fabric {
        includedClient { }
        mixins.from("src/client/resources/riposte.26.3.mixins.json")
        loaderVersion = "0.19.5"
        dependencies {
            fabricApi("0.168.0")
            implementation("maven.modrinth:fzzy-config:YkOumqzV")
            runtimeOnly("maven.modrinth:fabric-language-kotlin:SKW1BTL3")
        }
        metadata {
            entrypoint("main") { value = "nel.riposte.fabric.RiposteFabric" }
            entrypoint("client") { value = "nel.riposte.fabric.RiposteFabricClient" }
            dependencies {
                dependency { modId = "fabric-api" }
                dependency { modId = "fabric-language-kotlin" }
                dependency { modId = "java"; version("25") }
            }
        }
    }

    neoforge {
        mixins.from("src/client/resources/riposte.26.3.mixins.json")
        loaderVersion = "26.3.0.119"
        dependencies {
            implementation("maven.modrinth:fzzy-config:FS7j9uST")
            runtimeOnly("maven.modrinth:kotlin-lang-forge:JKJgsTXD")
        }
        metadata {
            modLoader = "klf"
            dependencies {
                dependency { modId = "neoforge"; version("26.3.0.119") }
            }
        }
    }
}

// Minecraft runs on Java 25. Kotlin 2.2.21 can emit up to Java 24 bytecode.
tasks.withType<org.jetbrains.kotlin.gradle.tasks.KotlinJvmCompile>().configureEach {
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_24)
    jvmTargetValidationMode.set(org.jetbrains.kotlin.gradle.dsl.jvm.JvmTargetValidationMode.IGNORE)
}

tasks.withType<Jar>().configureEach {
    from(rootProject.file("LICENSE"), rootProject.file("LICENSE.upstream"), rootProject.file("NOTICE.md"))
}

tasks.withType<ProcessResources>().matching {
    it.name == "processFabricResources" || it.name == "processNeoforgeResources"
}.configureEach {
    from(rootProject.file("src/main/resources")) {
        include("assets/riposte/icon.png", "assets/riposte/models/item/**", "assets/riposte/lang/**")
        include("assets/riposte/particles/**", "assets/riposte/textures/particle/**")
        include("assets/riposte/textures/gui/finisher_prompt.png", "assets/riposte/player_animations/**")
        include("assets/riposte/textures/gui/cooldown_parry*.png", "assets/riposte/sounds/**", "assets/riposte/sounds.json")
        include("assets/riposte/textures/item/**", "data/riposte/tags/item/**")
        include("data/trinkets/**", "data/riposte/finishers/**")
        exclude("data/trinkets/slots/riposte/**", "data/trinkets/slots/chest/charm.json")
    }
    from(rootProject.file("src/main/resources/assets/riposte/textures/gui/slot/parry.png")) {
        into("assets/riposte/textures/gui/sprites/container/slots")
    }
}


// Minecraft 26.3 ships with named bytecode and has no remapping artifacts.
tasks.register<Sync>("packageTargets") {
    from(tasks.named<Jar>("fabricJar").flatMap { it.archiveFile })
    from(tasks.named<Jar>("neoforgeJar").flatMap { it.archiveFile })
    into(layout.buildDirectory.dir("libs"))
}
