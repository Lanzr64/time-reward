package net.lanzr.time_reward.container;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;

/** Identifies the player's honor inventory so it can be closed when rewards are disabled. */
public class HonorRewardMenu extends PaginationContainer {
    public HonorRewardMenu(int id, Inventory inventory, Container rewards) {
        super(id, inventory, rewards);
    }
}
