# Universal Recipe Viewer

A Minecraft recipe viewer and a unified developer API. Universal Recipe Viewer
(URV) works on its own with vanilla recipes, and can also bring recipes and
ingredients from JEI, EMI, and REI into one viewer.

## Features

- Browse recipes and uses, save favorites, and jump back through recipe history.
- Search the item index by name, `@mod`, `#tag`, or `$tooltip`. Separate
  required terms with spaces, use `|` for alternatives, and prefix a term with
  `-` to exclude it.
- Use the **Tree** tab to plan a batch and pin the plan beside your inventory.
  The workspace also offers a **Flowchart** and a **Compare** view for pinned recipes.
- Transfer supported recipes with **+** (hold **Shift** to transfer as many as
  possible). With a compatible viewer bridge, drag items from the index or
  favorites onto supported ghost slots.

## Controls

Open your inventory or another container screen. These are the default
controls in the standard URV overlay:

| Control | Action |
| --- | --- |
| **R** while hovering an item, or left-click an item in the viewer | Show recipes that produce it |
| **U** while hovering an item, or right-click an item in the viewer | Show recipes that use it |
| **A** while hovering an item | Toggle its favorite |
| **Backspace** | Go back in recipe history |
| **Esc** | Close the recipe panel or cancel an active ghost drag; leave the search field if focused |
| **F8** | Switch between URV and the native viewer UI when a bridge is active |

URV shows on-demand crafting examples for leather dyeing, firework rockets,
tipped arrows, and shulker box coloring. Open a recipe from the item list to
browse examples, or inspect a stack in your inventory to look up its specific
color, rocket configuration, or potion. Arbitrary mixtures of leather dyes
aren't reverse-searched; exact leather colors are matched against single dyes
and two-dye mixes.

## Supported versions and bridges

Download the JAR for your Minecraft version and loader from
[GitHub Releases](https://github.com/code-onigiri/universal-recipe-viewer/releases).

| Stonecutter target | Minecraft | Loader | Java |
| --- | --- | --- | --- |
| `1.20.1-fabric` | 1.20.1 | Fabric | 17 |
| `1.20.1-forge` | 1.20.1 | Forge | 17 |
| `1.21.1-fabric` | 1.21.1 | Fabric | 21 |
| `1.21.1-neoforge` | 1.21.1 | NeoForge | 21 |

All four targets include optional bridges for **Just Enough Items (JEI)**,
**EMI**, and **Roughly Enough Items (REI)**. Install a compatible version of
the viewer you want to bridge; none is bundled or required. On Fabric, install
Fabric API alongside URV for its networking module. Custom plugin recipe
transfers require URV and the recipe plugin on both the client and the server.

Forge 1.12.2 (Java 8) is a separate build in `legacy/1.12.2/` with an optional
HEI/JEI bridge. CI uploads its JAR as `mod-jar-1.12.2`.

Forge 1.7.10 (Java 8) is a separate build in `legacy/1.7.10/` with an optional
NEI bridge. Press **F8** in a container to switch between URV and NEI.
CI uploads its JAR as `mod-jar-1.7.10`.

## Build from source

Run the Gradle wrapper with JDK 21, and install a JDK 17 that Gradle can detect
for the Minecraft 1.20.1 toolchain.

```sh
./gradlew build                          # Build and test all modules and targets
./gradlew :core:test :api:test            # Test the loader-independent modules
./gradlew :mc:buildAll                    # Build and test all Minecraft targets
./gradlew :mc:1.20.1-forge:build          # Build and test one Minecraft target
```

Use the remapped JAR from `mc/versions/<target>/build/libs/`. Each includes
`core` (the recipe model, indexes, planner, and viewer state) and `api` (the
loader-independent plugin API), both built for Java 8.

For a development client with JEI installed, run
`./gradlew :mc:1.21.1-fabric:runClient -PwithJeiRuntime=true`. Use
`-PwithEmiRuntime=true` or `-PwithReiRuntime=true` for the other bridges.

CI uploads the four remapped JARs as the `mod-jars` artifact. The release
workflow runs the same checks and attaches the JARs to a GitHub Release on a
`v*` tag. Running it manually from a branch builds the artifact without publishing.

## Developer API

Compile against URV's API and core classes (bundled in the matching URV mod
JAR); don't bundle them again in your mod. Implement `UniversalRecipePlugin`
to register categories and recipes once. URV displays these recipes directly
and exports them to installed JEI, EMI, and REI integrations.

```java
package example;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.CategoryRegistrar;
import io.github.codeonigiri.urv.api.declarative.LayoutBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.EntryKey;

public final class ExamplePlugin implements UniversalRecipePlugin {
    private static final String CATEGORY = "example:pressing";
    private static final EntryKey INPUT = EntryKey.item("minecraft:iron_ingot", 1);
    private static final EntryKey OUTPUT = EntryKey.item("minecraft:iron_nugget", 9);

    @Override
    public String getPluginId() {
        return "example";
    }

    @Override
    public void registerCategories(CategoryRegistrar registrar) {
        registrar.register(CategoryDefinition.builder(CATEGORY)
                .title("Pressing").icon(OUTPUT).size(100, 40).build());
    }

    @Override
    public void registerRecipes(RecipeRegistrar registrar) {
        registrar.register(RecipeBuilder.builder("example:press_iron", CATEGORY)
                .input(INPUT).output(OUTPUT)
                .layout(new LayoutBuilder(100, 40)
                        .slot(10, 10, Role.INPUT, INPUT)
                        .slot(65, 10, Role.OUTPUT, OUTPUT))
                .build());
    }
}
```

Register the plugin using one of these mechanisms:

- **Fabric:** Add `"universal_recipe_viewer": ["example.ExamplePlugin"]` to
  your mod's `fabric.mod.json` under `entrypoints`.
- **Forge / NeoForge:** During mod initialization, call
  `io.github.codeonigiri.urv.mc.exporter.UrvPluginManager.register(new ExamplePlugin())`.

The example describes a recipe for display; it does not add a crafting recipe
to Minecraft. To add support for transferring a plugin recipe, use
`registerTransfers(TransferRegistrar)` and give the recipe the corresponding
`RecipeBuilder.transferKey(...)`.

See the [design document](docs/recipe-viewer-wrapper-design.md) for project background.
