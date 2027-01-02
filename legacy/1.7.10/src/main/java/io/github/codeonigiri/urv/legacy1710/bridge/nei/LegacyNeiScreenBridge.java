package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import codechicken.nei.NEIClientConfig;
import codechicken.nei.api.IOverlayHandler;
import codechicken.nei.guihook.GuiContainerManager;
import codechicken.nei.recipe.GuiCraftingRecipe;
import codechicken.nei.recipe.GuiOverlayButton.ItemOverlayState;
import codechicken.nei.recipe.GuiRecipe;
import codechicken.nei.recipe.GuiUsageRecipe;
import codechicken.nei.recipe.IRecipeHandler;
import cpw.mods.fml.relauncher.ReflectionHelper;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyEntryKeys;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

final class LegacyNeiScreenBridge implements LegacyNeiBridgeState.NativeBridge {
    private static final Logger LOGGER = LogManager.getLogger(LegacyNeiScreenBridge.class);
    private static final String HIDDEN = "inventory.hidden";
    private final LegacyNeiRecipeSource source;
    private Boolean originalHidden;

    LegacyNeiScreenBridge(LegacyNeiRecipeSource source) {
        this.source = source;
    }

    static boolean isLoaded() {
        try {
            return NEIClientConfig.isLoaded();
        } catch (NoSuchMethodError classicNei) {
            return ReflectionHelper.getPrivateValue(NEIClientConfig.class, null, "configLoaded");
        }
    }

    @Override
    public boolean setOverlayEnabled(boolean enabled) {
        if (!NEIClientConfig.isEnabled()) return !enabled;
        boolean hidden = NEIClientConfig.getBooleanSetting(HIDDEN);
        if (originalHidden == null) originalHidden = hidden;
        if (hidden == enabled) NEIClientConfig.toggleBooleanSetting(HIDDEN);
        return NEIClientConfig.isHidden() != enabled;
    }

    @Override
    public void disconnect() {
        if (originalHidden != null && originalHidden != NEIClientConfig.getBooleanSetting(HIDDEN)) {
            NEIClientConfig.toggleBooleanSetting(HIDDEN);
        }
        originalHidden = null;
    }

    @Override
    public boolean isNativeScreen(GuiScreen screen) {
        return screen instanceof GuiRecipe;
    }

    @Override
    public EntryKey ingredientUnderMouse(GuiContainer screen, int mouseX, int mouseY) {
        if (screen != Minecraft.getMinecraft().currentScreen || NEIClientConfig.isHidden()) return null;
        try {
            return LegacyEntryKeys.fromItem(GuiContainerManager.getStackMouseOver(screen));
        } catch (RuntimeException | LinkageError error) {
            LOGGER.debug("Could not query hovered NEI ingredient", error);
            return null;
        }
    }

    @Override
    public boolean show(EntryKey entry, boolean uses) {
        ItemStack stack = LegacyEntryKeys.toItem(entry);
        if (stack == null) return false;
        try {
            return uses ? GuiUsageRecipe.openRecipeGui("item", stack) : GuiCraftingRecipe.openRecipeGui("item", stack);
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Could not open the NEI recipe viewer", error);
            return false;
        }
    }

    @Override
    public boolean transfer(GuiContainer screen, EntityPlayer player, RecipeRecord recipe, boolean maxTransfer,
                            boolean execute) {
        if (player == null || player.openContainer != screen.inventorySlots) return false;
        LegacyNeiRecipeSource.TransferRecipe target = source.transferRecipe(recipe.getTransferKey());
        if (target == null) return false;
        try {
            if (!target.handler.hasOverlay(screen, screen.inventorySlots, target.index)) return false;
            IOverlayHandler handler = target.handler.getOverlayHandler(screen, target.index);
            return transfer(handler, screen, target.handler, target.index, maxTransfer, execute);
        } catch (RuntimeException | LinkageError error) {
            LOGGER.debug("Could not transfer NEI recipe", error);
            return false;
        }
    }

    static boolean transfer(IOverlayHandler handler, GuiContainer screen, IRecipeHandler recipe, int index,
                            boolean maxTransfer, boolean execute) {
        try {
            if (handler == null || !handler.canFillCraftingGrid(screen, recipe, index)
                    || !handler.presenceOverlay(screen, recipe, index).stream().allMatch(ItemOverlayState::isPresent)) {
                return false;
            }
            return !execute || handler.transferRecipe(screen, recipe, index, maxTransfer ? Integer.MAX_VALUE : 1) > 0;
        } catch (NoSuchMethodError classicNei) {
            return false;
        }
    }
}
