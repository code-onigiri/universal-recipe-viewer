package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import codechicken.nei.api.IOverlayHandler;
import codechicken.nei.recipe.GuiOverlayButton.ItemOverlayState;
import codechicken.nei.recipe.IRecipeHandler;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyNeiScreenBridgeTest {
    @Test
    void missingIngredientsPreventAnyTransferAttempt() {
        FakeOverlay handler = new FakeOverlay();

        assertFalse(LegacyNeiScreenBridge.transfer(handler, null, null, 0, false, false));
        assertFalse(LegacyNeiScreenBridge.transfer(handler, null, null, 0, false, true));
        assertEquals(0, handler.requested);
    }

    @Test
    void reportsSuccessOnlyWhenNeiTransfersARecipe() {
        FakeOverlay handler = new FakeOverlay();
        handler.ingredientsPresent = true;

        assertFalse(LegacyNeiScreenBridge.transfer(null, null, null, 0, false, false));
        assertTrue(LegacyNeiScreenBridge.transfer(handler, null, null, 0, false, false));
        assertEquals(0, handler.requested);
        assertFalse(LegacyNeiScreenBridge.transfer(handler, null, null, 0, false, true));
        assertEquals(1, handler.requested);

        handler.transferred = 2;
        assertTrue(LegacyNeiScreenBridge.transfer(handler, null, null, 0, true, true));
        assertEquals(Integer.MAX_VALUE, handler.requested);
    }

    private static final class FakeOverlay implements IOverlayHandler {
        boolean ingredientsPresent;
        int requested;
        int transferred;

        @Override
        public List<ItemOverlayState> presenceOverlay(GuiContainer screen, IRecipeHandler recipe, int index) {
            return Collections.singletonList(new ItemOverlayState(null, ingredientsPresent));
        }

        @Override
        public void overlayRecipe(GuiContainer screen, IRecipeHandler recipe, int index, boolean maxTransfer) {
            fail("The legacy void API does not report transfer success");
        }

        @Override
        public int transferRecipe(GuiContainer screen, IRecipeHandler recipe, int index, int count) {
            requested = count;
            return transferred;
        }
    }
}
