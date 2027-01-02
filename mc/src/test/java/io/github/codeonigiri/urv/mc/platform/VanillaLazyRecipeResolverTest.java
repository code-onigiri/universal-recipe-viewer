package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.ArmorDyeRecipe;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.FireworkRocketRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShulkerBoxColoring;
import net.minecraft.world.item.crafting.TippedArrowRecipe;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VanillaLazyRecipeResolverTest {
    private static RecipeIndex index;
    private static RegistryAccess registries;

    @BeforeAll
    static void prepare() throws ReflectiveOperationException {
        initializeNeoForgeModList();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        var tags = new HashMap<TagKey<Item>, List<Holder<Item>>>();
        tags.put(TagKey.create(Registries.ITEM, ResourceLocation.tryParse("minecraft:dyeable")),
                List.of(Items.LEATHER_CHESTPLATE.builtInRegistryHolder()));
        var dyes = Arrays.stream(DyeColor.values()).map(DyeItem::byColor)
                .<Holder<Item>>map(Item::builtInRegistryHolder).toList();
        for (String namespace : List.of("forge", "c")) {
            tags.put(TagKey.create(Registries.ITEM, ResourceLocation.tryParse(namespace + ":dyes")), dyes);
        }
        BuiltInRegistries.ITEM.bindTags(tags);
        var recipes = List.<Recipe<?>>of(makeRecipe(ArmorDyeRecipe.class), makeRecipe(FireworkRocketRecipe.class),
                makeRecipe(TippedArrowRecipe.class), makeRecipe(ShulkerBoxColoring.class));
        registries = RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY);
        index = new RecipeIndex(List.of(), new VanillaLazyRecipeResolver(null, registries, recipes));
    }

    private static void initializeNeoForgeModList() throws ReflectiveOperationException {
        Class<?> loadingModList;
        try {
            loadingModList = Class.forName("net.neoforged.fml.loading.LoadingModList");
        } catch (ClassNotFoundException ignored) {
            return;
        }
        loadingModList.getMethod("of", List.class, List.class, List.class, List.class, Map.class)
                .invoke(null, List.of(), List.of(), List.of(), List.of(), Map.of());
    }

    private static <T extends Recipe<?>> T makeRecipe(Class<T> type) throws ReflectiveOperationException {
        try {
            return type.getConstructor(CraftingBookCategory.class).newInstance(CraftingBookCategory.MISC);
        } catch (NoSuchMethodException ignored) {
            return type.getConstructor(ResourceLocation.class, CraftingBookCategory.class)
                    .newInstance(ResourceLocation.tryParse("minecraft:test"), CraftingBookCategory.MISC);
        }
    }

    @Test
    void generatesDyedArmorAndLooksUpItsExactColor() {
        var armor = item("leather_chestplate");
        var variants = index.getRecipesForOutput(armor);
        assertEquals(16, variants.size());
        var red = index.getUsesForInput(item("red_dye")).stream().map(VanillaLazyRecipeResolverTest::result)
                .filter(key -> key.baseIdentityKey().equals(armor)).findFirst().orElseThrow();
        assertNotNull(red.getCanonicalTagHash());
        assertEquals(List.of(red), index.getRecipesForOutput(red).stream()
                .map(VanillaLazyRecipeResolverTest::result).toList());
    }

    @Test
    void resolvesRocketFlightFromItsMetadata() {
        var variants = index.getRecipesForOutput(item("firework_rocket"));
        assertEquals(3, variants.size());
        var shortFlight = result(variants.get(0));
        var shortRecipes = index.getRecipesForOutput(shortFlight);
        assertEquals(1, shortRecipes.size());
        assertEquals(1, countInputs(shortRecipes.get(0), item("gunpowder")));
        var longFlight = variants.get(2);
        assertEquals(3, countInputs(longFlight, item("gunpowder")));
        var output = result(longFlight);
        assertEquals(3, output.getAmount());
        assertNotNull(output.getCanonicalTagHash());
        var exact = index.getRecipesForOutput(output);
        assertEquals(1, exact.size());
        assertEquals(output, result(exact.get(0)));
        assertEquals(3, countInputs(exact.get(0), item("gunpowder")));
    }

    @Test
    void findsItemOnlyRocketIngredientsFromTheCatalogAndAnyFlight() {
        var rocket = item("firework_rocket");
        var ingredient = Ingredient.of(Items.FIREWORK_ROCKET);
        var alternatives = Arrays.stream(ingredient.getItems())
                .map(stack -> new PlatformStackHandle(stack).toEntryKey(registries)).toList();
        var recipe = new RecipeRecord("test:rocket_ingredient", "crafting",
                List.of(new SimpleIngredientNode(alternatives)), List.of(item("paper")), List.of(),
                RecipeRecord.Source.NATIVE, null, null);
        var uses = new RecipeIndex(List.of(recipe));
        assertEquals(List.of(recipe), uses.getUsesForInput(rocket));
        for (var variant : index.getRecipesForOutput(rocket)) {
            assertEquals(List.of(recipe), uses.getUsesForInput(result(variant)));
        }
    }

    @Test
    void resolvesTippedArrowsWithMatchingLingeringPotion() {
        var variants = index.getRecipesForOutput(item("tipped_arrow"));
        assertTrue(variants.size() > 1);
        var output = result(variants.get(0));
        assertEquals(8, output.getAmount());
        assertNotNull(output.getCanonicalTagHash());
        var recipe = index.getRecipesForOutput(output).get(0);
        assertEquals(8, countInputs(recipe, item("arrow")));
        var potion = recipe.getInputs().get(4).getAlternatives().get(0);
        assertEquals(item("lingering_potion"), potion.baseIdentityKey());
        assertNotNull(potion.getCanonicalTagHash());
        assertEquals(List.of(output), index.getUsesForInput(potion).stream()
                .map(VanillaLazyRecipeResolverTest::result).toList());
    }

    @Test
    void plansGenericTippedArrowsFromAConcretePotion() {
        var plan = new CraftingTreePlanner(index, new ViewerState()).plan(item("tipped_arrow"), 8);
        assertEquals(1, plan.getTotalCrafts());
        var potion = plan.getRoot().getRecipe().getInputs().get(4).getAlternatives().get(0).identityKey();
        assertNotNull(potion.getCanonicalTagHash());
        assertEquals(Map.of(item("arrow"), 8L, potion, 1L), plan.getRawIngredients());
    }

    @Test
    void plansGenericRocketsWithPaperAndGunpowder() {
        var plan = new CraftingTreePlanner(index, new ViewerState()).plan(item("firework_rocket"), 3);
        assertEquals(1, plan.getTotalCrafts());
        assertEquals(Map.of(item("paper"), 1L, item("gunpowder"), 1L), plan.getRawIngredients());
    }

    @Test
    void resolvesShulkerRecoloringWithoutIndexingVariants() {
        var purple = item("purple_shulker_box");
        var red = item("red_shulker_box");
        var recipes = index.getRecipesForOutput(purple);
        assertEquals(1, recipes.size());
        assertEquals(purple, result(recipes.get(0)));
        assertEquals(1, countInputs(recipes.get(0), item("purple_dye")));
        var recolors = index.getUsesForInput(red);
        assertEquals(15, recolors.size());
        assertTrue(recolors.stream().anyMatch(record -> result(record).equals(purple)));
        assertFalse(recolors.stream().anyMatch(record -> result(record).equals(red)));
        assertTrue(index.getCategoryIds().isEmpty());
        assertTrue(index.getRecipesForCatalyst(item("crafting_table")).isEmpty());
        assertTrue(index.getRecipesForOutput(item("diamond")).isEmpty());
    }

    private static long countInputs(RecipeRecord record, EntryKey key) {
        return record.getInputs().stream()
                .filter(input -> input.getAlternatives().get(0).baseIdentityKey().equals(key)).count();
    }

    private static EntryKey result(RecipeRecord record) {
        return record.getOutputs().get(0);
    }

    private static EntryKey item(String id) {
        return EntryKey.item("minecraft:" + id, 1);
    }
}
