package io.github.codeonigiri.urv.mc.bridge.jei;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class UrvJeiPlugin implements IModPlugin {
    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.tryParse("universal_recipe_viewer:jei_bridge");
    }

    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        JeiBridgeState.setBridge(new JeiScreenBridge(runtime));
    }

    @Override
    public void onRuntimeUnavailable() {
        JeiBridgeState.setBridge(null);
    }
}
