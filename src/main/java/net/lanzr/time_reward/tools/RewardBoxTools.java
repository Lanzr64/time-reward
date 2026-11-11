package net.lanzr.time_reward.tools;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.lanzr.time_reward.save.LZSavedData;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

public class RewardBoxTools {
    public static int presetReward() {
        List<Item> items = new ArrayList<>(ForgeRegistries.ITEMS.getValues());
        items.remove(Items.AIR);
        if (items.isEmpty()) {
            return 0;
        }

        SimpleContainer container = LZSavedData.getRewardBox();
        Collections.shuffle(items);
        int slotCount = container.getContainerSize();
        for (int slot = 0; slot < slotCount; slot++) {
            ItemStack stack = new ItemStack(items.get(slot % items.size()));
            stack.setCount(Math.max(1, stack.getMaxStackSize() / 4));
            container.setItem(slot, stack);
        }
        return slotCount;
    }

    public static int cleanReward() {
        SimpleContainer container = LZSavedData.getRewardBox();
        container.clearContent();
        container.setChanged();
        return 0;
    }
}
