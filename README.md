# Universal Recipe Viewer

A multi-version Minecraft recipe viewer wrapper and unified developer API for
JEI, EMI, and REI. Step 2 adds the initial EMI-style viewer and vanilla recipe
collection. JEI/EMI/REI bridges and recipe exports are planned for later steps.

See the [design document](docs/recipe-viewer-wrapper-design.md) for the roadmap.

## Use the viewer

Open your inventory or another container screen. The right panel lists items;
search by name, `@mod`, `#tag`, or `$tooltip`. Separate required terms with
spaces, use `|` for alternatives, and prefix a term with `-` to exclude it.

Left-click an item or hover and press **R** for recipes. Right-click or press
**U** for uses, press **A** to toggle a favorite, and use **Backspace** to go
back in recipe history. Open the **Tree** tab to adjust the batch size and pin
the plan beside your inventory.

URV shows on-demand crafting examples for leather dyeing, firework rockets,
tipped arrows, and shulker box coloring. Open a recipe from the item list to
browse examples, or inspect a stack in your inventory to look up its specific
color, rocket configuration, or potion. Arbitrary mixtures of leather dyes
aren't reverse-searched; exact leather colors are matched against single dyes
and two-dye mixes.

When JEI is installed, its recipes and ingredients appear in the viewer.
Press **F8** on a container screen to switch between URV and native JEI.
Use **+** to transfer a supported recipe (**Shift** for as many as possible),
or drag an ingredient from the index or favorites onto a highlighted ghost slot.

On Fabric, install Fabric API alongside URV for its networking module. Plugin
recipe transfers require URV and the recipe plugin on both client and server.

## Modules

- `core/`: loader-independent recipe model, indexes, crafting planner, and viewer state (Java 8).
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

JEI is optional and is not bundled in the mod JARs. For a development client
with JEI installed, run `./gradlew :mc:1.21.1-fabric:runClient -PwithJeiRuntime=true`.
