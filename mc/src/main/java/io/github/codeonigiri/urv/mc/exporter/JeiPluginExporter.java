package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.mc.platform.PlatformNetwork;
import io.github.codeonigiri.urv.mc.platform.RecipeTransferExecutor;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.transfer.IRecipeTransferError;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandlerHelper;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.IRecipeTransferRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

public final class JeiPluginExporter {
    private List<ExportedJeiCategory> views = List.of();
    private List<ExportedRecipes.Category> categories = List.of();

    public void registerCategories(IRecipeCategoryRegistration registry) {
        categories = ExportedRecipes.categories(UrvPluginManager.getPluginData());
        views = categories.stream().map(category -> new ExportedJeiCategory(category, registry.getJeiHelpers())).toList();
        for (var category : views) registry.addRecipeCategories(category);
    }

    public void registerRecipes(IRecipeRegistration registry) {
        for (int i = 0; i < categories.size(); i++) {
            var recipes = categories.get(i).recipes().stream().map(ExportedJeiRecipe::new).toList();
            if (!recipes.isEmpty()) registry.addRecipes(views.get(i).getRecipeType(), recipes);
        }
    }

    public void registerRecipeCatalysts(IRecipeCatalystRegistration registry) {
        for (int i = 0; i < categories.size(); i++) {
            var stacks = categories.get(i).catalysts().stream().map(ExportedRecipes::item)
                    .filter(stack -> !stack.isEmpty()).toList();
            if (!stacks.isEmpty()) registry.addRecipeCatalysts(views.get(i).getRecipeType(), VanillaTypes.ITEM_STACK, stacks);
        }
    }

    public void registerRecipeTransferHandlers(IRecipeTransferRegistration registry) {
        var transfers = UrvPluginManager.getPluginData().getTransfers();
        for (int i = 0; i < categories.size(); i++) {
            var type = views.get(i).getRecipeType();
            String category = categories.get(i).definition().getId();
            var registered = new HashSet<MenuType<?>>();
            for (var definition : transfers) {
                if (!RecipeTransferExecutor.sameCategory(category, definition.getCategoryId())) continue;
                var menu = RecipeTransferExecutor.resolveMenuType(definition);
                if (menu != null) registered.add(menu);
            }
            if (!registered.isEmpty()) {
                registry.addRecipeTransferHandler(new TransferHandler(Set.copyOf(registered), type,
                        registry.getTransferHelper()), type);
            }
        }
    }

    public record TransferHandler(Set<MenuType<?>> menus, RecipeType<ExportedJeiRecipe> recipeType,
                                  IRecipeTransferHandlerHelper helper)
            implements IRecipeTransferHandler<AbstractContainerMenu, ExportedJeiRecipe> {
        @Override public Class<AbstractContainerMenu> getContainerClass() { return AbstractContainerMenu.class; }
        @Override public RecipeType<ExportedJeiRecipe> getRecipeType() { return recipeType; }
        @Override public Optional<MenuType<AbstractContainerMenu>> getMenuType() { return Optional.empty(); }

        public boolean supports(AbstractContainerMenu menu) {
            var type = RecipeTransferExecutor.menuType(menu);
            return type != null && menus.contains(type);
        }

        @Override
        public IRecipeTransferError transferRecipe(AbstractContainerMenu menu, ExportedJeiRecipe recipe,
                                                   IRecipeSlotsView slots, Player player, boolean max, boolean doTransfer) {
            if (!supports(menu)) return helper.createInternalError();
            var record = recipe.recipe();
            var status = RecipeTransferExecutor.preview(menu, player, record, max);
            if (status == RecipeTransferExecutor.Status.UNSUPPORTED) return helper.createInternalError();
            if (!PlatformNetwork.canSendTransfer()) {
                return helper.createUserErrorWithTooltip(Component.literal("Recipe transfers are unavailable on this server"));
            }
            if (status != RecipeTransferExecutor.Status.READY) {
                return helper.createUserErrorWithTooltip(Component.literal("Missing ingredients or no room to clear the inputs"));
            }
            return !doTransfer || PlatformNetwork.sendTransfer(record.getCategoryId(), record.getRecipeId(), max)
                    ? null : helper.createInternalError();
        }
    }
}
