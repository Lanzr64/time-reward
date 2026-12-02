package net.lanzr.time_reward.save;

import com.mojang.serialization.Dynamic;
import net.minecraft.SharedConstants;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.item.ItemStack;

final class RewardItemData {
    private static final int MINECRAFT_1_20_1_DATA_VERSION = 3465;

    private RewardItemData() {
    }

    static ItemStack read(CompoundTag tag, HolderLookup.Provider registries) {
        if (tag.contains("Count")) {
            int version = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            tag = (CompoundTag) DataFixers.getDataFixer().update(References.ITEM_STACK,
                    new Dynamic<>(NbtOps.INSTANCE, tag), MINECRAFT_1_20_1_DATA_VERSION, version).getValue();
        }
        return ItemStack.parse(registries, tag)
                .orElseThrow(() -> new IllegalStateException("Cannot decode reward item"));
    }

    static CompoundTag write(ItemStack stack, HolderLookup.Provider registries) {
        return (CompoundTag) stack.save(registries);
    }
}
