package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.util.ITooltipFlag;
import net.minecraft.item.ItemStack;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.ModContainer;
import net.minecraftforge.oredict.OreDictionary;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class LegacyStackHandle {
    private final ItemStack item;
    private final FluidStack fluid;

    public LegacyStackHandle(ItemStack item) {
        this.item = item;
        this.fluid = null;
    }

    public LegacyStackHandle(FluidStack fluid) {
        this.item = ItemStack.EMPTY;
        this.fluid = fluid;
    }

    public static LegacyStackHandle fromEntryKey(EntryKey entry) {
        FluidStack fluid = LegacyEntryKeys.toFluid(entry);
        return fluid == null ? new LegacyStackHandle(LegacyEntryKeys.toItem(entry)) : new LegacyStackHandle(fluid);
    }

    public EntryKey toEntryKey() {
        return fluid == null ? LegacyEntryKeys.fromItem(item) : LegacyEntryKeys.fromFluid(fluid);
    }

    public String displayName() {
        return fluid == null ? item.getDisplayName() : fluid.getLocalizedName();
    }

    public String modId() {
        ResourceLocation id;
        if (fluid == null) {
            id = item.getItem().getRegistryName();
        } else {
            Fluid type = fluid.getFluid();
            id = type.getBlock() == null ? null : type.getBlock().getRegistryName();
            if (id == null) id = type.getStill(fluid);
        }
        return id == null ? "" : id.getNamespace();
    }

    public List<String> tags() {
        if (fluid != null || item.isEmpty()) return Collections.emptyList();
        List<String> names = new ArrayList<>();
        for (int id : OreDictionary.getOreIDs(item)) names.add(OreDictionary.getOreName(id));
        return names;
    }

    public List<String> tooltipLines(Minecraft minecraft) {
        if (fluid != null) return Collections.singletonList(displayName());
        return item.getTooltip(minecraft.player, minecraft.gameSettings.advancedItemTooltips
                ? ITooltipFlag.TooltipFlags.ADVANCED : ITooltipFlag.TooltipFlags.NORMAL);
    }

    public IndexEntry indexEntry(Minecraft minecraft) {
        EntryKey entry = toEntryKey();
        if (entry == null) return null;
        String id = modId();
        ModContainer mod = Loader.instance().getIndexedModList().get(id);
        String name = "minecraft".equals(id) ? "Minecraft" : mod == null ? id : mod.getName();
        return new IndexEntry(entry.identityKey(), displayName(), id, name, tags(), tooltipLines(minecraft));
    }
}
