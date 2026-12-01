package net.lanzr.time_reward.commands;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.lanzr.time_reward.TimeReward;
import net.lanzr.time_reward.api.CommentRewardClient;
import net.lanzr.time_reward.api.LZCommonForgeApi;
import net.lanzr.time_reward.api.RewardTag;
import net.lanzr.time_reward.container.PaginationContainer;
import net.lanzr.time_reward.container.HonorRewardMenu;
import net.lanzr.time_reward.container.RednoteMenu;
import net.lanzr.time_reward.save.LZSavedData;
import net.lanzr.time_reward.save.PlayerRewardManager;
import net.lanzr.time_reward.tools.RewardBoxTools;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraftforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

public class RewardCommand {
    private static final Set<ServerPlayer> PENDING_REWARD_LOOKUPS = ConcurrentHashMap.newKeySet();
    private static final Set<ServerPlayer> PENDING_HONOR_LOOKUPS = ConcurrentHashMap.newKeySet();

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tyj-reward")
                .executes(ctx -> cb_showURL(ctx.getSource().getPlayer()));
        root.then(Commands.literal("rednote").executes(ctx -> cb_rednote(ctx.getSource())));
        root.then(Commands.literal("honor").executes(ctx -> cb_honor(ctx.getSource())));

        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
                .requires(source -> source.hasPermission(4));
        admin.then(Commands.literal("set").executes(ctx -> cb_setReward(ctx.getSource().getPlayer())));
        admin.then(Commands.literal("sethonor").executes(ctx -> cb_setHonorReward(ctx.getSource().getPlayerOrException())));
        admin.then(Commands.literal("enable")
                .executes(ctx -> cb_enableRednote(ctx.getSource(), true))
                .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> cb_enableRednote(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled")))));
        admin.then(Commands.literal("preset").executes(ctx -> cb_presetReward(ctx.getSource())));
        admin.then(Commands.literal("presethonor").executes(ctx -> cb_presetHonor(ctx.getSource())));
        admin.then(Commands.literal("clean").executes(ctx -> cb_cleanReward(ctx.getSource().getPlayer())));
        admin.then(Commands.literal("reset")
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> cb_resetReward(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))));
        admin.then(Commands.literal("view")
                .then(Commands.argument("playerId", StringArgumentType.word())
                        .executes(ctx -> cb_viewReward(ctx.getSource(), StringArgumentType.getString(ctx, "playerId")))));
        dispatcher.register(root.then(admin));
    }

    private static int cb_showURL(@Nullable ServerPlayer player) {
        MutableComponent message = Component.literal((String)"\u6ca1\u4e8b\u5c31\u5e94\u8be5\u591a\u8bc4\u8bba\u8bc4\u8bba\u670d\u52a1\u5668\uff01");
        message = message.append((Component)Component.literal((String)"[\u70b9\u51fb\u6253\u5f00 MCMOD\u670d\u52a1\u5668\u9875\u9762]").withStyle(style -> style.withColor(LZCommonForgeApi.MsgTypes.OTHER.getmFmt()).withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://play.mcmod.cn/sv20187752.html"))));
        if (player != null) {
            player.sendSystemMessage((Component)message);
        }
        return 0;
    }

    private static int cb_setReward(ServerPlayer player) {
        final SimpleContainer container = LZSavedData.getRewardBox();
        player.openMenu(new MenuProvider(){

            public Component getDisplayName() {
                return Component.literal((String)"\u5956\u52b1\u7ba1\u7406");
            }

            public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                return new PaginationContainer(id, inv, (Container)container);
            }
        });
        return 0;
    }

    private static int cb_setHonorReward(ServerPlayer player) {
        SimpleContainer container = LZSavedData.getHonorRewardBox();
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new PaginationContainer(id, inventory, container),
                Component.literal("正版奖励管理")));
        return 1;
    }

    private static int cb_presetReward(CommandSourceStack source) {
        int slotCount = RewardBoxTools.presetReward(source.getLevel().enabledFeatures());
        if (slotCount == 0) {
            source.sendFailure(Component.literal("没有可用于填充奖励模板的物品。"));
            return 0;
        }
        source.sendSuccess(() -> Component.literal("已随机填充 " + slotCount + " 格奖励模板。"), false);
        return slotCount;
    }

    private static int cb_presetHonor(CommandSourceStack source) {
        int count = RewardBoxTools.fillHonorPreset(LZSavedData.getHonorRewardBox());
        source.sendSuccess(() -> Component.literal("正版奖励池已替换为预设（" + count + " 格），可用 sethonor 调整。"), true);
        return count;
    }

    private static int cb_enableRednote(CommandSourceStack source, boolean enabled) {
        LZSavedData.INSTANCE.setRednoteEnabled(enabled);
        if (!enabled) {
            source.getServer().getPlayerList().getPlayers().forEach(player -> {
                if (player.containerMenu instanceof HonorRewardMenu) player.closeContainer();
            });
        }
        source.sendSuccess(() -> Component.literal(enabled ? "奖励领取和评论抽奖已开启。" : "奖励领取和评论抽奖已关闭。"), true);
        return 1;
    }

    private static int cb_rednote(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!canOpenRednote(source, player)) {
            return 0;
        }
        if (!PENDING_REWARD_LOOKUPS.add(player)) {
            source.sendFailure(Component.literal("正在查询你的评论记录，请稍候。"));
            return 0;
        }

        var server = source.getServer();
        UUID playerId = player.getUUID();
        CommentRewardClient.fetchLevel(playerId).whenComplete((level, error) -> {
            if (!server.isRunning()) {
                PENDING_REWARD_LOOKUPS.remove(player);
                return;
            }
            server.execute(() -> {
                PENDING_REWARD_LOOKUPS.remove(player);
                if (server.getPlayerList().getPlayer(playerId) != player || !canOpenRednote(source, player)) {
                    return;
                }
                if (error != null) {
                    TimeReward.LOGGER.warn("Failed to query comment reward for {}", playerId, error);
                    source.sendFailure(Component.literal("暂时无法查询评论记录，请稍后重试。"));
                    return;
                }
                if (level <= 0) {
                    source.sendFailure(Component.literal("请使用已有生效评论记录的主账号领取奖励。"));
                    return;
                }
                openRednote(source, player, level);
            });
        });
        return 1;
    }

    private static int cb_honor(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (!canOpenHonor(source, player)) return 0;
        if (!PENDING_HONOR_LOOKUPS.add(player)) {
            source.sendFailure(Component.literal("正在查询正版绑定状态，请稍候。"));
            return 0;
        }
        var server = source.getServer();
        UUID playerId = player.getUUID();
        CommentRewardClient.fetchHonorBinding(playerId).whenComplete((bound, error) -> {
            if (!server.isRunning()) {
                PENDING_HONOR_LOOKUPS.remove(player);
                return;
            }
            server.execute(() -> {
                PENDING_HONOR_LOOKUPS.remove(player);
                if (server.getPlayerList().getPlayer(playerId) != player || !canOpenHonor(source, player)) return;
                if (error != null) {
                    TimeReward.LOGGER.warn("Failed to query Minecraft binding for {}", playerId, error);
                    source.sendFailure(Component.literal("暂时无法查询正版绑定状态，请稍后重试。"));
                    return;
                }
                if (!bound) {
                    source.sendFailure(Component.literal("请先在网站设置中为主账号绑定 Minecraft 正版账号。"));
                    return;
                }
                openHonor(source, player);
            });
        });
        return 1;
    }

    private static boolean canOpenHonor(CommandSourceStack source, ServerPlayer player) {
        if (!LZSavedData.INSTANCE.isRednoteEnabled()) {
            source.sendFailure(Component.literal("奖励领取尚未开启。"));
            return false;
        }
        if (!player.isAlive()) {
            source.sendFailure(Component.literal("请复活后再领取正版奖励。"));
            return false;
        }
        if (player.containerMenu instanceof PaginationContainer || player.containerMenu instanceof RednoteMenu) {
            source.sendFailure(Component.literal("请先关闭当前奖励界面。"));
            return false;
        }
        return true;
    }

    private static void openHonor(CommandSourceStack source, ServerPlayer player) {
        SimpleContainer template = LZSavedData.getHonorRewardBox();
        boolean hasRewards = false;
        for (int slot = 0; slot < template.getContainerSize(); slot++) {
            if (!template.getItem(slot).isEmpty()) { hasRewards = true; break; }
        }
        if (!hasRewards && PlayerRewardManager.loadExistingHonor(player.getUUID()).isEmpty()) {
            source.sendFailure(Component.literal("奖励模板为空，请联系管理员设置。"));
            return;
        }
        UUID playerId = player.getUUID();
        SimpleContainer rewards;
        try {
            rewards = PlayerRewardManager.loadOrCreateHonor(playerId, template.getContainerSize(), template);
        } catch (RuntimeException error) {
            TimeReward.LOGGER.error("Failed to load honor rewards for {}", playerId, error);
            source.sendFailure(Component.literal("无法读取或保存奖励存档，请联系管理员。"));
            return;
        }
        if (player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> {
            PaginationContainer menu = new HonorRewardMenu(id, inventory, rewards);
            menu.setSaveCallback(() -> PlayerRewardManager.saveHonor(playerId, rewards));
            return menu;
        }, Component.literal("正版奖励"))).isEmpty()) {
            source.sendFailure(Component.literal("未能打开正版奖励，请重试。"));
        }
    }

    private static boolean canOpenRednote(CommandSourceStack source, ServerPlayer player) {
        if (!LZSavedData.INSTANCE.isRednoteEnabled()) {
            source.sendFailure(Component.literal("评论奖励抽奖尚未开启。"));
            return false;
        }
        if (!player.isAlive()) {
            source.sendFailure(Component.literal("请复活后再抽奖。"));
            return false;
        }
        if (player.containerMenu instanceof RednoteMenu) {
            source.sendFailure(Component.literal("请先关闭当前抽奖箱。"));
            return false;
        }
        return true;
    }

    private static void openRednote(CommandSourceStack source, ServerPlayer player, int level) {
        LZSavedData savedData = LZSavedData.INSTANCE;
        UUID playerId = player.getUUID();
        long remainingDraws = getRednoteDrawLimit(level) - savedData.getRednoteDraws(playerId);
        if (remainingDraws <= 0) {
            source.sendFailure(Component.literal("你的可用抽奖次数已用完。"));
            return;
        }

        SimpleContainer prizes = new SimpleContainer(RednoteMenu.SLOT_COUNT);
        if (!RewardBoxTools.drawTemplateRewards(prizes)) {
            source.sendFailure(Component.literal("奖励模板为空，暂时无法抽奖。"));
            return;
        }
        if (player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new RednoteMenu(id, inventory, prizes),
                Component.literal("抽奖奖励（关箱掉落）"))).isEmpty()) {
            source.sendFailure(Component.literal("未能打开抽奖箱，请重试。"));
            return;
        }

        savedData.recordRednoteDraw(playerId);
        source.sendSuccess(() -> Component.literal("关闭抽奖箱后奖品会掉落在你的位置。剩余 "
                + (remainingDraws - 1) + " 次。"), false);
    }

    private static int getRednoteDrawLimit(int level) {
        int levelsAboveFirst = Math.max(1, level) - 1;
        return Math.min(20, 1 + levelsAboveFirst / 2);
    }

    private static int cb_cleanReward(ServerPlayer player) {
        RewardBoxTools.cleanReward();
        LZCommonForgeApi.sendSystemMessage(player, "\u5956\u52b1\u5e93\u5b58\u5df2\u6e05\u7a7a\uff01", LZCommonForgeApi.MsgTypes.OTHER.getmFmt());
        return 0;
    }

    private static int cb_resetReward(CommandSourceStack source, ServerPlayer target) {
        UUID playerUUID = target.getUUID();
        if (!PlayerRewardManager.reset(playerUUID) || !PlayerRewardManager.resetHonor(playerUUID)) {
            source.sendFailure(Component.literal("清除玩家奖励存档失败，请查看服务端日志。"));
            return 0;
        }
        new RewardTag(target).setLevel(-1);
        LZSavedData.INSTANCE.resetRednoteDraws(playerUUID);
        source.sendSuccess(() -> Component.literal("已重置 " + target.getName().getString() + " 的奖励领取记录和已用抽奖次数。"), true);
        target.sendSystemMessage(Component.literal("你的奖励领取记录和已用抽奖次数已被管理员重置。"));
        return 1;
    }

    private static int cb_viewReward(CommandSourceStack source, String playerId) throws CommandSyntaxException {
        ServerPlayer viewer = source.getPlayerOrException();
        UUID playerUUID;
        ServerPlayer online = source.getServer().getPlayerList().getPlayerByName(playerId);
        if (online != null) {
            playerUUID = online.getUUID();
        } else {
            try {
                playerUUID = UUID.fromString(playerId);
            } catch (IllegalArgumentException invalidUuid) {
                Optional<GameProfile> cached = source.getServer().getProfileCache().get(playerId);
                if (cached.isEmpty()) {
                    source.sendFailure(Component.literal("找不到玩家。请使用玩家 UUID 或服务器已识别的玩家名。"));
                    return 0;
                }
                playerUUID = cached.get().getId();
            }
        }

        Optional<SimpleContainer> existing = PlayerRewardManager.loadExisting(playerUUID);
        if (existing.isEmpty()) {
            source.sendFailure(Component.literal("该玩家没有可查看的奖励存档。"));
            return 0;
        }
        SimpleContainer snapshot = existing.get();

        viewer.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("奖励查看：" + playerId);
            }

            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inv, Player player) {
                return new PaginationContainer(id, inv, snapshot, true);
            }
        });
        return 1;
    }
}
