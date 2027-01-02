package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.language.ClientLanguage;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.AbstractCookingRecipe;
import net.minecraft.world.item.crafting.BlastingRecipe;
import net.minecraft.world.item.crafting.CampfireCookingRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.crafting.SmithingTransformRecipe;
import net.minecraft.world.item.crafting.SmokingRecipe;
import net.minecraft.world.item.crafting.StonecutterRecipe;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;

public final class VanillaRecipeCollector {
    private final Minecraft minecraft;

    public VanillaRecipeCollector(Minecraft minecraft) {
        this.minecraft = minecraft;
    }

    public Map<String, Recipe<?>> snapshot(ClientLevel level) {
        Map<String, Recipe<?>> recipes = new TreeMap<>();
        //? if >=1.21 {
        for (var holder : level.getRecipeManager().getRecipes()) {
            recipes.put(holder.id().toString(), holder.value());
        }
        //?} else {
        /*for (Recipe<?> recipe : level.getRecipeManager().getRecipes()) {
            recipes.put(recipe.getId().toString(), recipe);
        }
        *///?}
        return recipes;
    }

    public List<IndexEntry> collectItems() {
        ClientLanguage english = ClientLanguage.loadFrom(minecraft.getResourceManager(), List.of("en_us"), false);
        ClientLanguage japanese = ClientLanguage.loadFrom(minecraft.getResourceManager(), List.of("ja_jp"), false);
        List<IndexEntry> entries = new ArrayList<>();
        for (ItemStack stack : itemStacks()) {
            PlatformStackHandle handle = new PlatformStackHandle(stack);
            String description = stack.getDescriptionId();
            EntryKey key = handle.toEntryKey(minecraft);
            if (stack.is(Items.FIREWORK_ROCKET)) key = key.baseIdentityKey();
            entries.add(new IndexEntry(key, handle.displayName(), handle.modId(),
                    handle.modName(), handle.tags(), handle.tooltipLines(minecraft),
                    List.of(english.getOrDefault(description, ""), japanese.getOrDefault(description, ""))));
        }
        return entries;
    }

    public List<RecipeRecord> collectRecipes(ClientLevel level, Map<String, Recipe<?>> recipes) {
        List<RecipeRecord> records = new ArrayList<>();
        List<ItemStack> stacks = itemStacks();
        recipes.forEach((id, recipe) -> {
            RecipeRecord record = toRecord(level, id, recipe, stacks);
            if (record != null) records.add(record);
        });
        return records;
    }

    private RecipeRecord toRecord(ClientLevel level, String id, Recipe<?> recipe, List<ItemStack> stacks) {
        String category = category(recipe);
        if (category == null) return null;
        ItemStack result = recipe.getResultItem(level.registryAccess());
        if (result.isEmpty()) return null;
        EntryKey primaryOutput = new PlatformStackHandle(result).toEntryKey(minecraft);
        List<EntryKey> outputs = new ArrayList<>();
        outputs.add(primaryOutput);
        List<EntryKey> catalysts = List.of(EntryKey.item("minecraft:" + workstation(category), 1));
        List<List<EntryKey>> slots = new ArrayList<>();
        boolean crafting = recipe instanceof CraftingRecipe;
        if (recipe instanceof SmithingTransformRecipe smithing) {
            slots.add(matching(stacks, smithing::isTemplateIngredient));
            slots.add(matching(stacks, smithing::isBaseIngredient));
            slots.add(matching(stacks, smithing::isAdditionIngredient));
            if (slots.stream().anyMatch(List::isEmpty)) return null;
        } else {
            Map<EntryKey, Long> remainders = new LinkedHashMap<>();
            for (Ingredient ingredient : recipe.getIngredients()) {
                ItemStack[] items = ingredient.getItems();
                slots.add(alternatives(items));
                if (crafting) addCraftingRemainder(items, remainders);
            }
            if (slots.stream().allMatch(List::isEmpty)) return null;
            remainders.forEach((key, count) -> outputs.add(key.withAmount(count)));
        }
        int width = recipe instanceof ShapedRecipe shaped ? Math.max(1, shaped.getWidth()) : 3;
        int height = Math.max(3, (slots.size() + width - 1) / width);
        int gridWidth = Math.max(3, width);
        List<Widget> widgets = new ArrayList<>();
        List<IngredientNode> inputs = new ArrayList<>();
        if (crafting) {
            for (int y = 0; y < height; y++) {
                for (int x = 0; x < gridWidth; x++) {
                    int index = y * width + x;
                    List<EntryKey> alternatives = x < width && index < slots.size() ? slots.get(index) : List.of();
                    widgets.add(new SlotWidget(x * 20, y * 20, Role.INPUT, alternatives));
                    if (!alternatives.isEmpty()) inputs.add(new SimpleIngredientNode(alternatives));
                }
            }
        } else {
            for (int i = 0; i < slots.size(); i++) {
                widgets.add(new SlotWidget(i * 20, 20, Role.INPUT, slots.get(i)));
                if (!slots.get(i).isEmpty()) inputs.add(new SimpleIngredientNode(slots.get(i)));
            }
        }
        int arrowX = gridWidth * 20 + 8;
        int middleY = (height - 1) * 10;
        int duration = recipe instanceof AbstractCookingRecipe cooking ? cooking.getCookingTime() : 0;
        widgets.add(new ArrowWidget(arrowX, middleY + 1, duration));
        widgets.add(new SlotWidget(arrowX + 27, middleY, Role.OUTPUT, List.of(primaryOutput)));
        widgets.add(new SlotWidget(arrowX + 27, middleY + 22, Role.CATALYST, catalysts));
        return new RecipeRecord(id, category, inputs, outputs, catalysts, RecipeRecord.Source.NATIVE,
                new DeclarativeWidgetTree(arrowX + 45, Math.max(height * 20, middleY + 40), widgets), null);
    }

    private void addCraftingRemainder(ItemStack[] items, Map<EntryKey, Long> remainders) {
        for (ItemStack stack : items) {
            if (stack.isEmpty()) continue;
            if (stack.getItem().hasCraftingRemainingItem()) {
                ItemStack remainder = new ItemStack(stack.getItem().getCraftingRemainingItem());
                EntryKey key = new PlatformStackHandle(remainder).toEntryKey(minecraft);
                remainders.merge(key.identityKey(), key.getAmount(), Long::sum);
            }
            return;
        }
    }

    private List<EntryKey> matching(List<ItemStack> stacks, Predicate<ItemStack> predicate) {
        return stacks.stream().filter(predicate).map(stack -> new PlatformStackHandle(stack).toEntryKey(minecraft)).toList();
    }

    private List<EntryKey> alternatives(ItemStack[] stacks) {
        return Arrays.stream(stacks).filter(stack -> !stack.isEmpty())
                .map(stack -> new PlatformStackHandle(stack).toEntryKey(minecraft)).distinct().toList();
    }

    private static List<ItemStack> itemStacks() {
        return BuiltInRegistries.ITEM.stream().map(ItemStack::new).filter(stack -> !stack.isEmpty()).toList();
    }

    private static String category(Recipe<?> recipe) {
        if (recipe instanceof CraftingRecipe) return "crafting";
        if (recipe instanceof SmeltingRecipe) return "smelting";
        if (recipe instanceof BlastingRecipe) return "blasting";
        if (recipe instanceof SmokingRecipe) return "smoking";
        if (recipe instanceof CampfireCookingRecipe) return "campfire";
        if (recipe instanceof StonecutterRecipe) return "stonecutting";
        if (recipe instanceof SmithingTransformRecipe) return "smithing";
        return null;
    }

    private static String workstation(String category) {
        return switch (category) {
            case "crafting" -> "crafting_table";
            case "smelting" -> "furnace";
            case "blasting" -> "blast_furnace";
            case "smoking" -> "smoker";
            case "campfire" -> "campfire";
            case "stonecutting" -> "stonecutter";
            case "smithing" -> "smithing_table";
            default -> throw new IllegalArgumentException(category);
        };
    }
}
