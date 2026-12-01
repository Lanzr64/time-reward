package net.lanzr.time_reward.save;

import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.lanzr.time_reward.tools.RewardBoxTools;

public class LZSavedData
extends SavedData {
    @Nullable
    public static LZSavedData INSTANCE;
    public static final int CONTAINER_SIZE = 900;
    public static final int HONOR_CONTAINER_SIZE = 180;
    public static final int SLOTS_PER_LEVEL = 10;
    public static final String SAVE_DATA_NAME = "timeReward-SavedData";
    private static final String TAG_ITEMS = "Items";
    private static final String TAG_REWARD_SLOTS = "RewardSlots";
    private static final String TAG_HONOR_SLOTS = "HonorRewardSlots";
    private static final String TAG_HONOR_PRESET_INITIALIZED = "HonorPresetInitialized";
    private static final String TAG_REDNOTE_DRAWS = "RednoteDraws";
    private static final String TAG_REWARD_ENABLED = "Records";
    private final CompoundTag rednoteDraws;
    private final ListTag honorOverflow = new ListTag();
    private boolean rednoteEnabled;
    public final SimpleContainer rewardBox = new SimpleContainer(CONTAINER_SIZE){

        public void setChanged() {
            super.setChanged();
            if (INSTANCE != null) {
                INSTANCE.setDirty();
            }
        }
    };
    public final SimpleContainer honorRewardBox = new SimpleContainer(HONOR_CONTAINER_SIZE) {
        @Override
        public void setChanged() {
            super.setChanged();
            if (INSTANCE != null) INSTANCE.setDirty();
        }
    };

    public LZSavedData() {
        this(new CompoundTag());
    }

    public LZSavedData(CompoundTag nbt) {
        this.rednoteDraws = nbt.getCompound(TAG_REDNOTE_DRAWS).copy();
        this.rednoteEnabled = nbt.getBoolean(TAG_REWARD_ENABLED);
        if (nbt.contains(TAG_REWARD_SLOTS, Tag.TAG_LIST)) {
            ListTag slots = nbt.getList(TAG_REWARD_SLOTS, Tag.TAG_COMPOUND);
            for (int index = 0; index < slots.size(); index++) {
                CompoundTag entry = slots.getCompound(index);
                int slot = entry.getInt("Slot");
                if (slot >= 0 && slot < this.rewardBox.getContainerSize()) {
                    this.rewardBox.setItem(slot, ItemStack.of(entry));
                }
            }
        } else if (nbt.contains(TAG_ITEMS, Tag.TAG_LIST)) {
            this.rewardBox.fromTag(nbt.getList(TAG_ITEMS, Tag.TAG_COMPOUND));
        }
        ListTag honorSlots = nbt.getList(TAG_HONOR_SLOTS, Tag.TAG_COMPOUND);
        if (!nbt.getBoolean(TAG_HONOR_PRESET_INITIALIZED) && honorSlots.isEmpty()) {
            RewardBoxTools.fillHonorPreset(this.honorRewardBox);
            this.setDirty();
        } else if (!nbt.getBoolean(TAG_HONOR_PRESET_INITIALIZED)) {
            this.setDirty();
        }
        for (int index = 0; index < honorSlots.size(); index++) {
            CompoundTag entry = honorSlots.getCompound(index);
            int slot = entry.getInt("Slot");
            if (slot >= 0 && slot < this.honorRewardBox.getContainerSize()) {
                this.honorRewardBox.setItem(slot, ItemStack.of(entry));
            } else if (slot >= this.honorRewardBox.getContainerSize()) {
                this.honorOverflow.add(entry.copy());
            }
        }
    }

    public boolean isRednoteEnabled() {
        return this.rednoteEnabled;
    }

    public void setRednoteEnabled(boolean enabled) {
        if (this.rednoteEnabled != enabled) {
            this.rednoteEnabled = enabled;
            this.setDirty();
        }
    }

    public long getRednoteDraws(UUID playerId) {
        return this.rednoteDraws.getLong(playerId.toString());
    }

    public void recordRednoteDraw(UUID playerId) {
        this.rednoteDraws.putLong(playerId.toString(), this.getRednoteDraws(playerId) + 1);
        this.setDirty();
    }

    public void resetRednoteDraws(UUID playerId) {
        String key = playerId.toString();
        if (this.rednoteDraws.contains(key)) {
            this.rednoteDraws.remove(key);
            this.setDirty();
        }
    }

    @Override
    public CompoundTag save(CompoundTag nbt) {
        ListTag slots = new ListTag();
        for (int slot = 0; slot < this.rewardBox.getContainerSize(); slot++) {
            ItemStack stack = this.rewardBox.getItem(slot);
            if (!stack.isEmpty()) {
                CompoundTag entry = stack.save(new CompoundTag());
                entry.putInt("Slot", slot);
                slots.add(entry);
            }
        }
        nbt.put(TAG_REWARD_SLOTS, slots);
        ListTag honorSlots = new ListTag();
        honorSlots.addAll(this.honorOverflow.copy());
        for (int slot = 0; slot < this.honorRewardBox.getContainerSize(); slot++) {
            ItemStack stack = this.honorRewardBox.getItem(slot);
            if (!stack.isEmpty()) {
                CompoundTag entry = stack.save(new CompoundTag());
                entry.putInt("Slot", slot);
                honorSlots.add(entry);
            }
        }
        nbt.put(TAG_HONOR_SLOTS, honorSlots);
        nbt.putBoolean(TAG_HONOR_PRESET_INITIALIZED, true);
        nbt.putBoolean(TAG_REWARD_ENABLED, this.rednoteEnabled);
        nbt.put(TAG_REDNOTE_DRAWS, this.rednoteDraws.copy());
        return nbt;
    }

    public static void setInstance(LZSavedData instance) {
        INSTANCE = instance;
    }

    public static SimpleContainer getRewardBox() {
        assert (INSTANCE != null);
        return LZSavedData.INSTANCE.rewardBox;
    }

    public static SimpleContainer getHonorRewardBox() {
        assert INSTANCE != null;
        return INSTANCE.honorRewardBox;
    }
}
