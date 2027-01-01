package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.mc.platform.PlatformNetwork;
import io.github.codeonigiri.urv.mc.platform.RecipeTransferExecutor;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler.Result;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import net.minecraft.network.chat.Component;

import java.util.List;

public final class ReiPluginExporter {
    private List<ExportedRecipes.Category> categories = List.of();
    private List<ExportedReiCategory> views = List.of();

    public void registerCategories(CategoryRegistry registry) {
        categories = ExportedRecipes.categories(UrvPluginManager.getPluginData());
        views = categories.stream().map(ExportedReiCategory::new).toList();
        for (int i = 0; i < categories.size(); i++) {
            var view = views.get(i);
            registry.add(view);
            for (var catalyst : categories.get(i).catalysts()) {
                var workstation = ExportedReiDisplay.stack(catalyst);
                if (!workstation.isEmpty()) registry.addWorkstations(view.getCategoryIdentifier(), workstation);
            }
        }
    }

    public void registerDisplays(DisplayRegistry registry) {
        for (int i = 0; i < categories.size(); i++) {
            var id = views.get(i).getCategoryIdentifier();
            for (var recipe : categories.get(i).recipes()) registry.add(new ExportedReiDisplay(id, recipe));
        }
    }

    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        registry.register(context -> {
            if (!(context.getDisplay() instanceof ExportedReiDisplay display)) return Result.createNotApplicable();
            var recipe = display.recipe();
            boolean max = context.isStackedCrafting();
            var status = RecipeTransferExecutor.preview(context.getMenu(), context.getMinecraft().player, recipe, max);
            if (status == RecipeTransferExecutor.Status.UNSUPPORTED) return Result.createNotApplicable();
            if (!PlatformNetwork.canSendTransfer()) {
                return Result.createFailed(Component.literal("Recipe transfers are unavailable on this server"));
            }
            if (status != RecipeTransferExecutor.Status.READY) {
                return Result.createFailed(Component.literal("Missing ingredients or no room to clear the inputs"));
            }
            if (context.isActuallyCrafting() && !PlatformNetwork.sendTransfer(recipe.getCategoryId(), recipe.getRecipeId(), max)) {
                return Result.createFailed(Component.literal("Recipe transfer could not be sent"));
            }
            return Result.createSuccessful();
        });
    }
}
