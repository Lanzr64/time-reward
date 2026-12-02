package net.lanzr.time_reward.save;

import net.lanzr.time_reward.TimeReward;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Optional;
import java.util.UUID;

public class PlayerRewardManager {
    private static Path playerRewardsPath = Path.of("lzFiles", "player-rewards");
    private static Path honorRewardsPath = Path.of("lzFiles", "player-honor-rewards");
    private static final String TAG_ITEMS = "Items";
    private static final String TAG_LEVEL = "Level";
    private static final String TAG_VERSION = "Version";
    private static final String TAG_CONTAINER_SIZE = "ContainerSize";
    private static final int DATA_VERSION = 2;
    private static final Object FILE_LOCK = new Object();

    public static void initPath(ServerLevel level) {
        Path dataPath = level.getServer().getWorldPath(LevelResource.ROOT).resolve("lzFiles");
        playerRewardsPath = dataPath.resolve("player-rewards");
        honorRewardsPath = dataPath.resolve("player-honor-rewards");
    }

    public static SimpleContainer loadOrCreate(UUID playerId, int size, SimpleContainer template,
                                               HolderLookup.Provider registries) {
        return loadOrCreate(playerRewardsPath, playerId, size, template, registries);
    }

    public static SimpleContainer loadOrCreateHonor(UUID playerId, int size, SimpleContainer template,
                                                    HolderLookup.Provider registries) {
        return loadOrCreate(honorRewardsPath, playerId, size, template, registries);
    }

    private static SimpleContainer loadOrCreate(Path directory, UUID playerId, int size,
                                                SimpleContainer template, HolderLookup.Provider registries) {
        synchronized (FILE_LOCK) {
            Path file = directory.resolve(playerId + ".dat");
            try {
                CompoundTag data = Files.notExists(file) ? null : read(file);
                int oldSize = data == null ? 0 : getContainerSize(data, file);
                SimpleContainer rewards = new SimpleContainer(size);
                if (data != null) {
                    readItems(data, rewards, registries);
                }
                if (data == null || oldSize != size) {
                    for (int slot = oldSize; slot < size; slot++) {
                        rewards.setItem(slot, template.getItem(slot).copy());
                    }
                    int oldLevel = data == null ? 0 : data.getInt(TAG_LEVEL);
                    int level = Math.max(oldLevel, Math.min(size / LZSavedData.SLOTS_PER_LEVEL, 60));
                    save(directory, playerId, rewards, registries, level);
                }
                return rewards;
            } catch (IOException error) {
                throw new UncheckedIOException("Cannot read reward data for " + playerId, error);
            }
        }
    }

    private static void readItems(CompoundTag data, SimpleContainer rewards, HolderLookup.Provider registries) {
        ListTag items = data.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
        for (int i = 0; i < items.size(); i++) {
            CompoundTag entry = items.getCompound(i);
            if (!entry.contains("Item", Tag.TAG_COMPOUND)) {
                continue;
            }
            int slot = entry.getInt("Slot");
            ItemStack stack = RewardItemData.read(entry.getCompound("Item"), registries);
            if (!stack.isEmpty()) {
                if (slot < 0 || slot >= rewards.getContainerSize()) {
                    throw new IllegalStateException("Occupied reward slot outside the container: " + slot);
                }
                rewards.setItem(slot, stack);
            }
        }
    }

    public static void save(UUID playerId, SimpleContainer rewards, HolderLookup.Provider registries, int level) {
        save(playerRewardsPath, playerId, rewards, registries, level);
    }

    public static void saveHonor(UUID playerId, SimpleContainer rewards, HolderLookup.Provider registries) {
        save(honorRewardsPath, playerId, rewards, registries, -1);
    }

    private static void save(Path directory, UUID playerId, SimpleContainer rewards,
                             HolderLookup.Provider registries, int level) {
        synchronized (FILE_LOCK) {
            Path file = directory.resolve(playerId + ".dat");
            Path temp = directory.resolve(playerId + ".tmp");
            try {
                Files.createDirectories(directory);
                CompoundTag data = new CompoundTag();
                data.putInt(TAG_VERSION, DATA_VERSION);
                data.putInt(TAG_LEVEL, level < 0 ? Math.max(0, getStoredLevel(directory, playerId)) : level);
                data.putInt(TAG_CONTAINER_SIZE, rewards.getContainerSize());
                ListTag items = new ListTag();
                for (int slot = 0; slot < rewards.getContainerSize(); slot++) {
                    CompoundTag entry = new CompoundTag();
                    entry.putInt("Slot", slot);
                    ItemStack stack = rewards.getItem(slot);
                    if (!stack.isEmpty()) {
                        entry.put("Item", RewardItemData.write(stack, registries));
                    }
                    items.add(entry);
                }
                data.put(TAG_ITEMS, items);
                NbtIo.writeCompressed(data, temp);
                Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException error) {
                throw new UncheckedIOException("Cannot save reward data for " + playerId, error);
            }
        }
    }

    public static int getStoredLevel(UUID playerId) {
        return getStoredLevel(playerRewardsPath, playerId);
    }

    private static int getStoredLevel(Path directory, UUID playerId) {
        synchronized (FILE_LOCK) {
            Path file = directory.resolve(playerId + ".dat");
            try {
                return Files.notExists(file) ? -1 : read(file).getInt(TAG_LEVEL);
            } catch (IOException error) {
                TimeReward.LOGGER.error("Cannot read reward level for {}", playerId, error);
                return -1;
            }
        }
    }

    public static Optional<SimpleContainer> loadExisting(UUID playerId, HolderLookup.Provider registries) {
        return loadExisting(playerRewardsPath, playerId, registries);
    }

    public static Optional<SimpleContainer> loadExistingHonor(UUID playerId, HolderLookup.Provider registries) {
        return loadExisting(honorRewardsPath, playerId, registries);
    }

    private static Optional<SimpleContainer> loadExisting(Path directory, UUID playerId,
                                                          HolderLookup.Provider registries) {
        synchronized (FILE_LOCK) {
            Path file = directory.resolve(playerId + ".dat");
            if (!Files.isRegularFile(file)) {
                return Optional.empty();
            }
            try {
                CompoundTag data = read(file);
                SimpleContainer snapshot = new SimpleContainer(getContainerSize(data, file));
                readItems(data, snapshot, registries);
                return Optional.of(snapshot);
            } catch (IOException | RuntimeException error) {
                TimeReward.LOGGER.error("Cannot inspect reward data for {}", playerId, error);
                return Optional.empty();
            }
        }
    }

    private static CompoundTag read(Path file) throws IOException {
        return NbtIo.readCompressed(file, NbtAccounter.create(32L * 1024 * 1024));
    }

    private static int getContainerSize(CompoundTag data, Path file) {
        int size = data.getInt(TAG_CONTAINER_SIZE);
        if (!data.contains(TAG_CONTAINER_SIZE, Tag.TAG_INT) || size < 0 || size > 10_000) {
            throw new IllegalStateException("Invalid reward container size in " + file);
        }
        return size;
    }

    public static boolean reset(UUID playerId) {
        synchronized (FILE_LOCK) {
            try {
                Files.deleteIfExists(playerRewardsPath.resolve(playerId + ".tmp"));
                Files.deleteIfExists(honorRewardsPath.resolve(playerId + ".tmp"));
                Files.deleteIfExists(playerRewardsPath.resolve(playerId + ".dat"));
                Files.deleteIfExists(honorRewardsPath.resolve(playerId + ".dat"));
                return true;
            } catch (IOException error) {
                TimeReward.LOGGER.error("Cannot reset reward data for {}", playerId, error);
                return false;
            }
        }
    }
}
