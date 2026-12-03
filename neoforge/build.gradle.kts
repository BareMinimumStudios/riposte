plugins {
    kotlin("jvm")
    id("net.neoforged.moddev")
}

group = rootProject.group
version = providers.gradleProperty("mod_version").get() + "+" +
    providers.gradleProperty("minecraft_version").get() + "-neoforge"
base.archivesName.set(providers.gradleProperty("archives_base_name"))

kotlin {
    jvmToolchain(21)
    sourceSets.named("main") {
        kotlin.srcDir(rootProject.file("src/main/kotlin/nel/riposte/config"))
        kotlin.srcDir(rootProject.file("src/main/kotlin/nel/riposte/combat"))
        kotlin.srcDir(rootProject.file("src/main/kotlin/nel/riposte/finisher"))
    }
}

repositories {
    mavenCentral()
    maven("https://repo.redlance.org/public") { content { includeGroup("com.zigythebird") } }
    maven("https://api.modrinth.com/maven") {
        content { includeGroup("maven.modrinth") }
    }
    maven("https://maven.theillusivec4.top/") {
        content { includeGroup("top.theillusivec4.curios") }
    }
    maven("https://thedarkcolour.github.io/KotlinForForge/")
}

neoForge {
    version = "21.1.266"
    runs {
        create("client") { client() }
        create("server") {
            server()
            programArgument("--nogui")
        }
    }
    mods.create("riposte") { sourceSet(sourceSets.main.get()) }
}

dependencies {
    implementation("thedarkcolour:kotlinforforge-neoforge:5.11.0")
    implementation("maven.modrinth:fzzy-config:0.7.7+fix1+1.21+neoforge")
    implementation("maven.modrinth:ha1mEyJS:yjxtkvnD")
    compileOnly("com.zigythebird:mochafloats:4.1.0") { isTransitive = false }
    val curios = "top.theillusivec4.curios:curios-neoforge:9.6.1+1.21.1"
    compileOnly("$curios:api")
    runtimeOnly(curios)
    if (providers.gradleProperty("testWithBetterCombat").isPresent) {
        runtimeOnly("maven.modrinth:5sy6g3kz:VhIOvcXP")
        runtimeOnly("maven.modrinth:gedNE4y2:HJZB6bmA")
        runtimeOnly("maven.modrinth:9s6osm5g:15.0.140+neoforge")
    }
}

tasks.processResources {
    inputs.property("version", project.version)
    filesMatching("META-INF/neoforge.mods.toml") { expand("version" to project.version) }
    from(rootProject.file("src/main/resources")) {
        include("assets/riposte/icon.png", "assets/riposte/lang/**", "assets/riposte/models/item/**")
        include("riposte.pal.mixins.json", "assets/riposte/player_animations/**", "data/riposte/finishers/**")
        include("assets/riposte/shaders/**", "assets/minecraft/shaders/program/lethal_outline.*")
        include("assets/riposte/particles/**", "assets/riposte/textures/particle/**")
        include("assets/riposte/textures/gui/**", "assets/riposte/sounds/**", "assets/riposte/sounds.json")
        include("assets/riposte/textures/item/**", "data/riposte/recipe/**", "data/riposte/tags/item/**")
    }
}

tasks.jar {
    from(rootProject.file("LICENSE"), rootProject.file("LICENSE.upstream"), rootProject.file("NOTICE.md"))
}
