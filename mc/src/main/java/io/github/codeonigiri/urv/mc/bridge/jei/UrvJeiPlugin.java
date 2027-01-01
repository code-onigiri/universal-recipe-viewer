package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.mc.exporter.JeiPluginExporter;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

@JeiPlugin
public final class UrvJeiPlugin implements IModPlugin {
    private final JeiPluginExporter exporter = new JeiPluginExporter();

    @Override
    public ResourceLocation getPluginUid() {
        return ResourceLocation.tryParse("universal_recipe_viewer:jei_bridge");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        exporter.registerCategories(registration);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        exporter.registerRecipes(registration);
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        exporter.registerRecipeCatalysts(registration);
    }

    @Override
    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registration) {
        exporter.registerRecipeTransferHandlers(registration);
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
