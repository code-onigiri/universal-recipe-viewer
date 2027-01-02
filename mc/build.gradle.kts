plugins {
    id("dev.architectury.loom")
}

val minecraftVersion = stonecutter.current.version
val loader = property("loom.platform").toString()
val loaderVersion = property("loader_version").toString()
val jeiVersion = property("jei_version").toString()
val withJeiRuntime = providers.gradleProperty("withJeiRuntime").map(String::toBoolean).orElse(false)
val emiVersion = property("emi_version").toString()
val withEmiRuntime = providers.gradleProperty("withEmiRuntime").map(String::toBoolean).orElse(false)
val reiVersion = property("rei_version").toString()
val withReiRuntime = providers.gradleProperty("withReiRuntime").map(String::toBoolean).orElse(false)
val bridgeMixins = listOf("universal_recipe_viewer.jei.mixins.json", "universal_recipe_viewer.emi.mixins.json",
    "universal_recipe_viewer.rei.mixins.json")
val javaRelease = if (minecraftVersion == "1.20.1") 17 else 21

stonecutter {
    consts(loader, "fabric", "forge", "neoforge")
}

if (!stonecutter.current.isActive) {
    val prepareSources = tasks.named("setupChiseledBuild")
    sourceSets.main {
        java.srcDir(files(layout.buildDirectory.dir("chiseledSrc/main/java")).builtBy(prepareSources))
        resources.srcDir(files(layout.buildDirectory.dir("chiseledSrc/main/resources")).builtBy(prepareSources))
    }
}

base {
    archivesName = "universal-recipe-viewer-${project.name}"
}

java {
    toolchain.languageVersion = JavaLanguageVersion.of(javaRelease)
}

tasks.withType<JavaCompile>().configureEach {
    options.release = javaRelease
}

sourceSets.test {
    java.setSrcDirs(listOf(rootProject.file("mc/src/test/java")))
}

tasks.test {
    useJUnitPlatform()
}

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.minecraftforge.net/")
    maven("https://maven.neoforged.net/releases/")
    exclusiveContent {
        forRepository { maven("https://maven.blamejared.com/") }
        filter { includeGroup("mezz.jei") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.terraformersmc.com/releases/") }
        filter { includeGroup("dev.emi") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.shedaniel.me/") }
        filter { includeGroup("me.shedaniel"); includeGroup("me.shedaniel.cloth") }
    }
    exclusiveContent {
        forRepository { maven("https://maven.architectury.dev/") }
        filter { includeGroup("dev.architectury") }
    }
}

if (loader == "forge") {
    loom.forge {
        mixinConfigs.addAll(bridgeMixins)
    }
}

val bundledLibraries by configurations.creating {
    isTransitive = false
}

configurations.implementation {
    extendsFrom(bundledLibraries)
}

dependencies {
    minecraft("com.mojang:minecraft:$minecraftVersion")
    mappings(loom.officialMojangMappings())
    when (loader) {
        "fabric" -> modImplementation("net.fabricmc:fabric-loader:$loaderVersion")
        "forge" -> add("forge", "net.minecraftforge:forge:$minecraftVersion-$loaderVersion")
        "neoforge" -> add("neoForge", "net.neoforged:neoforge:$loaderVersion")
        else -> error("Unsupported loader: $loader")
    }
    bundledLibraries(project(":core"))
    bundledLibraries(project(":api"))
    testImplementation(platform("org.junit:junit-bom:5.13.4"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
    val commonJeiApi = if (loader == "fabric") "common-api-intermediary" else "common-api"
    modCompileOnly("mezz.jei:jei-$minecraftVersion-$commonJeiApi:$jeiVersion")
    modCompileOnly("mezz.jei:jei-$minecraftVersion-$loader-api:$jeiVersion")
    val emi = "dev.emi:emi-$loader:$emiVersion"
    if (loader == "fabric") {
        modImplementation(fabricApi.module("fabric-networking-api-v1", property("fabric_api_version").toString()))
    }
    // The full artifact includes the API and the internal UI hooks.
    modCompileOnly(emi) { isTransitive = false }
    if (withEmiRuntime.get()) {
        modLocalRuntime(emi) { isTransitive = false }
    }
    if (withJeiRuntime.get()) {
        modLocalRuntime("mezz.jei:jei-$minecraftVersion-$loader:$jeiVersion") {
            isTransitive = false
        }
    }
    val rei = "me.shedaniel:RoughlyEnoughItems-$loader:$reiVersion"
    // The full artifact includes the API, loader annotation, and headless UI hooks.
    val architectury = "dev.architectury:architectury-$loader:${if (javaRelease == 17) "9.0.7" else "13.0.6"}"
    modCompileOnly(rei) { isTransitive = false }
    modCompileOnly(architectury) { isTransitive = false }
    val reiMath = "me.shedaniel.cloth:basic-math:0.6.1"
    compileOnly(reiMath) { isTransitive = false }
    if (withReiRuntime.get()) {
        runtimeOnly(reiMath) { isTransitive = false }
        modLocalRuntime(rei) { isTransitive = false }
        modLocalRuntime(architectury) { isTransitive = false }
        val clothVersion = if (javaRelease == 17) "11.0.99" else "15.0.130"
        modLocalRuntime("me.shedaniel.cloth:cloth-config-$loader:$clothVersion") { isTransitive = false }
    }
    if (loader == "fabric" && (withJeiRuntime.get() || withEmiRuntime.get() || withReiRuntime.get())) {
        modLocalRuntime("net.fabricmc.fabric-api:fabric-api:${property("fabric_api_version")}")
    }
}

tasks.jar {
    if (loader == "forge") {
        manifest.attributes("MixinConfigs" to bridgeMixins.joinToString(","))
    }
    dependsOn(bundledLibraries)
    from({ bundledLibraries.map { zipTree(it) } }) {
        include("io/github/codeonigiri/urv/**")
    }
}

val descriptors = mapOf(
    "fabric" to "fabric.mod.json",
    "forge" to "META-INF/mods.toml",
    "neoforge" to "META-INF/neoforge.mods.toml",
)

tasks.processResources {
    val metadata = mapOf(
        "modVersion" to project.version.toString(),
        "minecraftVersion" to minecraftVersion,
        "loaderVersion" to loaderVersion,
        "javaRelease" to javaRelease,
    )
    inputs.properties(metadata)
    exclude(descriptors.filterKeys { it != loader }.values)
    if (loader != "fabric") exclude("universal_recipe_viewer.mixins.json")
    filesMatching(descriptors.getValue(loader)) {
        expand(metadata)
    }
}
