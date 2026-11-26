package net.lanzr.time_reward.container;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

public final class RednoteMenu extends ChestMenu {
    public static final int ROWS = 3;
    public static final int SLOT_COUNT = ROWS * 9;

    private final SimpleContainer prizes;

    public RednoteMenu(int id, Inventory inventory, SimpleContainer prizes) {
        super(MenuType.GENERIC_9x3, id, inventory, prizes, ROWS);
        this.prizes = prizes;
    }

    @Override
    public void clicked(int slot, int button, ClickType clickType, Player player) {
        // The chest is a preview. All prizes are delivered when it closes.
    }

    @Override
    public ItemStack quickMoveStack(Player player, int slot) {
        return ItemStack.EMPTY;
    }

    @Override
    public boolean stillValid(Player player) {
        return player.isAlive();
    }

    @Override
    public void removed(Player player) {
        super.removed(player);
        if (player instanceof ServerPlayer serverPlayer) {
            for (int slot = 0; slot < prizes.getContainerSize(); slot++) {
                ItemStack prize = prizes.removeItemNoUpdate(slot);
                if (!prize.isEmpty()) {
                    serverPlayer.spawnAtLocation(prize);
                }
            }
        }
    }
}
