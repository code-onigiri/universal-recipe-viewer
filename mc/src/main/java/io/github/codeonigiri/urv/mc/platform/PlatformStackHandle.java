package io.github.codeonigiri.urv.mc.platform;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import io.github.codeonigiri.urv.ir.EntryKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.StringTagVisitor;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

import java.util.List;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?} elif forge {
/*import net.minecraftforge.fml.ModList;
*///?} elif neoforge {
/*import net.neoforged.fml.ModList;
*///?}

public final class PlatformStackHandle {
    private final ItemStack stack;

    public PlatformStackHandle(ItemStack stack) {
        this.stack = stack;
    }

    public boolean hasMetadata() {
        //? if >=1.21 {
        return !stack.getComponentsPatch().isEmpty();
        //?} else {
        /*return stack.hasTag();
        *///?}
    }

    public EntryKey toEntryKey(Minecraft minecraft) {
        return toEntryKey(minecraft.level == null ? null : minecraft.level.registryAccess());
    }

    EntryKey toEntryKey(RegistryAccess registries) {
        return toEntryKey(registries, false);
    }

    public EntryKey toConcreteEntryKey(Minecraft minecraft) {
        return toConcreteEntryKey(minecraft.level == null ? null : minecraft.level.registryAccess());
    }

    EntryKey toConcreteEntryKey(RegistryAccess registries) {
        return toEntryKey(registries, true);
    }

    private EntryKey toEntryKey(RegistryAccess registries, boolean concrete) {
        ResourceLocation id = BuiltInRegistries.ITEM.getKey(stack.getItem());
        String metadata = null;
        //? if >=1.21 {
        if (registries != null && (hasMetadata() || concrete && stack.is(Items.FIREWORK_ROCKET))) {
            metadata = new StringTagVisitor().visit(stack.copyWithCount(1).save(registries));
        }
        //?} else {
        /*if (hasMetadata()) metadata = new StringTagVisitor().visit(stack.getTag());
        *///?}
        return new EntryKey(EntryKey.Type.ITEM, id.toString(), metadata, stack.getCount(), 1);
    }

    public static ItemStack fromEntryKey(EntryKey key, Minecraft minecraft) {
        return fromEntryKey(key, minecraft.level == null ? null : minecraft.level.registryAccess());
    }

    static ItemStack fromEntryKey(EntryKey key, RegistryAccess registries) {
        if (key.getType() != EntryKey.Type.ITEM || key.getAmount() <= 0) return ItemStack.EMPTY;
        ResourceLocation id = ResourceLocation.tryParse(key.getId());
        if (id == null || !BuiltInRegistries.ITEM.containsKey(id)) return ItemStack.EMPTY;
        int count = (int) Math.min(key.getAmount(), Integer.MAX_VALUE);
        ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.get(id), count);
        if (key.getCanonicalTagHash() != null) {
            try {
                var tag = TagParser.parseTag(key.getCanonicalTagHash());
                //? if >=1.21 {
                if (registries == null) return ItemStack.EMPTY;
                stack = ItemStack.parse(registries, tag).orElse(ItemStack.EMPTY);
                if (!stack.is(BuiltInRegistries.ITEM.get(id))) return ItemStack.EMPTY;
                stack.setCount(count);
                //?} else {
                /*stack.setTag(tag);
                *///?}
            } catch (CommandSyntaxException ignored) {
                return ItemStack.EMPTY;
            }
        }
        return stack;
    }

    public String displayName() {
        return stack.getHoverName().getString();
    }

    public String modId() {
        return BuiltInRegistries.ITEM.getKey(stack.getItem()).getNamespace();
    }

    public String modName() {
        String id = modId();
        if (id.equals("minecraft")) return "Minecraft";
        //? if fabric {
        return FabricLoader.getInstance().getModContainer(id).map(mod -> mod.getMetadata().getName()).orElse(id);
        //?} else {
        /*return ModList.get().getModContainerById(id).map(mod -> mod.getModInfo().getDisplayName()).orElse(id);
        *///?}
    }

    public List<String> tags() {
        return stack.getTags().map(tag -> tag.location().toString()).sorted().toList();
    }

    public List<String> tooltipLines(Minecraft minecraft) {
        return Screen.getTooltipFromItem(minecraft, stack).stream().map(Component::getString).toList();
    }
}
