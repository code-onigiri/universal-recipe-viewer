package io.github.codeonigiri.urv.legacy1122.bridge.jei;

import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JEIPlugin;

@JEIPlugin
public final class UrvLegacyJeiPlugin implements IModPlugin {
    @Override
    public void onRuntimeAvailable(IJeiRuntime runtime) {
        LegacyJeiRecipeSource source = new LegacyJeiRecipeSource(runtime.getRecipeRegistry());
        LegacyJeiBridgeState.attach(source, new LegacyJeiScreenBridge(runtime, source));
    }
}
