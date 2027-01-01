# Universal Recipe Viewer

A multi-version Minecraft recipe viewer wrapper and unified developer API for
JEI, EMI, and REI. This is the Step 1 skeleton: each target has a loader
entrypoint, but recipe collection, exports, and the viewer UI are not
implemented yet.

See the [design document](docs/recipe-viewer-wrapper-design.md) for the roadmap.

## Modules

- `core/`: loader-independent recipe model and service interfaces (Java 8).
- `api/`: loader-independent developer API (Java 8), built on `core`.
- `mc/`: shared Minecraft sources and Stonecutter targets. Each mod JAR
  includes `core` and `api` and has only its loader's mod descriptor.

| Minecraft | Loader | Java |
| --- | --- | --- |
| 1.20.1 | Forge | 17 |
| 1.20.1 | Fabric | 17 |
| 1.21.1 | NeoForge | 21 |
| 1.21.1 | Fabric | 21 |

## Build

Run Gradle with JDK 21 and install a JDK 17 that Gradle can detect for the
1.20.1 toolchain.

```sh
./gradlew :core:build :api:build
./gradlew :mc:buildAll
# Or build just one target:
./gradlew :mc:1.20.1-forge:build
```

The mod JARs are under `mc/versions/<target>/build/libs/`. To build and check
all modules in one command, run `./gradlew build`.
