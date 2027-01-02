package io.github.codeonigiri.urv.legacy1710.platform;

import cpw.mods.fml.common.registry.GameData;
import cpw.mods.fml.relauncher.ReflectionHelper;
import io.github.codeonigiri.urv.ir.EntryKey;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTBase;
import net.minecraft.nbt.NBTSizeTracker;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.lang.reflect.Field;
import java.util.Base64;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class LegacyEntryKeys {
    private static final Field LIST_CONTENTS = ReflectionHelper.findField(NBTTagList.class, "field_74747_a", "tagList");

    private LegacyEntryKeys() {
    }

    public static EntryKey fromIngredient(Object ingredient) {
        if (ingredient instanceof ItemStack) return fromItem((ItemStack) ingredient);
        if (ingredient instanceof FluidStack) return fromFluid((FluidStack) ingredient);
        return null;
    }

    public static EntryKey fromItem(ItemStack stack) {
        if (stack == null || stack.getItem() == null || stack.stackSize <= 0) return null;
        String name = GameData.getItemRegistry().getNameForObject(stack.getItem());
        if (name == null) return null;
        int damage = stack.getItemDamage();
        String id = damage == 0 ? name : name + "#" + damage;
        return new EntryKey(EntryKey.Type.ITEM, id, canonicalTag(stack.getTagCompound()), stack.stackSize, 1);
    }

    public static EntryKey fromFluid(FluidStack stack) {
        if (stack == null || stack.amount <= 0) return null;
        String id = FluidRegistry.getFluidName(stack);
        return id == null ? null : new EntryKey(EntryKey.Type.FLUID, id, canonicalTag(stack.tag), stack.amount, 1);
    }

    public static ItemStack toItem(EntryKey key) {
        if (key == null || key.getType() != EntryKey.Type.ITEM || key.getAmount() <= 0) return null;
        try {
            String id = key.getId();
            int separator = id.indexOf('#');
            Item item = GameData.getItemRegistry().getObject(separator < 0 ? id : id.substring(0, separator));
            if (item == null) return null;
            int damage = separator < 0 ? 0 : Integer.parseInt(id.substring(separator + 1));
            ItemStack stack = new ItemStack(item, count(key), damage);
            stack.setTagCompound(parseTag(key));
            return stack;
        } catch (IOException | RuntimeException invalid) {
            return null;
        }
    }

    public static FluidStack toFluid(EntryKey key) {
        if (key == null || key.getType() != EntryKey.Type.FLUID || key.getAmount() <= 0) return null;
        Fluid fluid = FluidRegistry.getFluid(key.getId());
        if (fluid == null) return null;
        try {
            return new FluidStack(fluid, count(key), parseTag(key));
        } catch (IOException | RuntimeException invalid) {
            return null;
        }
    }

    private static int count(EntryKey key) {
        return (int) Math.min(key.getAmount(), Integer.MAX_VALUE);
    }

    private static NBTTagCompound parseTag(EntryKey key) throws IOException {
        String tag = key.getCanonicalTagHash();
        if (tag == null) return null;
        DataInputStream input = new DataInputStream(new ByteArrayInputStream(Base64.getDecoder().decode(tag)));
        NBTTagCompound compound = CompressedStreamTools.func_152456_a(input, new NBTSizeTracker(2 * 1024 * 1024));
        if (input.read() != -1) throw new IOException("Trailing data in entry tag");
        return compound;
    }

    // 1.7's SNBT parser cannot round-trip every tag type; use canonical binary NBT.
    static String canonicalTag(NBTTagCompound tag) {
        if (tag == null) return null;
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try {
            CompressedStreamTools.write((NBTTagCompound) normalize(tag), new DataOutputStream(bytes));
        } catch (IOException error) {
            throw new IllegalArgumentException("Could not encode entry tag", error);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    @SuppressWarnings("unchecked")
    private static NBTBase normalize(NBTBase tag) {
        if (tag instanceof NBTTagCompound) {
            NBTTagCompound compound = (NBTTagCompound) tag;
            NBTTagCompound sorted = new NBTTagCompound();
            for (String key : new TreeSet<>((Set<String>) compound.func_150296_c())) {
                sorted.setTag(key, normalize(compound.getTag(key)));
            }
            return sorted;
        }
        if (tag instanceof NBTTagList) {
            try {
                NBTTagList sorted = new NBTTagList();
                for (NBTBase child : (List<NBTBase>) LIST_CONTENTS.get(tag)) sorted.appendTag(normalize(child));
                return sorted;
            } catch (IllegalAccessException error) {
                throw new IllegalStateException(error);
            }
        }
        return tag;
    }
}
