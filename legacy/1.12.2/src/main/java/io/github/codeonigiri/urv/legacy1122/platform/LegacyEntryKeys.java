package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.ir.EntryKey;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.JsonToNBT;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTException;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagString;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.registry.ForgeRegistries;

import java.util.StringJoiner;
import java.util.TreeSet;

public final class LegacyEntryKeys {
    private LegacyEntryKeys() {
    }

    public static EntryKey fromIngredient(Object ingredient) {
        if (ingredient instanceof ItemStack) return fromItem((ItemStack) ingredient);
        if (ingredient instanceof FluidStack) return fromFluid((FluidStack) ingredient);
        return null;
    }

    public static EntryKey fromItem(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        ResourceLocation name = stack.getItem().getRegistryName();
        if (name == null) return null;
        int damage = stack.getItemDamage();
        String id = damage == 0 ? name.toString() : name + "#" + damage;
        return new EntryKey(EntryKey.Type.ITEM, id, canonicalTag(stack.getTagCompound()), stack.getCount(), 1);
    }

    public static EntryKey fromFluid(FluidStack stack) {
        if (stack == null || stack.amount <= 0) return null;
        String id = FluidRegistry.getFluidName(stack);
        return id == null ? null : new EntryKey(EntryKey.Type.FLUID, id, canonicalTag(stack.tag), stack.amount, 1);
    }

    public static ItemStack toItem(EntryKey key) {
        if (key == null || key.getType() != EntryKey.Type.ITEM || key.getAmount() <= 0) return ItemStack.EMPTY;
        try {
            String id = key.getId();
            int separator = id.indexOf('#');
            ResourceLocation name = new ResourceLocation(separator < 0 ? id : id.substring(0, separator));
            Item item = ForgeRegistries.ITEMS.getValue(name);
            if (item == null) return ItemStack.EMPTY;
            int damage = separator < 0 ? 0 : Integer.parseInt(id.substring(separator + 1));
            ItemStack stack = new ItemStack(item, count(key), damage);
            stack.setTagCompound(parseTag(key));
            return stack;
        } catch (NBTException | IllegalArgumentException invalid) {
            return ItemStack.EMPTY;
        }
    }

    public static FluidStack toFluid(EntryKey key) {
        if (key == null || key.getType() != EntryKey.Type.FLUID || key.getAmount() <= 0) return null;
        Fluid fluid = FluidRegistry.getFluid(key.getId());
        if (fluid == null) return null;
        try {
            return new FluidStack(fluid, count(key), parseTag(key));
        } catch (NBTException invalid) {
            return null;
        }
    }

    private static int count(EntryKey key) {
        return (int) Math.min(key.getAmount(), Integer.MAX_VALUE);
    }

    private static NBTTagCompound parseTag(EntryKey key) throws NBTException {
        String tag = key.getCanonicalTagHash();
        return tag == null ? null : JsonToNBT.getTagFromJson(tag);
    }

    // As on modern targets, the tag identity is reversible SNBT, not a digest.
    static String canonicalTag(NBTBase tag) {
        if (tag == null) return null;
        if (tag instanceof NBTTagCompound) {
            NBTTagCompound compound = (NBTTagCompound) tag;
            StringJoiner values = new StringJoiner(",", "{", "}");
            for (String name : new TreeSet<>(compound.getKeySet())) {
                values.add(NBTTagString.quoteAndEscape(name) + ":" + canonicalTag(compound.getTag(name)));
            }
            return values.toString();
        }
        if (tag instanceof NBTTagList) {
            NBTTagList list = (NBTTagList) tag;
            StringJoiner values = new StringJoiner(",", "[", "]");
            for (int i = 0; i < list.tagCount(); i++) values.add(canonicalTag(list.get(i)));
            return values.toString();
        }
        return tag.toString();
    }
}
