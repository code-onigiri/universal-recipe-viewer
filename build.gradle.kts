plugins {
    base
}

allprojects {
    group = "io.github.codeonigiri"
    version = "0.1.0-SNAPSHOT"
}

tasks.named<Wrapper>("wrapper") {
    gradleVersion = "8.8"
    distributionSha256Sum = "a4b4158601f8636cdeeab09bd76afb640030bb5b144aafe261a5e8af027dc612"
}

tasks.named("check") {
    dependsOn(":core:check", ":api:check", ":mc:checkAll")
}

tasks.named("assemble") {
    dependsOn(":core:assemble", ":api:assemble", ":mc:assembleAll")
}
