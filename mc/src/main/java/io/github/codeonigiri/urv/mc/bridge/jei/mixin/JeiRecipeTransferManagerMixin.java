package io.github.codeonigiri.urv.mc.bridge.jei.mixin;

import com.google.common.collect.ImmutableTable;
import io.github.codeonigiri.urv.mc.exporter.ExportedJeiCategory;
import io.github.codeonigiri.urv.mc.exporter.JeiPluginExporter;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import net.minecraft.world.inventory.AbstractContainerMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Pseudo
@Mixin(targets = "mezz.jei.library.recipes.RecipeTransferManager", remap = false)
abstract class JeiRecipeTransferManagerMixin {
    @Shadow @Final
    private ImmutableTable<Class<? extends AbstractContainerMenu>, RecipeType<?>, IRecipeTransferHandler<?, ?>>
            recipeTransferHandlers;

    @Inject(method = "getRecipeTransferHandler", at = @At("RETURN"), cancellable = true)
    private void urv$findExportedTransfer(AbstractContainerMenu menu, IRecipeCategory<?> category,
                                          CallbackInfoReturnable<Optional<IRecipeTransferHandler<?, ?>>> callback) {
        if (callback.getReturnValue().isPresent() || !(category instanceof ExportedJeiCategory)) return;
        var handler = recipeTransferHandlers.get(AbstractContainerMenu.class, category.getRecipeType());
        if (handler instanceof JeiPluginExporter.TransferHandler transfer && transfer.supports(menu)) {
            callback.setReturnValue(Optional.of(transfer));
        }
    }
}
