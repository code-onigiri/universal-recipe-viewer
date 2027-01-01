plugins {
    id("dev.architectury.loom")
}

val minecraftVersion = stonecutter.current.version
val loader = property("loom.platform").toString()
val loaderVersion = property("loader_version").toString()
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

repositories {
    mavenCentral()
    maven("https://maven.fabricmc.net/")
    maven("https://maven.minecraftforge.net/")
    maven("https://maven.neoforged.net/releases/")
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
}

tasks.jar {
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
