package io.github.codeonigiri.urv.mc.exporter;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiPlayerInventory;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.recipe.handler.EmiRecipeHandler;
import io.github.codeonigiri.urv.api.declarative.TransferDefinition;
import io.github.codeonigiri.urv.mc.platform.PlatformNetwork;
import io.github.codeonigiri.urv.mc.platform.RecipeTransferExecutor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

public final class EmiPluginExporter {
    public void register(EmiRegistry registry) {
        var data = UrvPluginManager.getPluginData();
        for (var category : ExportedRecipes.categories(data)) {
            var icon = ExportedEmiRecipe.stack(category.definition().getIcon());
            var view = new EmiRecipeCategory(category.id(), icon) {
                @Override
                public Component getName() {
                    return Component.literal(category.definition().getTitle());
                }
            };
            registry.addCategory(view);
            for (var catalyst : category.catalysts()) {
                var workstation = ExportedEmiRecipe.stack(catalyst);
                if (!workstation.isEmpty()) registry.addWorkstation(view, workstation);
            }
            for (var recipe : category.recipes()) registry.addRecipe(new ExportedEmiRecipe(view, recipe));
        }
        var byMenu = new LinkedHashMap<MenuType<?>, List<TransferDefinition>>();
        for (var definition : data.getTransfers()) {
            var menu = RecipeTransferExecutor.resolveMenuType(definition);
            if (menu != null) byMenu.computeIfAbsent(menu, ignored -> new ArrayList<>()).add(definition);
        }
        byMenu.forEach((menu, definitions) -> addHandler(registry, menu, List.copyOf(definitions)));
    }

    private static <T extends AbstractContainerMenu> void addHandler(EmiRegistry registry, MenuType<T> menu,
                                                                       List<TransferDefinition> definitions) {
        registry.addRecipeHandler(menu, new EmiRecipeHandler<T>() {
            @Override
            public EmiPlayerInventory getInventory(AbstractContainerScreen<T> screen) {
                return new EmiPlayerInventory(Minecraft.getInstance().player);
            }

            @Override
            public boolean supportsRecipe(EmiRecipe recipe) {
                return recipe instanceof ExportedEmiRecipe exported && exported.recipe().getRecipeId() != null
                        && definitions.stream().anyMatch(definition -> RecipeTransferExecutor.sameCategory(
                                definition.getCategoryId(), exported.recipe().getCategoryId()));
            }

            @Override
            public boolean canCraft(EmiRecipe recipe, EmiCraftContext<T> context) {
                return supportsRecipe(recipe) && PlatformNetwork.canSendTransfer()
                        && RecipeTransferExecutor.preview(context.getScreenHandler(), Minecraft.getInstance().player,
                        ((ExportedEmiRecipe) recipe).recipe(), max(context)) == RecipeTransferExecutor.Status.READY;
            }

            @Override
            public boolean craft(EmiRecipe recipe, EmiCraftContext<T> context) {
                if (!canCraft(recipe, context)) return false;
                var record = ((ExportedEmiRecipe) recipe).recipe();
                return PlatformNetwork.sendTransfer(record.getCategoryId(), record.getRecipeId(), max(context));
            }

            private boolean max(EmiCraftContext<T> context) {
                return context.getAmount() > 1 || Screen.hasShiftDown();
            }
        });
    }
}
