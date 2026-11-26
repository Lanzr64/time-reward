package net.lanzr.time_reward.tools;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.lanzr.time_reward.save.LZSavedData;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public class RewardBoxTools {
    public static int presetReward(FeatureFlagSet enabledFeatures) {
        List<Item> items = new ArrayList<>(ForgeRegistries.ITEMS.getValues());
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
