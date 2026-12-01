package net.lanzr.time_reward.save;

import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.FileAttribute;
import java.util.UUID;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;

public class PlayerRewardManager {
    private static Path playerRewardsPath = Paths.get("lzFiles", "player-rewards");
    private static Path honorRewardsPath = Paths.get("lzFiles", "player-honor-rewards");
    private static final String TAG_ITEMS = "Items";
    private static final String TAG_LEVEL = "Level";
    private static final String TAG_VERSION = "Version";
    private static final String TAG_CONTAINER_SIZE = "ContainerSize";
    private static final int DATA_VERSION = 2;
    private static final Object FILE_LOCK = new Object();

    public static void initPath(ServerLevel level) {
        playerRewardsPath = level.getServer().getWorldPath(LevelResource.ROOT).resolve("lzFiles/player-rewards");
        honorRewardsPath = level.getServer().getWorldPath(LevelResource.ROOT).resolve("lzFiles/player-honor-rewards");
    }

    private static Path getPath() {
        return playerRewardsPath;
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static SimpleContainer loadOrCreate(UUID playerUuid, int expectedSize, SimpleContainer adminPool) {
        return loadOrCreate(playerUuid, expectedSize, adminPool, playerRewardsPath);
    }

    public static SimpleContainer loadOrCreateHonor(UUID playerUuid, int expectedSize, SimpleContainer adminPool) {
        return loadOrCreate(playerUuid, expectedSize, adminPool, honorRewardsPath);
    }

    private static SimpleContainer loadOrCreate(UUID playerUuid, int expectedSize, SimpleContainer adminPool, Path rewardsPath) {
        try {
            Files.createDirectories(rewardsPath, new FileAttribute[0]);
        }
        catch (IOException e) {
            throw new UncheckedIOException("Cannot create reward directory", e);
        }
        Path file = rewardsPath.resolve(playerUuid.toString() + ".dat");
        Object object = FILE_LOCK;
        synchronized (object) {
            boolean fileExists = Files.exists(file, new LinkOption[0]);
            long fileSize = 0L;
            if (fileExists) {
                try {
                    fileSize = Files.size(file);
                }
                catch (IOException iOException) {
                    throw new UncheckedIOException("Cannot inspect reward data", iOException);
                }
            }
            if (fileExists && fileSize == 0L) {
                throw new IllegalStateException("Reward data file is empty: " + file);
            }
            System.out.println("[PlayerRewardManager] loadOrCreate: file=" + String.valueOf(file) + " exists=" + fileExists + " size=" + fileSize + " expectedSize=" + expectedSize);
            if (fileExists && fileSize > 0L) {
                try {
                    CompoundTag data = NbtIo.readCompressed((File)file.toFile());
                    ListTag loadedList = data.getList(TAG_ITEMS, 10);
                    int savedContainerSize = data.getInt(TAG_CONTAINER_SIZE);
                    int savedLevel = data.getInt(TAG_LEVEL);
                    if (savedContainerSize <= 0 || savedContainerSize > 10000) {
                        throw new IllegalStateException("Invalid reward container size in " + file);
                    }
                    System.out.println("[PlayerRewardManager] loadOrCreate: loaded " + loadedList.size() + " slot entries, savedSize=" + savedContainerSize + " expectedSize=" + expectedSize + " level=" + savedLevel);
                    if (savedContainerSize < expectedSize) {
                        int currentLevel = Math.min(expectedSize / 10, 60);
                        SimpleContainer newContainer = new SimpleContainer(expectedSize);
                        for (int j = 0; j < loadedList.size(); ++j) {
                            CompoundTag slotTag = loadedList.getCompound(j);
                            int slotIdx = slotTag.getInt("Slot");
                            if (slotIdx >= expectedSize || !slotTag.contains("Item", 10)) continue;
                            newContainer.setItem(slotIdx, ItemStack.of((CompoundTag)slotTag.getCompound("Item")));
                        }
                        for (int i = savedContainerSize; i < expectedSize; ++i) {
                            newContainer.setItem(i, adminPool.getItem(i).copy());
                        }
                        save(playerUuid, newContainer, Math.max(savedLevel, currentLevel), rewardsPath);
                        return newContainer;
                    }
                    if (savedContainerSize > expectedSize) {
                        for (int j = 0; j < loadedList.size(); j++) {
                            CompoundTag slotTag = loadedList.getCompound(j);
                            if (slotTag.getInt("Slot") >= expectedSize && slotTag.contains("Item", Tag.TAG_COMPOUND)
                                    && !ItemStack.of(slotTag.getCompound("Item")).isEmpty()) {
                                throw new IllegalStateException("Reward inventory contains items beyond the new size: " + file);
                            }
                        }
                        int newLevel = Math.min(expectedSize / 10, 60);
                        SimpleContainer newContainer = new SimpleContainer(expectedSize);
                        for (int j = 0; j < loadedList.size(); ++j) {
                            CompoundTag slotTag = loadedList.getCompound(j);
                            int slotIdx = slotTag.getInt("Slot");
                            if (slotIdx >= expectedSize || !slotTag.contains("Item", 10)) continue;
                            newContainer.setItem(slotIdx, ItemStack.of((CompoundTag)slotTag.getCompound("Item")));
                        }
                        save(playerUuid, newContainer, Math.max(savedLevel, newLevel), rewardsPath);
                        return newContainer;
                    }
                    SimpleContainer container = new SimpleContainer(expectedSize);
                    for (int j = 0; j < loadedList.size(); ++j) {
                        CompoundTag slotTag = loadedList.getCompound(j);
                        int slotIdx = slotTag.getInt("Slot");
                        if (slotIdx >= expectedSize || !slotTag.contains("Item", 10)) continue;
                        container.setItem(slotIdx, ItemStack.of((CompoundTag)slotTag.getCompound("Item")));
                    }
                    return container;
                }
                catch (IOException e) {
                    throw new UncheckedIOException("Cannot read reward data for " + playerUuid, e);
                }
            }
        }
        SimpleContainer container = new SimpleContainer(expectedSize);
        for (int i = 0; i < expectedSize; ++i) {
            container.setItem(i, adminPool.getItem(i).copy());
        }
        save(playerUuid, container, Math.min(expectedSize / 10, 60), rewardsPath);
        return container;
    }

    public static void save(UUID playerUuid, SimpleContainer container) {
        PlayerRewardManager.save(playerUuid, container, -1);
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static void save(UUID playerUuid, SimpleContainer container, int level) {
        save(playerUuid, container, level, playerRewardsPath);
    }

    public static void saveHonor(UUID playerUuid, SimpleContainer container) {
        save(playerUuid, container, -1, honorRewardsPath);
    }

    private static void save(UUID playerUuid, SimpleContainer container, int level, Path rewardsPath) {
        Object object = FILE_LOCK;
        synchronized (object) {
            Path file = rewardsPath.resolve(playerUuid.toString() + ".dat");
            Path tempFile = rewardsPath.resolve(playerUuid.toString() + ".tmp");
            try {
                Files.createDirectories(rewardsPath, new FileAttribute[0]);
                int saveLevel = level;
                if (saveLevel < 0 && (saveLevel = getStoredLevel(playerUuid, rewardsPath)) < 0) {
                    saveLevel = 0;
                }
                CompoundTag data = new CompoundTag();
                data.putInt(TAG_VERSION, 2);
                data.putInt(TAG_LEVEL, saveLevel);
                ListTag fullList = new ListTag();
                for (int i = 0; i < container.getContainerSize(); ++i) {
                    CompoundTag slotTag = new CompoundTag();
                    slotTag.putInt("Slot", i);
                    ItemStack stack = container.getItem(i);
                    if (!stack.isEmpty()) {
                        slotTag.put("Item", (Tag)stack.save(new CompoundTag()));
                    }
                    fullList.add(slotTag);
                }
                data.putInt(TAG_CONTAINER_SIZE, container.getContainerSize());
                System.out.println("[PlayerRewardManager] customSave: containerSize=" + container.getContainerSize() + " savedSlots=" + fullList.size() + " level=" + saveLevel);
                data.put(TAG_ITEMS, (Tag)fullList);
                NbtIo.writeCompressed((CompoundTag)data, (File)tempFile.toFile());
                Files.move(tempFile, file, StandardCopyOption.REPLACE_EXISTING);
                System.out.println("[PlayerRewardManager] Saved reward data for " + String.valueOf(playerUuid) + " (size=" + container.getContainerSize() + ", level=" + saveLevel + ")");
            }
            catch (IOException e) {
                throw new UncheckedIOException("Cannot save reward data for " + playerUuid, e);
            }
        }
    }

    /*
     * WARNING - Removed try catching itself - possible behaviour change.
     */
    public static int getStoredLevel(UUID playerUuid) {
        return getStoredLevel(playerUuid, playerRewardsPath);
    }

    private static int getStoredLevel(UUID playerUuid, Path rewardsPath) {
        Path file = rewardsPath.resolve(playerUuid.toString() + ".dat");
        Object object = FILE_LOCK;
        synchronized (object) {
            try {
                if (Files.exists(file, new LinkOption[0]) && Files.size(file) > 0L) {
                    CompoundTag data = NbtIo.readCompressed((File)file.toFile());
                    return data.getInt(TAG_LEVEL);
                }
            }
            catch (IOException e) {
                e.printStackTrace();
                return -1;
            }
            return -1;
        }
    }

    /** Read an existing reward inventory without creating or modifying it. */
    public static Optional<SimpleContainer> loadExisting(UUID playerUuid) {
        return loadExisting(playerUuid, playerRewardsPath);
    }

    public static Optional<SimpleContainer> loadExistingHonor(UUID playerUuid) {
        return loadExisting(playerUuid, honorRewardsPath);
    }

    private static Optional<SimpleContainer> loadExisting(UUID playerUuid, Path rewardsPath) {
        synchronized (FILE_LOCK) {
            Path file = rewardsPath.resolve(playerUuid.toString() + ".dat");
            if (!Files.isRegularFile(file)) {
                return Optional.empty();
            }
            try {
                CompoundTag data = NbtIo.readCompressed(file.toFile());
                int size = data.getInt(TAG_CONTAINER_SIZE);
                if (size <= 0 || size > 10_000) {
                    return Optional.empty();
                }
                SimpleContainer snapshot = new SimpleContainer(size);
                ListTag items = data.getList(TAG_ITEMS, Tag.TAG_COMPOUND);
                for (int i = 0; i < items.size(); i++) {
                    CompoundTag slot = items.getCompound(i);
                    int index = slot.getInt("Slot");
                    if (index >= 0 && index < size && slot.contains("Item", Tag.TAG_COMPOUND)) {
                        snapshot.setItem(index, ItemStack.of(slot.getCompound("Item")));
                    }
                }
                return Optional.of(snapshot);
            } catch (IOException | RuntimeException e) {
                System.err.println("[PlayerRewardManager] ERROR reading reward data for " + playerUuid);
                e.printStackTrace();
                return Optional.empty();
            }
        }
    }

    /** Remove the player's legacy reward inventory. */
    public static boolean reset(UUID playerUuid) {
        return reset(playerUuid, playerRewardsPath);
    }

    public static boolean resetHonor(UUID playerUuid) {
        return reset(playerUuid, honorRewardsPath);
    }

    private static boolean reset(UUID playerUuid, Path rewardsPath) {
        synchronized (FILE_LOCK) {
            Path file = rewardsPath.resolve(playerUuid.toString() + ".dat");
            Path tempFile = rewardsPath.resolve(playerUuid.toString() + ".tmp");
            try {
                Files.deleteIfExists(tempFile);
                Files.deleteIfExists(file);
                return true;
            } catch (IOException e) {
                System.err.println("[PlayerRewardManager] ERROR resetting reward data for " + playerUuid);
                e.printStackTrace();
                return false;
            }
        }
    }
}
