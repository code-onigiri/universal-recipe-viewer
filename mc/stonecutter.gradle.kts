plugins {
    id("dev.kikugie.stonecutter")
}

stonecutter active "1.21.1-fabric" /* [SC] DO NOT EDIT */

tasks.register("buildAll") {
    group = "build"
    description = "Build all Stonecutter Minecraft targets."
    dependsOn(stonecutter.versions.map { ":mc:${it.project}:build" })
}

tasks.register("checkAll") {
    dependsOn(stonecutter.versions.map { ":mc:${it.project}:check" })
}

tasks.register("assembleAll") {
    dependsOn(stonecutter.versions.map { ":mc:${it.project}:assemble" })
}
