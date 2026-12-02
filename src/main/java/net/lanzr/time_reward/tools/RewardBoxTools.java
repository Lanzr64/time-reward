package net.lanzr.time_reward.tools;

import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.lanzr.time_reward.save.LZSavedData;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantments;

public class RewardBoxTools {
    public static int fillHonorPreset(SimpleContainer template, HolderLookup.Provider registries) {
        var enchantments = registries.lookupOrThrow(Registries.ENCHANTMENT);
        ItemStack sword = new ItemStack(Items.DIAMOND_SWORD);
        sword.enchant(enchantments.getOrThrow(Enchantments.LOOTING), 5);
        ItemStack pickaxe = new ItemStack(Items.DIAMOND_PICKAXE);
        pickaxe.enchant(enchantments.getOrThrow(Enchantments.FORTUNE), 5);

        List<ItemStack> items = List.of(
                new ItemStack(Items.DIAMOND_HELMET), new ItemStack(Items.DIAMOND_CHESTPLATE),
                new ItemStack(Items.DIAMOND_LEGGINGS), new ItemStack(Items.DIAMOND_BOOTS),
                sword, pickaxe, new ItemStack(Items.DIAMOND_AXE),
                new ItemStack(Items.DIAMOND_SHOVEL), new ItemStack(Items.DIAMOND_HOE),
                new ItemStack(Items.COOKED_CHICKEN, 64), new ItemStack(Items.COOKED_CHICKEN, 64),
                new ItemStack(Items.IRON_INGOT, 64), new ItemStack(Items.DIAMOND, 64),
                new ItemStack(Items.COAL, 64));
        if (items.size() > template.getContainerSize()) {
            throw new IllegalStateException("Honor preset exceeds capacity");
        }
        template.clearContent();
        for (int slot = 0; slot < items.size(); slot++) template.setItem(slot, items.get(slot));
        return items.size();
    }

    public static int presetReward(FeatureFlagSet enabledFeatures) {
        List<Item> items = new ArrayList<>(BuiltInRegistries.ITEM.stream().toList());
        items.removeIf(item -> item == Items.AIR || !item.isEnabled(enabledFeatures));
        if (items.isEmpty()) {
            return 0;
        }

        Collections.shuffle(items);
        SimpleContainer template = LZSavedData.getRewardBox();
        int slotCount = template.getContainerSize();
        for (int slot = 0; slot < slotCount; slot++) {
            ItemStack stack = new ItemStack(items.get(slot % items.size()));
            stack.setCount(Math.max(1, stack.getMaxStackSize() / 4));
            template.setItem(slot, stack);
        }
        return slotCount;
    }

    public static boolean drawTemplateRewards(SimpleContainer prizes) {
        SimpleContainer template = LZSavedData.getRewardBox();
        List<ItemStack> rewards = new ArrayList<>();
        for (int slot = 0; slot < template.getContainerSize(); slot++) {
            ItemStack stack = template.getItem(slot);
            if (!stack.isEmpty()) {
                rewards.add(stack);
            }
        }
        if (rewards.isEmpty()) {
            return false;
        }

        Collections.shuffle(rewards);
        for (int slot = 0; slot < prizes.getContainerSize(); slot++) {
            prizes.setItem(slot, rewards.get(slot % rewards.size()).copy());
        }
        return true;
    }

    public static int cleanReward() {
        SimpleContainer container = LZSavedData.getRewardBox();
        container.clearContent();
        container.setChanged();
        return 0;
    }
}
