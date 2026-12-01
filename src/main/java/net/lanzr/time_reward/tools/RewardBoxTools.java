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
    /** A curated Minecraft 1.20.1 starter package. Remaining slots are left for administrators. */
    public static int fillHonorPreset(SimpleContainer template) {
        List<ItemStack> items = new ArrayList<>();
        // All vanilla food items, including harmful foods, except suspicious stew.
        add(items, 16, Items.APPLE, Items.BREAD, Items.MELON_SLICE, Items.SWEET_BERRIES,
                Items.GLOW_BERRIES, Items.CHORUS_FRUIT, Items.DRIED_KELP, Items.COOKIE,
                Items.POTATO, Items.BAKED_POTATO, Items.POISONOUS_POTATO, Items.CARROT,
                Items.BEETROOT, Items.BEEF, Items.COOKED_BEEF, Items.PORKCHOP,
                Items.COOKED_PORKCHOP, Items.CHICKEN, Items.COOKED_CHICKEN,
                Items.MUTTON, Items.COOKED_MUTTON, Items.RABBIT, Items.COOKED_RABBIT,
                Items.COD, Items.COOKED_COD, Items.SALMON, Items.COOKED_SALMON,
                Items.TROPICAL_FISH, Items.PUFFERFISH, Items.ROTTEN_FLESH, Items.SPIDER_EYE);
        add(items, 1, Items.MUSHROOM_STEW, Items.RABBIT_STEW, Items.BEETROOT_SOUP, Items.CAKE);
        add(items, 4, Items.PUMPKIN_PIE, Items.HONEY_BOTTLE, Items.GOLDEN_CARROT);
        add(items, 2, Items.GOLDEN_APPLE);
        add(items, 1, Items.ENCHANTED_GOLDEN_APPLE);

        add(items, 1, Items.DIAMOND_HELMET, Items.DIAMOND_CHESTPLATE,
                Items.DIAMOND_LEGGINGS, Items.DIAMOND_BOOTS, Items.DIAMOND_SWORD,
                Items.DIAMOND_PICKAXE, Items.DIAMOND_AXE, Items.DIAMOND_SHOVEL, Items.DIAMOND_HOE);
        add(items, 8, Items.ANCIENT_DEBRIS, Items.NETHERITE_SCRAP);
        add(items, 2, Items.NETHERITE_INGOT);
        add(items, 1, Items.NETHERITE_UPGRADE_SMITHING_TEMPLATE,
                Items.SENTRY_ARMOR_TRIM_SMITHING_TEMPLATE, Items.DUNE_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.COAST_ARMOR_TRIM_SMITHING_TEMPLATE, Items.WILD_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.WARD_ARMOR_TRIM_SMITHING_TEMPLATE, Items.EYE_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.VEX_ARMOR_TRIM_SMITHING_TEMPLATE, Items.TIDE_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.SNOUT_ARMOR_TRIM_SMITHING_TEMPLATE, Items.RIB_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.SPIRE_ARMOR_TRIM_SMITHING_TEMPLATE, Items.WAYFINDER_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.SHAPER_ARMOR_TRIM_SMITHING_TEMPLATE, Items.SILENCE_ARMOR_TRIM_SMITHING_TEMPLATE,
                Items.RAISER_ARMOR_TRIM_SMITHING_TEMPLATE, Items.HOST_ARMOR_TRIM_SMITHING_TEMPLATE);

        add(items, 16, Items.DIAMOND, Items.EMERALD, Items.IRON_INGOT, Items.GOLD_INGOT,
                Items.COPPER_INGOT, Items.REDSTONE, Items.LAPIS_LAZULI, Items.QUARTZ,
                Items.AMETHYST_SHARD, Items.PRISMARINE_SHARD, Items.ENDER_PEARL,
                Items.BLAZE_ROD, Items.GUNPOWDER, Items.LEATHER, Items.STRING);
        add(items, 32, Items.OAK_LOG, Items.SPRUCE_LOG, Items.COBBLESTONE,
                Items.GLASS, Items.TORCH, Items.ARROW, Items.FIREWORK_ROCKET);
        add(items, 1, Items.SHIELD, Items.BOW, Items.CROSSBOW, Items.FISHING_ROD,
                Items.SHEARS, Items.FLINT_AND_STEEL, Items.BUCKET, Items.WATER_BUCKET,
                Items.LAVA_BUCKET, Items.MILK_BUCKET, Items.COMPASS, Items.CLOCK,
                Items.SADDLE, Items.NAME_TAG, Items.LEAD, Items.ENDER_CHEST,
                Items.CRAFTING_TABLE, Items.FURNACE, Items.ANVIL, Items.SMITHING_TABLE,
                Items.ENCHANTING_TABLE, Items.BOOKSHELF, Items.WHITE_BED, Items.TOTEM_OF_UNDYING);
        if (items.size() > template.getContainerSize()) throw new IllegalStateException("Honor preset exceeds capacity");
        template.clearContent();
        for (int slot = 0; slot < items.size(); slot++) template.setItem(slot, items.get(slot));
        return items.size();
    }

    private static void add(List<ItemStack> items, int amount, Item... types) {
        for (Item item : types) items.add(new ItemStack(item, Math.min(amount, item.getMaxStackSize())));
    }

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
