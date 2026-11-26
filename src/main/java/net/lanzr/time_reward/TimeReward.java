package net.lanzr.time_reward;

import com.mojang.logging.LogUtils;
import java.util.Objects;
import net.lanzr.time_reward.api.PlayerCommentTools;
import net.lanzr.time_reward.container.RednoteMenu;
import net.lanzr.time_reward.save.LZSavedData;
import net.lanzr.time_reward.save.PlayerRewardManager;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStartedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.IExtensionPoint;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import org.slf4j.Logger;

@Mod(value="time_reward")
public class TimeReward {
    public static final String MODID = "time_reward";
    public static final Logger LOGGER = LogUtils.getLogger();

    public TimeReward() {
        ModLoadingContext.get().registerExtensionPoint(IExtensionPoint.DisplayTest.class, () -> new IExtensionPoint.DisplayTest(() -> "OHNOES\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31\ud83d\ude31", (a, b) -> true));
        MinecraftForge.EVENT_BUS.register((Object)this);
    }

    @SubscribeEvent
    public void onServerStarted(ServerStartedEvent event) {
        ServerLevel world = Objects.requireNonNull(event.getServer().getLevel(Level.OVERWORLD), "Overworld must exist when server starts");
        LZSavedData worldData = (LZSavedData)world.getDataStorage().computeIfAbsent(LZSavedData::new, LZSavedData::new, "timeReward-SavedData");
        LZSavedData.setInstance(worldData);
        PlayerRewardManager.initPath(world);
        PlayerCommentTools.init();
    }

    @SubscribeEvent
    public void onPlayerLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && player.containerMenu instanceof RednoteMenu) {
            player.doCloseContainer();
        }
    }
}
