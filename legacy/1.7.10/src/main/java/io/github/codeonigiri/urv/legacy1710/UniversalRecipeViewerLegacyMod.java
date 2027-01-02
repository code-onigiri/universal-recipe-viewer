package io.github.codeonigiri.urv.legacy1710;

import io.github.codeonigiri.urv.legacy1710.ui.LegacyClientEvents;
import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;

@Mod(
        modid = UniversalRecipeViewerLegacyMod.MOD_ID,
        name = "Universal Recipe Viewer",
        acceptedMinecraftVersions = "[1.7.10]",
        dependencies = "after:NotEnoughItems",
        acceptableRemoteVersions = "*",
        useMetadata = true
)
public final class UniversalRecipeViewerLegacyMod {
    public static final String MOD_ID = "universal_recipe_viewer";

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        if (event.getSide().isClient()) Client.initialize();
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        if (event.getSide().isClient()) Client.postInitialize();
    }

    private static final class Client {
        private static void initialize() { LegacyClientEvents.initialize(); }
        private static void postInitialize() { LegacyClientEvents.postInitialize(); }
    }
}
