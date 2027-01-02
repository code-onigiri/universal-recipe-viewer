package io.github.codeonigiri.urv.legacy1122.bridge.jei;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyEntryKeys;
import io.github.codeonigiri.urv.spi.GuiRect;
import mezz.jei.api.IJeiRuntime;
import mezz.jei.api.IRecipeRegistry;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.item.ItemStack;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.awt.Rectangle;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

public final class LegacyJeiScreenBridge implements LegacyJeiBridgeState.NativeBridge {
    private static final Logger LOGGER = LogManager.getLogger(LegacyJeiScreenBridge.class);
    private final IJeiRuntime runtime;
    private final LegacyJeiRecipeSource source;
    private Method overlayEnabled;
    private Method toggleOverlay;
    private Object guiHelper;
    private Method getAreas;
    private Method pluginIngredient;
    private Method ingredientValue;

    LegacyJeiScreenBridge(IJeiRuntime runtime, LegacyJeiRecipeSource source) {
        this.runtime = runtime;
        this.source = source;
        // The 1.12 API has no overlay visibility or registered GUI-handler access.
        try {
            Class<?> config = Class.forName("mezz.jei.config.Config");
            overlayEnabled = config.getMethod("isOverlayEnabled");
            toggleOverlay = config.getMethod("toggleOverlayEnabled");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LOGGER.debug("JEI/HEI overlay control is unavailable", error);
        }
        try {
            Object overlay = runtime.getIngredientListOverlay();
            Field helper = overlay.getClass().getDeclaredField("guiScreenHelper");
            helper.setAccessible(true);
            guiHelper = helper.get(overlay);
            Method areas = guiHelper.getClass().getDeclaredMethod("getPluginsExclusionAreas");
            areas.setAccessible(true);
            getAreas = areas;
            try {
                pluginIngredient = guiHelper.getClass().getMethod("getPluginsIngredientUnderMouse",
                        GuiScreen.class, int.class, int.class);
            } catch (NoSuchMethodException hei) {
                pluginIngredient = guiHelper.getClass().getMethod("getPluginsIngredientUnderMouse",
                        GuiContainer.class, int.class, int.class);
            }
            ingredientValue = pluginIngredient.getReturnType().getMethod("getValue");
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LOGGER.debug("JEI/HEI GUI handler lookup is unavailable", error);
        }
    }

    @Override
    public boolean setOverlayEnabled(boolean enabled) {
        if (overlayEnabled == null || toggleOverlay == null) return false;
        try {
            if ((Boolean) overlayEnabled.invoke(null) == enabled) return true;
            toggleOverlay.invoke(null);
            boolean done = (Boolean) overlayEnabled.invoke(null) == enabled;
            if (!done) toggleOverlay.invoke(null);
            return done;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LOGGER.warn("Could not change JEI/HEI overlay visibility", error);
            toggleOverlay = null;
            return false;
        }
    }

    @Override
    public List<GuiRect> getExclusionZones(Object screen) {
        if (!(screen instanceof GuiContainer) || screen != Minecraft.getMinecraft().currentScreen
                || getAreas == null) return Collections.emptyList();
        try {
            List<GuiRect> zones = new ArrayList<>();
            for (Object area : (Collection<?>) getAreas.invoke(guiHelper)) {
                if (area instanceof Rectangle) {
                    Rectangle rect = (Rectangle) area;
                    zones.add(new GuiRect(rect.x, rect.y, rect.width, rect.height));
                }
            }
            return zones;
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LOGGER.debug("Could not query JEI/HEI exclusion areas", error);
            return Collections.emptyList();
        }
    }

    @Override
    public EntryKey ingredientUnderMouse(GuiContainer screen, int mouseX, int mouseY) {
        if (screen != Minecraft.getMinecraft().currentScreen) return null;
        try {
            EntryKey key = LegacyEntryKeys.fromIngredient(runtime.getIngredientListOverlay().getIngredientUnderMouse());
            if (key != null) return key;
            key = LegacyEntryKeys.fromIngredient(runtime.getBookmarkOverlay().getIngredientUnderMouse());
            if (key != null) return key;
            if (ingredientValue != null) {
                Object clicked = pluginIngredient.invoke(guiHelper, screen, mouseX, mouseY);
                if (clicked != null) return LegacyEntryKeys.fromIngredient(ingredientValue.invoke(clicked));
            }
        } catch (ReflectiveOperationException | LinkageError | RuntimeException error) {
            LOGGER.debug("Could not query hovered JEI/HEI ingredient", error);
        }
        return null;
    }

    @Override
    public boolean show(EntryKey entry, boolean uses) {
        try {
            Object value = LegacyEntryKeys.toFluid(entry);
            if (value == null) {
                ItemStack stack = LegacyEntryKeys.toItem(entry);
                if (stack.isEmpty()) return false;
                value = stack;
            }
            IFocus<?> focus = runtime.getRecipeRegistry().createFocus(uses ? IFocus.Mode.INPUT : IFocus.Mode.OUTPUT,
                    value);
            runtime.getRecipesGui().show(focus);
            return true;
        } catch (RuntimeException | LinkageError error) {
            LOGGER.warn("Could not open the JEI/HEI recipe viewer", error);
            return false;
        }
    }

    @Override
    public boolean transfer(GuiContainer screen, EntityPlayer player, RecipeRecord recipe,
                            boolean maxTransfer, boolean execute) {
        Container container = screen.inventorySlots;
        if (player == null || player.openContainer != container) return false;
        LegacyJeiRecipeSource.TransferRecipe<?> target = source.transferRecipe(recipe.getTransferKey());
        if (target == null) return false;
        try {
            IRecipeRegistry registry = runtime.getRecipeRegistry();
            IRecipeTransferHandler<?> handler = registry.getRecipeTransferHandler(container, target.category);
            if (handler == null) return false;
            IRecipeLayoutDrawable layout = target.layout(registry, recipe.getOutputs());
            return layout != null && transfer(handler, container, player, layout, maxTransfer, execute);
        } catch (Throwable error) {
            LOGGER.warn("Could not transfer JEI/HEI recipe", error);
            return false;
        }
    }

    private static <C extends Container> boolean transfer(IRecipeTransferHandler<C> handler, Container container,
                                                           EntityPlayer player, IRecipeLayoutDrawable layout,
                                                           boolean maxTransfer, boolean execute) {
        Class<C> type = handler.getContainerClass();
        return type.isInstance(container)
                && handler.transferRecipe(type.cast(container), layout, player, maxTransfer, execute) == null;
    }
}
