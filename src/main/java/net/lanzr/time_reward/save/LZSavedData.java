package net.lanzr.time_reward.save;

import net.lanzr.time_reward.TimeReward;
import net.lanzr.time_reward.tools.RewardBoxTools;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.UUID;

public class LZSavedData extends SavedData {
    public static LZSavedData INSTANCE;
    public static final int CONTAINER_SIZE = 900;
    public static final int HONOR_CONTAINER_SIZE = 45;
    public static final int SLOTS_PER_LEVEL = 10;
    public static final int DAYS_PER_LEVEL = 30;
    public static final String SAVE_DATA_NAME = "timeReward-SavedData";

    private static final String TAG_ITEMS = "Items";
    private static final String TAG_REWARD_SLOTS = "RewardSlots";
    private static final String TAG_HONOR_SLOTS = "HonorRewardSlots";
    private static final String TAG_HONOR_PRESET_INITIALIZED = "HonorPresetInitialized";
    private static final String TAG_REDNOTE_DRAWS = "RednoteDraws";
    private static final String TAG_REWARD_ENABLED = "Records";

    public static final Factory<LZSavedData> FACTORY = new Factory<>(LZSavedData::new, LZSavedData::new);

    private final SimpleContainer rewardBox = new SimpleContainer(CONTAINER_SIZE);
    private final SimpleContainer honorRewardBox = new SimpleContainer(HONOR_CONTAINER_SIZE);
    private final ListTag honorOverflow = new ListTag();
    private final CompoundTag rednoteDraws;
    private boolean rednoteEnabled;
    private boolean honorPresetInitialized;

    public LZSavedData() {
        this.rednoteDraws = new CompoundTag();
        rewardBox.addListener(container -> setDirty());
        honorRewardBox.addListener(container -> setDirty());
    }

    private LZSavedData(CompoundTag nbt, HolderLookup.Provider registries) {
        this();
        this.rednoteDraws.merge(nbt.getCompound(TAG_REDNOTE_DRAWS));
        this.rednoteEnabled = nbt.getBoolean(TAG_REWARD_ENABLED);
        if (nbt.contains(TAG_REWARD_SLOTS, Tag.TAG_LIST)) {
            loadSlots(nbt.getList(TAG_REWARD_SLOTS, Tag.TAG_COMPOUND), rewardBox, registries);
        } else {
            // The original 1.21 branch used SimpleContainer's unindexed item list.
            ListTag items = nbt.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
            for (int i = 0; i < items.size(); i++) {
                rewardBox.addItem(readTemplateItem(items.getCompound(i), registries));
            }
        }

        ListTag honorSlots = nbt.getList(TAG_HONOR_SLOTS, Tag.TAG_COMPOUND);
        loadSlots(honorSlots, honorRewardBox, registries);
        this.honorPresetInitialized = nbt.getBoolean(TAG_HONOR_PRESET_INITIALIZED) || !honorSlots.isEmpty();
    }

    private void loadSlots(ListTag slots, SimpleContainer container, HolderLookup.Provider registries) {
        for (int i = 0; i < slots.size(); i++) {
            CompoundTag entry = slots.getCompound(i);
            int slot = entry.getInt("Slot");
            if (slot >= 0 && slot < container.getContainerSize()) {
                container.setItem(slot, readTemplateItem(entry, registries));
            } else if (container == honorRewardBox && slot >= container.getContainerSize()) {
                honorOverflow.add(entry.copy());
            }
        }
    }

    private static ItemStack readTemplateItem(CompoundTag entry, HolderLookup.Provider registries) {
        try {
            return RewardItemData.read(entry, registries);
        } catch (RuntimeException error) {
            TimeReward.LOGGER.warn("Cannot load reward template item {}", entry.getString("id"), error);
            return ItemStack.EMPTY;
        }
    }

    public void initializeHonorPreset(HolderLookup.Provider registries) {
        if (!honorPresetInitialized) {
            RewardBoxTools.fillHonorPreset(honorRewardBox, registries);
            honorPresetInitialized = true;
            setDirty();
        }
    }

    public boolean isRednoteEnabled() {
        return rednoteEnabled;
    }

    public void setRednoteEnabled(boolean enabled) {
        if (rednoteEnabled != enabled) {
            rednoteEnabled = enabled;
            setDirty();
        }
    }

    public long getRednoteDraws(UUID playerId) {
        return rednoteDraws.getLong(playerId.toString());
    }

    public void recordRednoteDraw(UUID playerId) {
        rednoteDraws.putLong(playerId.toString(), getRednoteDraws(playerId) + 1);
        setDirty();
    }

    public void resetRednoteDraws(UUID playerId) {
        String key = playerId.toString();
        if (rednoteDraws.contains(key)) {
            rednoteDraws.remove(key);
            setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag nbt, HolderLookup.Provider registries) {
        ListTag rewardSlots = new ListTag();
        saveSlots(rewardSlots, rewardBox, registries);
        nbt.put(TAG_REWARD_SLOTS, rewardSlots);

        ListTag honorSlots = honorOverflow.copy();
        saveSlots(honorSlots, honorRewardBox, registries);
        nbt.put(TAG_HONOR_SLOTS, honorSlots);
        nbt.putBoolean(TAG_HONOR_PRESET_INITIALIZED, honorPresetInitialized);
        nbt.putBoolean(TAG_REWARD_ENABLED, rednoteEnabled);
        nbt.put(TAG_REDNOTE_DRAWS, rednoteDraws.copy());
        return nbt;
    }

    private static void saveSlots(ListTag slots, SimpleContainer container, HolderLookup.Provider registries) {
        for (int slot = 0; slot < container.getContainerSize(); slot++) {
            ItemStack stack = container.getItem(slot);
            if (!stack.isEmpty()) {
                CompoundTag entry = RewardItemData.write(stack, registries);
                entry.putInt("Slot", slot);
                slots.add(entry);
            }
        }
    }

    public static void setInstance(LZSavedData instance) {
        INSTANCE = instance;
    }

    public static SimpleContainer getRewardBox() {
        return INSTANCE.rewardBox;
    }

    public static SimpleContainer getHonorRewardBox() {
        return INSTANCE.honorRewardBox;
    }
}
