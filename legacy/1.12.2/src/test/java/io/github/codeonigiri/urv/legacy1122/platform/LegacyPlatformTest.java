package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerStateStorage;
import io.github.codeonigiri.urv.state.WorldScopeKey;
import net.minecraft.init.Blocks;
import net.minecraft.init.Bootstrap;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.item.crafting.Ingredient;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.NonNullList;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyPlatformTest {
    @BeforeAll
    static void bootstrap() {
        Bootstrap.register();
    }

    @Test
    void roundTripsItemMetadataAndRecursivelyCanonicalizesCompoundTags() throws Exception {
        NBTTagCompound tag = JsonToNBT.getTagFromJson("{z:1b,a:[{second:2,first:1}],\"quote\\\"\":\"hello\\\\world\"}");
        NBTTagCompound equivalent = JsonToNBT.getTagFromJson("{\"quote\\\"\":\"hello\\\\world\",a:[{first:1,second:2}],z:1b}");
        ItemStack stack = new ItemStack(Items.DIAMOND_PICKAXE, 1, 14);
        stack.setTagCompound(tag);
        EntryKey key = LegacyEntryKeys.fromItem(stack);
        assertEquals("minecraft:diamond_pickaxe#14", key.getId());
        assertEquals(LegacyEntryKeys.canonicalTag(tag), LegacyEntryKeys.canonicalTag(equivalent));
        assertEquals(tag, JsonToNBT.getTagFromJson(key.getCanonicalTagHash()));
        ItemStack resolved = LegacyEntryKeys.toItem(key);
        assertSame(stack.getItem(), resolved.getItem());
        assertEquals(14, resolved.getItemDamage());
        assertEquals(key, LegacyEntryKeys.fromItem(resolved));
    }

    @Test
    void roundTripsFluidWithAmountAndTag() {
        NBTTagCompound tag = new NBTTagCompound();
        tag.setString("source", "spring");
        EntryKey key = LegacyEntryKeys.fromFluid(new FluidStack(FluidRegistry.WATER, 1500, tag));
        assertEquals("water", key.getId());
        assertEquals(1500L, key.getAmount());
        assertEquals(key, LegacyEntryKeys.fromFluid(LegacyEntryKeys.toFluid(key)));
    }

    @Test
    void rejectsMissingAndMalformedStacks() {
        assertNull(LegacyEntryKeys.fromIngredient(new Object()));
        assertNull(LegacyEntryKeys.fromItem(ItemStack.EMPTY));
        assertNull(LegacyEntryKeys.fromFluid(new FluidStack(FluidRegistry.WATER, 0)));
        assertTrue(LegacyEntryKeys.toItem(EntryKey.item("missing:unknown", 1)).isEmpty());
        assertTrue(LegacyEntryKeys.toItem(EntryKey.item("minecraft:stick#bad", 1)).isEmpty());
        assertTrue(LegacyEntryKeys.toItem(new EntryKey(EntryKey.Type.ITEM, "minecraft:stick", "{", 1, 1)).isEmpty());
        assertNull(LegacyEntryKeys.toFluid(EntryKey.fluid("missing", 1)));
    }

    @Test
    void retainsShapedGridHolesWithoutAddingEmptyCraftingInputs() {
        NonNullList<Ingredient> ingredients = NonNullList.withSize(4, Ingredient.EMPTY);
        ingredients.set(0, Ingredient.fromItem(Items.STICK));
        ingredients.set(3, Ingredient.fromItem(Items.COAL));
        ShapedRecipes recipe = new ShapedRecipes("", 2, 2, ingredients, new ItemStack(Blocks.TORCH));
        recipe.setRegistryName("test:shaped");
        RecipeRecord record = LegacyVanillaRecipeCollector.crafting(recipe);
        assertEquals("test:shaped", record.getRecipeId());
        assertEquals("minecraft:crafting", record.getCategoryId());
        assertEquals(2, record.getInputs().size());
        DeclarativeWidgetTree grid = (DeclarativeWidgetTree) record.getLayout();
        DeclarativeWidgetTree.SlotWidget hole = (DeclarativeWidgetTree.SlotWidget) grid.getWidgets().get(1);
        assertEquals(18, hole.getX());
        assertTrue(hole.getAlternatives().isEmpty());
        assertEquals(18, grid.getWidgets().get(3).getY());
    }

    @Test
    void expandsSmeltingWildcardsAndSkipsEmptyRecipes() {
        RecipeRecord record = LegacyVanillaRecipeCollector.smelting(
                new ItemStack(Blocks.LOG, 1, OreDictionary.WILDCARD_VALUE), new ItemStack(Items.COAL, 1, 1));
        assertEquals("minecraft:smelting", record.getCategoryId());
        assertEquals(200, record.getDurationTicks());
        assertEquals(4, record.getInputs().get(0).getAlternatives().size());
        assertEquals("minecraft:coal#1", record.getOutputs().get(0).getId());
        assertNull(LegacyVanillaRecipeCollector.smelting(ItemStack.EMPTY, new ItemStack(Items.COAL)));
        assertNull(LegacyVanillaRecipeCollector.crafting(new ShapelessRecipes("", ItemStack.EMPTY,
                NonNullList.create())));
    }

    @Test
    void savesAndRestoresIsolatedWorldState(@TempDir Path dir) {
        ViewerState state = new ViewerState();
        LegacyWorldPersistence storage = new LegacyWorldPersistence(state, new ViewerStateStorage(dir));
        String first = WorldScopeKey.singleplayer("first");
        String second = WorldScopeKey.multiplayer("example.org");
        EntryKey stone = EntryKey.item("minecraft:stone", 1);
        storage.update(first);
        state.addFavorite(stone);
        state.pushHistory(stone, false);
        storage.update(second);
        assertTrue(state.getFavorites().isEmpty());
        assertNull(state.getCurrentVisit());
        storage.update(first);
        assertEquals(stone, state.getFavorites().get(0));
        assertNull(state.getCurrentVisit());
    }
}
