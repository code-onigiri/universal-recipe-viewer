package io.github.codeonigiri.urv.mc.platform;

//? if fabric {
import net.fabricmc.api.ModInitializer;

public final class UniversalRecipeViewerMod implements ModInitializer {
    @Override
    public void onInitialize() {
    }
}
//?} elif forge {
/*import net.minecraftforge.fml.common.Mod;

@Mod("universal_recipe_viewer")
public final class UniversalRecipeViewerMod {
}
*///?} elif neoforge {
/*import net.neoforged.fml.common.Mod;

@Mod("universal_recipe_viewer")
public final class UniversalRecipeViewerMod {
}
*///?}
