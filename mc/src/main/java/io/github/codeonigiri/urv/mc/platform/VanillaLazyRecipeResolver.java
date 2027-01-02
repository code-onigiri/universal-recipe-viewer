package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.spi.LazyRecipeResolver;
import net.minecraft.core.RegistryAccess;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.crafting.ArmorDyeRecipe;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.FireworkRocketRecipe;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.ShulkerBoxColoring;
import net.minecraft.world.item.crafting.TippedArrowRecipe;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.ShulkerBoxBlock;
//? if >=1.21 {
import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.alchemy.PotionContents;
import net.minecraft.world.item.component.Fireworks;
import net.minecraft.world.item.crafting.CraftingInput;
//?} else {
/*import net.minecraft.core.NonNullList;
import net.minecraft.nbt.Tag;
import net.minecraft.world.inventory.TransientCraftingContainer;
import net.minecraft.world.item.DyeableLeatherItem;
import net.minecraft.world.item.alchemy.PotionUtils;
*///?}

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

final class VanillaLazyRecipeResolver implements LazyRecipeResolver {
    private static final List<EntryKey> CATALYSTS = List.of(EntryKey.item("minecraft:crafting_table", 1));

    private final Level level;
    private final RegistryAccess registries;
    private final ArmorDyeRecipe armorDye;
    private final FireworkRocketRecipe rockets;
    private final TippedArrowRecipe arrows;
    private final ShulkerBoxColoring shulkers;

    VanillaLazyRecipeResolver(Level level, RegistryAccess registries, Iterable<Recipe<?>> recipes) {
        this.level = level;
        this.registries = registries;
        armorDye = find(recipes, ArmorDyeRecipe.class);
        rockets = find(recipes, FireworkRocketRecipe.class);
        arrows = find(recipes, TippedArrowRecipe.class);
        shulkers = find(recipes, ShulkerBoxColoring.class);
    }

    private static <T extends CraftingRecipe> T find(Iterable<Recipe<?>> recipes, Class<T> type) {
        for (Recipe<?> recipe : recipes) {
            if (type.isInstance(recipe)) return type.cast(recipe);
        }
        return null;
    }

    @Override
    public List<RecipeRecord> resolve(EntryKey key, Direction direction) {
        if (key.getType() != EntryKey.Type.ITEM) return List.of();
        ItemStack target = PlatformStackHandle.fromEntryKey(key.identityKey(), registries);
        if (target.isEmpty()) return List.of();
        var lookup = new Lookup(target, direction, key.getCanonicalTagHash() != null);
        if (armorDye != null) armorDye(lookup);
        if (rockets != null) rockets(lookup);
        if (arrows != null) arrows(lookup);
        if (shulkers != null) shulkers(lookup);
        return List.copyOf(lookup.records);
    }

    private void armorDye(Lookup lookup) {
        ItemStack target = lookup.target;
        if (isDyeable(target)) {
            ItemStack base = target.copy();
            if (lookup.output()) {
                //? if >=1.21 {
                base.remove(DataComponents.DYED_COLOR);
                //?} else {
                /*((DyeableLeatherItem) base.getItem()).clearColor(base);
                var display = base.getTagElement("display");
                if (display != null && display.isEmpty()) base.removeTagKey("display");
                *///?}
            }
            DyeColor[] colors = DyeColor.values();
            for (DyeColor color : colors) {
                if (lookup.add(armorDye, List.of(base, dye(color))) && lookup.exact && lookup.output()) return;
            }
            if (lookup.exact && lookup.output()) {
                for (int i = 0; i < colors.length; i++) {
                    for (int j = i + 1; j < colors.length; j++) {
                        if (lookup.add(armorDye, List.of(base, dye(colors[i]), dye(colors[j])))) return;
                    }
                }
            }
        } else if (!lookup.output() && target.getItem() instanceof DyeItem) {
            for (var item : List.of(Items.LEATHER_HELMET, Items.LEATHER_CHESTPLATE, Items.LEATHER_LEGGINGS,
                    Items.LEATHER_BOOTS, Items.LEATHER_HORSE_ARMOR)) {
                lookup.add(armorDye, List.of(new ItemStack(item), target));
            }
        }
    }

    private static boolean isDyeable(ItemStack stack) {
        //? if >=1.21 {
        return stack.is(ItemTags.DYEABLE);
        //?} else {
        /*return stack.getItem() instanceof DyeableLeatherItem;
        *///?}
    }

    private void rockets(Lookup lookup) {
        ItemStack target = lookup.target;
        if (lookup.output() ? !target.is(Items.FIREWORK_ROCKET)
                : !target.is(Items.PAPER) && !target.is(Items.GUNPOWDER) && !target.is(Items.FIREWORK_STAR)) return;
        if (lookup.output() && lookup.exact) {
            //? if >=1.21 {
            Fireworks fireworks = target.get(DataComponents.FIREWORKS);
            if (fireworks == null || !fitsRocketGrid(fireworks.flightDuration(), fireworks.explosions().size())) return;
            var stars = new ArrayList<ItemStack>();
            for (var explosion : fireworks.explosions()) {
                ItemStack star = new ItemStack(Items.FIREWORK_STAR);
                star.set(DataComponents.FIREWORK_EXPLOSION, explosion);
                stars.add(star);
            }
            rocket(lookup, fireworks.flightDuration(), stars);
            //?} else {
            /*var fireworks = target.getTagElement("Fireworks");
            if (fireworks == null) return;
            int flight = fireworks.getByte("Flight");
            var explosions = fireworks.getList("Explosions", Tag.TAG_COMPOUND);
            if (!fitsRocketGrid(flight, explosions.size())) return;
            var stars = new ArrayList<ItemStack>();
            for (int i = 0; i < explosions.size(); i++) {
                ItemStack star = new ItemStack(Items.FIREWORK_STAR);
                star.addTagElement("Explosion", explosions.getCompound(i).copy());
                stars.add(star);
            }
            rocket(lookup, flight, stars);
            *///?}
        } else {
            List<ItemStack> stars = target.is(Items.FIREWORK_STAR) ? List.of(target) : List.of();
            for (int flight = 1; flight <= 3; flight++) rocket(lookup, flight, stars);
        }
    }

    private static boolean fitsRocketGrid(int flight, int stars) {
        return flight >= 1 && flight <= 3 && stars <= 8 - flight;
    }

    private void rocket(Lookup lookup, int flight, List<ItemStack> stars) {
        ItemStack paper = lookup.target.is(Items.PAPER) ? lookup.target : new ItemStack(Items.PAPER);
        ItemStack gunpowder = lookup.target.is(Items.GUNPOWDER) ? lookup.target : new ItemStack(Items.GUNPOWDER);
        var grid = new ArrayList<ItemStack>();
        grid.add(paper);
        for (int i = 0; i < flight; i++) grid.add(gunpowder);
        grid.addAll(stars);
        lookup.add(rockets, grid);
    }

    private void arrows(Lookup lookup) {
        ItemStack target = lookup.target;
        if (lookup.output() ? !target.is(Items.TIPPED_ARROW)
                : !target.is(Items.ARROW) && !target.is(Items.LINGERING_POTION)) return;
        ItemStack potion = new ItemStack(Items.LINGERING_POTION);
        if (lookup.output() && lookup.exact) {
            //? if >=1.21 {
            var contents = target.get(DataComponents.POTION_CONTENTS);
            if (contents == null) return;
            potion.set(DataComponents.POTION_CONTENTS, contents);
            //?} else {
            /*potion = PotionUtils.setPotion(potion, PotionUtils.getPotion(target));
            PotionUtils.setCustomEffects(potion, PotionUtils.getCustomEffects(target));
            *///?}
            tippedArrow(lookup, potion);
        } else if (!lookup.output() && target.is(Items.LINGERING_POTION) && lookup.exact) {
            tippedArrow(lookup, target);
        } else {
            for (var type : List.of(Potions.SWIFTNESS, Potions.HEALING, Potions.POISON)) {
                //? if >=1.21 {
                tippedArrow(lookup, PotionContents.createItemStack(Items.LINGERING_POTION, type));
                //?} else {
                /*tippedArrow(lookup, PotionUtils.setPotion(potion.copy(), type));
                *///?}
            }
        }
    }

    private void tippedArrow(Lookup lookup, ItemStack potion) {
        ItemStack arrow = lookup.target.is(Items.ARROW) ? lookup.target : new ItemStack(Items.ARROW);
        var grid = new ArrayList<>(Collections.nCopies(9, arrow));
        grid.set(4, potion);
        lookup.add(arrows, grid);
    }

    private void shulkers(Lookup lookup) {
        ItemStack target = lookup.target;
        if (Block.byItem(target.getItem()) instanceof ShulkerBoxBlock box) {
            if (lookup.output()) {
                if (box.getColor() == null) return;
                //? if >=1.21 {
                ItemStack plain = target.transmuteCopy(Items.SHULKER_BOX);
                //?} else {
                /*ItemStack plain = new ItemStack(Items.SHULKER_BOX);
                if (target.hasTag()) plain.setTag(target.getTag().copy());
                *///?}
                lookup.add(shulkers, List.of(plain, dye(box.getColor())));
            } else {
                for (DyeColor color : DyeColor.values()) {
                    if (color != box.getColor()) lookup.add(shulkers, List.of(target, dye(color)));
                }
            }
        } else if (!lookup.output() && target.getItem() instanceof DyeItem) {
            lookup.add(shulkers, List.of(new ItemStack(Items.SHULKER_BOX), target));
        }
    }

    private static ItemStack dye(DyeColor color) {
        return new ItemStack(DyeItem.byColor(color));
    }

    private final class Lookup {
        private final ItemStack target;
        private final Direction direction;
        private final boolean exact;
        private final List<RecipeRecord> records = new ArrayList<>();

        Lookup(ItemStack target, Direction direction, boolean exact) {
            this.target = target;
            this.direction = direction;
            this.exact = exact;
        }

        boolean output() {
            return direction == Direction.OUTPUT;
        }

        boolean add(CraftingRecipe recipe, List<ItemStack> ingredients) {
            var stacks = new ArrayList<>(ingredients);
            while (stacks.size() < 9) stacks.add(ItemStack.EMPTY);
            //? if >=1.21 {
            var grid = CraftingInput.of(3, 3, stacks);
            //?} else {
            /*var items = NonNullList.withSize(9, ItemStack.EMPTY);
            for (int i = 0; i < stacks.size(); i++) items.set(i, stacks.get(i));
            var grid = new TransientCraftingContainer(null, 3, 3, items);
            *///?}
            if (!recipe.matches(grid, level)) return false;
            var result = recipe.assemble(grid, registries);
            if (result.isEmpty() || output() && !matches(result) || !output() && stacks.stream().noneMatch(this::matches)) {
                return false;
            }

            List<IngredientNode> inputs = new ArrayList<>();
            List<Widget> widgets = new ArrayList<>();
            for (int i = 0; i < 9; i++) {
                ItemStack stack = stacks.get(i);
                List<EntryKey> entries = stack.isEmpty() ? List.of() : List.of(entry(stack));
                if (!entries.isEmpty()) inputs.add(new SimpleIngredientNode(entries));
                widgets.add(new SlotWidget(i % 3 * 20, i / 3 * 20, Role.INPUT, entries));
            }
            List<EntryKey> outputs = List.of(new PlatformStackHandle(result).toConcreteEntryKey(registries));
            widgets.add(new ArrowWidget(68, 21, 0));
            widgets.add(new SlotWidget(95, 20, Role.OUTPUT, outputs));
            widgets.add(new SlotWidget(95, 42, Role.CATALYST, CATALYSTS));
            records.add(new RecipeRecord(null, "crafting", inputs, outputs, CATALYSTS, RecipeRecord.Source.NATIVE,
                    new DeclarativeWidgetTree(113, 60, widgets), null));
            return true;
        }

        private EntryKey entry(ItemStack stack) {
            return new PlatformStackHandle(stack).toEntryKey(registries);
        }

        private boolean matches(ItemStack stack) {
            if (!exact) return stack.is(target.getItem());
            //? if >=1.21 {
            return ItemStack.isSameItemSameComponents(stack, target);
            //?} else {
            /*return ItemStack.isSameItemSameTags(stack, target);
            *///?}
        }
    }
}
