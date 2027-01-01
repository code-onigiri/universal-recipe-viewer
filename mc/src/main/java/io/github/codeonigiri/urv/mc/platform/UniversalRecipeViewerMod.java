package io.github.codeonigiri.urv.mc.platform;

//? if fabric {
import net.fabricmc.api.ModInitializer;

public final class UniversalRecipeViewerMod implements ModInitializer {
    @Override
    public void onInitialize() {
        PlatformNetwork.register();
    }
}
//?} elif forge {
/*import net.minecraftforge.fml.common.Mod;

@Mod("universal_recipe_viewer")
public final class UniversalRecipeViewerMod {
    public UniversalRecipeViewerMod() {
        PlatformNetwork.register();
    }
}
*///?} elif neoforge {
/*import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;

@Mod("universal_recipe_viewer")
public final class UniversalRecipeViewerMod {
    public UniversalRecipeViewerMod(IEventBus modBus) {
        PlatformNetwork.register(modBus);
    }
}
*///?}
