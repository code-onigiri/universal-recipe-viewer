package io.github.codeonigiri.urv.legacy1710.platform;

import cpw.mods.fml.relauncher.FMLRelaunchLog;
import cpw.mods.fml.relauncher.ReflectionHelper;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerStateStorage;
import io.github.codeonigiri.urv.state.WorldScopeKey;
import net.minecraft.init.Blocks;
import net.minecraft.init.Items;
import net.minecraft.item.ItemStack;
import net.minecraft.launchwrapper.LaunchClassLoader;
import net.minecraft.item.crafting.ShapedRecipes;
import net.minecraft.item.crafting.ShapelessRecipes;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.oredict.ShapedOreRecipe;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.oredict.OreDictionary;
import org.apache.logging.log4j.LogManager;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
final class LegacyPlatformTest {
    private LaunchClassLoader loader;

    @AfterAll
    void closeLoader() throws IOException {
        if (loader != null) loader.close();
    }

    @TestFactory
    List<DynamicTest> platformCases(@TempDir Path dir) throws Exception {
        Set<URL> urls = new LinkedHashSet<>();
        for (ClassLoader loader = getClass().getClassLoader(); loader != null; loader = loader.getParent()) {
            if (loader instanceof URLClassLoader) Collections.addAll(urls, ((URLClassLoader) loader).getURLs());
        }
        loader = new LaunchClassLoader(urls.toArray(new URL[0]));
        Class<?> forge = loader.loadClass("cpw.mods.fml.common.Loader");
        forge.getMethod("injectData", Object[].class).invoke(null, (Object) new Object[] {
                "7", "10", "99", "99", "1.7.10", "9.05", dir.toFile(), Collections.emptyList()
        });
        Class<?> fixture = loader.loadClass(PlatformCases.class.getName());
        fixture.getMethod("configureLogging").invoke(null);
        loader.loadClass("net.minecraft.init.Bootstrap").getMethod("func_151354_b").invoke(null);
        Object cases = fixture.newInstance();
        return Arrays.stream(fixture.getDeclaredMethods())
                .filter(method -> Modifier.isPublic(method.getModifiers()) && !Modifier.isStatic(method.getModifiers()))
                .map(method -> DynamicTest.dynamicTest(method.getName(), () -> invoke(cases, method)))
                .collect(Collectors.toList());
    }

    private static void invoke(Object target, Method method) throws Throwable {
        try {
            method.invoke(target);
        } catch (InvocationTargetException error) {
            throw error.getCause();
        }
    }

    public static final class PlatformCases {
        public static void configureLogging() {
            // Keep FML from replacing the Gradle test worker's stdout and stderr.
            ReflectionHelper.setPrivateValue(FMLRelaunchLog.class, FMLRelaunchLog.log, LogManager.getLogger("FML"), "myLog");
            ReflectionHelper.setPrivateValue(FMLRelaunchLog.class, null, true, "configured");
        }

        public void roundTripsItemMetadataAndRecursivelyCanonicalizesCompoundTags() throws Exception {
            NBTTagCompound tag = tagged(false);
            NBTTagCompound equivalent = tagged(true);
            ItemStack stack = new ItemStack(Items.diamond_pickaxe, 1, 14);
            stack.setTagCompound(tag);
            EntryKey key = LegacyEntryKeys.fromItem(stack);
            assertEquals("minecraft:diamond_pickaxe#14", key.getId());
            assertEquals(LegacyEntryKeys.canonicalTag(tag), LegacyEntryKeys.canonicalTag(equivalent));
            ItemStack resolved = LegacyEntryKeys.toItem(key);
            assertSame(stack.getItem(), resolved.getItem());
            assertEquals(tag, resolved.getTagCompound());
            assertEquals(14, resolved.getItemDamage());
            assertEquals(key, LegacyEntryKeys.fromItem(resolved));
        }

        private static NBTTagCompound tagged(boolean reverse) {
            NBTTagCompound child = new NBTTagCompound();
            if (reverse) child.setString("BB", "escaped \\ \"");
            child.setIntArray("Aa", new int[] {1, 3, 5});
            if (!reverse) child.setString("BB", "escaped \\ \"");
            NBTTagList list = new NBTTagList();
            list.appendTag(child);
            NBTTagCompound tag = new NBTTagCompound();
            tag.setTag("nested", list);
            tag.setByteArray("bytes", new byte[] {0, 3, -1});
            return tag;
        }

        public void roundTripsFluidWithAmountAndTag() {
            NBTTagCompound tag = new NBTTagCompound();
            tag.setString("source", "spring");
            EntryKey key = LegacyEntryKeys.fromFluid(new FluidStack(FluidRegistry.WATER, 1500, tag));
            assertEquals("water", key.getId());
            assertEquals(1500L, key.getAmount());
            assertEquals(key, LegacyEntryKeys.fromFluid(LegacyEntryKeys.toFluid(key)));
        }

        public void rejectsMissingAndMalformedStacks() {
            assertNull(LegacyEntryKeys.fromIngredient(new Object()));
            assertNull(LegacyEntryKeys.fromItem(null));
            assertNull(LegacyEntryKeys.fromFluid(new FluidStack(FluidRegistry.WATER, 0)));
            assertNull(LegacyEntryKeys.toItem(EntryKey.item("missing:unknown", 1)));
            assertNull(LegacyEntryKeys.toItem(EntryKey.item("minecraft:stick#bad", 1)));
            assertNull(LegacyEntryKeys.toItem(new EntryKey(EntryKey.Type.ITEM, "minecraft:stick", "{", 1, 1)));
            assertNull(LegacyEntryKeys.toFluid(EntryKey.fluid("missing", 1)));
        }

        public void retainsShapedGridHolesWithoutAddingEmptyCraftingInputs() {
            ItemStack[] ingredients = {new ItemStack(Items.stick), null, null, new ItemStack(Items.coal)};
            ShapedRecipes recipe = new ShapedRecipes(2, 2, ingredients, new ItemStack(Blocks.torch));
            RecipeRecord record = LegacyVanillaRecipeCollector.crafting(recipe);
            assertNull(record.getRecipeId());
            assertEquals("minecraft:crafting", record.getCategoryId());
            assertEquals(2, record.getInputs().size());
            DeclarativeWidgetTree grid = (DeclarativeWidgetTree) record.getLayout();
            DeclarativeWidgetTree.SlotWidget hole = (DeclarativeWidgetTree.SlotWidget) grid.getWidgets().get(1);
            assertEquals(18, hole.getX());
            assertTrue(hole.getAlternatives().isEmpty());
            assertEquals(18, grid.getWidgets().get(3).getY());
        }

        public void expandsSmeltingWildcardsAndSkipsEmptyRecipes() {
            RecipeRecord record = LegacyVanillaRecipeCollector.smelting(
                    new ItemStack(Blocks.log, 1, OreDictionary.WILDCARD_VALUE), new ItemStack(Items.coal, 1, 1));
            assertEquals("minecraft:smelting", record.getCategoryId());
            assertEquals(200, record.getDurationTicks());
            assertEquals(4, record.getInputs().get(0).getAlternatives().size());
            assertEquals("minecraft:coal#1", record.getOutputs().get(0).getId());
            assertNull(LegacyVanillaRecipeCollector.smelting(null, new ItemStack(Items.coal)));
            assertNull(LegacyVanillaRecipeCollector.crafting(new ShapelessRecipes(null, Collections.emptyList())));
        }

        public void expandsOreDictionaryAlternativesAndKeepsTheOreRecipeWidth() {
            OreDictionary.registerOre("urvTestFuel", new ItemStack(Items.coal));
            OreDictionary.registerOre("urvTestFuel", new ItemStack(Items.coal, 1, 1));
            RecipeRecord record = LegacyVanillaRecipeCollector.crafting(
                    new ShapedOreRecipe(new ItemStack(Blocks.torch), " C", " S",
                            'C', "urvTestFuel", 'S', Items.stick));
            assertEquals(2, record.getInputs().get(0).getAlternatives().size());
            assertEquals(18, ((DeclarativeWidgetTree) record.getLayout()).getWidgets().get(3).getY());
        }

        public void anonymousRecipesGetStableIdsForWorkspaceComparison() {
            RecipeRecord first = LegacyVanillaRecipeCollector.smelting(new ItemStack(Blocks.log), new ItemStack(Items.coal));
            RecipeRecord equivalent = LegacyVanillaRecipeCollector.smelting(new ItemStack(Blocks.log), new ItemStack(Items.coal));
            assertEquals(LegacyRecipeIds.assign(first).getRecipeId(), LegacyRecipeIds.assign(equivalent).getRecipeId());
            assertEquals(first.getOutputs(), LegacyRecipeIds.assign(first).getOutputs());
            assertNull(first.getRecipeId());
        }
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
