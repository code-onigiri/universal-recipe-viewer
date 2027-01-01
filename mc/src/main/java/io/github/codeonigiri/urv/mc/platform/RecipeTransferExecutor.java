package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.TransferDefinition;
import io.github.codeonigiri.urv.dedup.CategoryNormalizer;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.exporter.UrvPluginManager;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.StringTagVisitor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RecipeTransferExecutor {
    public enum Status { UNSUPPORTED, UNAVAILABLE, READY }

    private RecipeTransferExecutor() {}

    public static MenuType<?> resolveMenuType(TransferDefinition transfer) {
        ResourceLocation id = ResourceLocation.tryParse(transfer.getMenuTypeId());
        return id == null ? null : BuiltInRegistries.MENU.get(id);
    }

    public static boolean sameCategory(String first, String second) {
        return CategoryNormalizer.normalize(first).equals(CategoryNormalizer.normalize(second));
    }

    public static MenuType<?> menuType(AbstractContainerMenu menu) {
        if (menu == null) return null;
        try {
            return menu.getType();
        } catch (UnsupportedOperationException ignored) {
            return null;
        }
    }

    public static Status preview(AbstractContainerMenu menu, Player player, RecipeRecord recipe, boolean maxTransfer) {
        Resolved resolved = resolve(menu, UrvPluginManager.getPluginData(), recipe.getCategoryId(), recipe.getRecipeId());
        if (resolved == null) return Status.UNSUPPORTED;
        return prepare(menu, player, resolved, maxTransfer) == null ? Status.UNAVAILABLE : Status.READY;
    }

    static void execute(ServerPlayer player, String categoryId, String recipeId, boolean maxTransfer) {
        AbstractContainerMenu menu = player.containerMenu;
        if (player.isSpectator() || !menu.stillValid(player) || !menu.getCarried().isEmpty()) return;
        Resolved resolved = resolve(menu, UrvPluginManager.getPluginData(), categoryId, recipeId);
        if (resolved == null) return;
        Prepared prepared = prepare(menu, player, resolved, maxTransfer);
        if (prepared == null) return;
        prepared.apply();
        menu.broadcastChanges();
    }

    private static Resolved resolve(AbstractContainerMenu menu, PluginData data, String categoryId, String recipeId) {
        if (recipeId == null || recipeId.isBlank()) return null;
        MenuType<?> type = menuType(menu);
        if (type == null) return null;
        ResourceLocation menuId = BuiltInRegistries.MENU.getKey(type);
        if (menuId == null) return null;
        for (var transfer : data.getTransfers()) {
            if (!menuId.equals(ResourceLocation.tryParse(transfer.getMenuTypeId()))
                    || !sameCategory(categoryId, transfer.getCategoryId())) continue;
            for (var recipe : data.getRecipes()) {
                if (recipeId.equals(recipe.getRecipeId()) && sameCategory(categoryId, recipe.getCategoryId())) {
                    return new Resolved(transfer, recipe);
                }
            }
        }
        return null;
    }

    private static Prepared prepare(AbstractContainerMenu menu, Player player, Resolved resolved, boolean max) {
        if (player == null || player.isSpectator() || !menu.getCarried().isEmpty()) return null;
        var transfer = resolved.transfer;
        var inputs = resolved.recipe.getInputs();
        if (!TransferPlanner.validSlots(transfer, menu.slots.size(), inputs.size())) return null;
        var recipe = menu.slots.subList(transfer.getRecipeSlotStart(),
                transfer.getRecipeSlotStart() + transfer.getRecipeSlotCount());
        var inventory = menu.slots.subList(transfer.getInventorySlotStart(),
                transfer.getInventorySlotStart() + transfer.getInventorySlotCount());
        Map<Container, Set<Integer>> seen = new IdentityHashMap<>();
        Map<EntryKey, ItemStack> samples = new HashMap<>();
        var recipeSlots = snapshot(recipe, player, seen, samples);
        var inventorySlots = snapshot(inventory, player, seen, samples);
        if (recipeSlots == null || inventorySlots == null) return null;
        var plan = TransferPlanner.plan(recipeSlots, inventorySlots,
                inputs.stream().map(IngredientNode::getAlternatives).toList(), max);
        return plan == null ? null : new Prepared(recipe, inventory, recipeSlots, inventorySlots, samples, plan);
    }

    private static List<TransferPlanner.Slot> snapshot(List<Slot> slots, Player player,
                                                       Map<Container, Set<Integer>> seen,
                                                       Map<EntryKey, ItemStack> samples) {
        var result = new ArrayList<TransferPlanner.Slot>(slots.size());
        for (Slot slot : slots) {
            int index = slot.getContainerSlot();
            if (index < 0 || index >= slot.container.getContainerSize()
                    || !seen.computeIfAbsent(slot.container, ignored -> new HashSet<>()).add(index)) return null;
            ItemStack item = slot.getItem();
            var stack = TransferPlanner.Stack.EMPTY;
            if (!item.isEmpty()) {
                EntryKey key = key(item, player);
                samples.putIfAbsent(key, item.copyWithCount(1));
                stack = new TransferPlanner.Stack(key, item.getCount());
            }
            result.add(new TransferPlanner.Slot(stack, slot.mayPickup(player), key -> {
                ItemStack sample = samples.get(key);
                return slot.mayPlace(sample) ? Math.min(sample.getMaxStackSize(), slot.getMaxStackSize(sample)) : 0;
            }));
        }
        return result;
    }

    private static EntryKey key(ItemStack stack, Player player) {
        String tag = null;
        //? if >=1.21 {
        if (!stack.getComponentsPatch().isEmpty()) {
            tag = new StringTagVisitor().visit(stack.copyWithCount(1).save(player.level().registryAccess()));
        }
        //?} else {
        /*if (stack.hasTag()) tag = new StringTagVisitor().visit(stack.getTag());
        *///?}
        return new EntryKey(EntryKey.Type.ITEM, BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(), tag, 1, 1);
    }

    private record Resolved(TransferDefinition transfer, RecipeRecord recipe) {}

    private record Prepared(List<Slot> recipe, List<Slot> inventory, List<TransferPlanner.Slot> recipeBefore,
                            List<TransferPlanner.Slot> inventoryBefore, Map<EntryKey, ItemStack> samples,
                            TransferPlanner.Plan plan) {
        void apply() {
            write(recipe, recipeBefore, plan.recipe());
            write(inventory, inventoryBefore, plan.inventory());
        }

        private void write(List<Slot> slots, List<TransferPlanner.Slot> before, List<TransferPlanner.Stack> after) {
            for (int i = 0; i < slots.size(); i++) {
                var stack = after.get(i);
                if (stack.equals(before.get(i).stack())) continue;
                slots.get(i).set(stack.count() == 0 ? ItemStack.EMPTY : samples.get(stack.key()).copyWithCount(stack.count()));
            }
        }
    }
}
