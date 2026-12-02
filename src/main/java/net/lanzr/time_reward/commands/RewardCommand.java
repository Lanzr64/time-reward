package net.lanzr.time_reward.commands;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.lanzr.time_reward.TimeReward;
import net.lanzr.time_reward.api.CommentInfo;
import net.lanzr.time_reward.api.CommentRewardClient;
import net.lanzr.time_reward.api.PlayerCommentTools;
import net.lanzr.time_reward.api.LZCommonForgeApi;
import net.lanzr.time_reward.api.RewardTag;
import net.lanzr.time_reward.container.PaginationContainer;
import net.lanzr.time_reward.container.HonorRewardMenu;
import net.lanzr.time_reward.container.RednoteMenu;
import net.lanzr.time_reward.inventory.BackpackContainer;
import net.lanzr.time_reward.save.LZSavedData;
import net.lanzr.time_reward.save.PlayerRewardManager;
import net.lanzr.time_reward.tools.RewardBoxTools;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.core.HolderLookup;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import org.jetbrains.annotations.Nullable;

public class RewardCommand {
    private static final Set<ServerPlayer> PENDING_REWARD_LOOKUPS = ConcurrentHashMap.newKeySet();
    private static final Set<ServerPlayer> PENDING_HONOR_LOOKUPS = ConcurrentHashMap.newKeySet();

    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tyj-reward")
                .executes(ctx -> cb_showURL(ctx.getSource().getPlayer()));
        root.then(Commands.literal("get").executes(ctx -> openLegacyReward(ctx.getSource())));
        root.then(Commands.literal("rednote").executes(ctx -> cb_rednote(ctx.getSource())));
        root.then(Commands.literal("honor").executes(ctx -> cb_honor(ctx.getSource())));

        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
                .requires(source -> source.hasPermission(4));
        admin.then(Commands.literal("set").executes(ctx -> cb_setReward(ctx.getSource().getPlayerOrException())));
        admin.then(Commands.literal("sethonor").executes(ctx -> cb_setHonorReward(ctx.getSource().getPlayerOrException())));
        admin.then(Commands.literal("enable")
                .executes(ctx -> cb_enableRednote(ctx.getSource(), true))
                .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> cb_enableRednote(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled")))));
        admin.then(Commands.literal("preset").executes(ctx -> cb_presetReward(ctx.getSource())));
        admin.then(Commands.literal("clean").executes(ctx -> cb_cleanReward(ctx.getSource())));
        admin.then(Commands.literal("reset")
                .then(Commands.argument("target", EntityArgument.player())
                        .executes(ctx -> cb_resetReward(ctx.getSource(), EntityArgument.getPlayer(ctx, "target")))));
        admin.then(Commands.literal("view")
                .then(Commands.argument("playerId", StringArgumentType.word())
                        .executes(ctx -> cb_viewReward(ctx.getSource(), StringArgumentType.getString(ctx, "playerId")))));
        admin.then(Commands.literal("addRecord")
                .then(Commands.argument("target", StringArgumentType.string())
                        .then(Commands.argument("year", IntegerArgumentType.integer())
                                .then(Commands.argument("month", IntegerArgumentType.integer())
                                        .then(Commands.argument("day", IntegerArgumentType.integer())
                                                .executes(ctx -> cb_addRecord(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "target"),
                                                        IntegerArgumentType.getInteger(ctx, "year"),
                                                        IntegerArgumentType.getInteger(ctx, "month"),
                                                        IntegerArgumentType.getInteger(ctx, "day"))))))));
        dispatcher.register(root.then(admin));
    }

    private static int cb_showURL(@Nullable ServerPlayer player) {
        MutableComponent message = Component.literal("没事就应该多评论评论服务器！");
        message = message.append(Component.literal("[点击打开 MCMOD服务器页面]")
                .withStyle(style -> style.withColor(LZCommonForgeApi.MsgTypes.OTHER.getmFmt())
                        .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://play.mcmod.cn/sv20187752.html"))));
        if (player != null) {
            player.sendSystemMessage(message);
        }
        return 0;
    }

    private static int openLegacyReward(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        if (hasOpenReward(player)) {
            source.sendFailure(Component.literal("请先关闭当前奖励界面。"));
            return 0;
        }
        // 判断奖励是否设置完成
        if (!LZSavedData.INSTANCE.isRednoteEnabled()) {
            LZCommonForgeApi.sendSystemMessage(player,"奖励还没有设置好！", LZCommonForgeApi.MsgTypes.ALERT.getmFmt());
            return 0;
        }
        // 判断玩家是否有领取权限
        CommentInfo commentInfo = new CommentInfo();
        int haveReward = PlayerCommentTools.getPlayerComment(player.getName().getString(), commentInfo);
        if(haveReward == -1) {
            MutableComponent message = Component.literal("你还没有 MCMOD 评论记录哦，请去MCMOD 服务器页面评论后联系服主");
            message = message.append(Component.literal("[点击打开 MCMOD服务器页面]")
                    .withStyle(style -> style.withColor(LZCommonForgeApi.MsgTypes.OTHER.getmFmt())
                            .withClickEvent(new ClickEvent(ClickEvent.Action.OPEN_URL, "https://play.mcmod.cn/sv20187752.html"))));
            player.sendSystemMessage(message);
            return 0;
        }

        int rewardLevel = commentInfo.level;

        UUID playerUUID = player.getUUID();

        // Check if this is first claim or level-up for message control
        int storedLevel = PlayerRewardManager.getStoredLevel(playerUUID);
        int effectiveLevel = Math.max(rewardLevel, storedLevel);
        int expectedSlots = Math.min(effectiveLevel, LZSavedData.CONTAINER_SIZE / LZSavedData.SLOTS_PER_LEVEL)
                * LZSavedData.SLOTS_PER_LEVEL;
        boolean isNewClaim = storedLevel < 0;
        boolean isLevelUp = storedLevel >= 0 && rewardLevel > storedLevel;

        HolderLookup.Provider lookup = player.serverLevel().registryAccess();
        SimpleContainer playerContainer;
        try {
            playerContainer = PlayerRewardManager.loadOrCreate(playerUUID, expectedSlots, LZSavedData.getRewardBox(), lookup);
        } catch (RuntimeException error) {
            TimeReward.LOGGER.error("Failed to load legacy rewards for {}", playerUUID, error);
            source.sendFailure(Component.literal("无法读取或保存奖励存档，请联系管理员。"));
            return 0;
        }

        player.openMenu(new MenuProvider() {
            @Override
            public Component getDisplayName() {
                return Component.literal("评论奖励");
            }
            @Override
            public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
                PaginationContainer pc = new PaginationContainer(id, inv, playerContainer);
                pc.setSaveCallback(() -> PlayerRewardManager.save(playerUUID, playerContainer, lookup, effectiveLevel));
                return pc;
            }
        });

        // Only show reward info on first claim or level-up
        if (isNewClaim || isLevelUp) {
            LZCommonForgeApi.sendSystemMessage(player, String.format("记录时间： %s，你现在的奖励等级是 : %d 级，距离下个奖励等级还有 %d 天",
                    commentInfo.markTime,
                    commentInfo.level,
                    commentInfo.nextLevelRemainDays), LZCommonForgeApi.MsgTypes.OTHER.getmFmt());
            LZCommonForgeApi.sendSystemMessage(player,"have fun!", LZCommonForgeApi.MsgTypes.OTHER.getmFmt());
        }

        return 1;
    }
    private static int cb_setReward(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new PaginationContainer(id, inventory, LZSavedData.getRewardBox()),
                Component.literal("奖励管理")));
        return 1;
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

    private static int cb_enableRednote(CommandSourceStack source, boolean enabled) {
        LZSavedData.INSTANCE.setRednoteEnabled(enabled);
        if (!enabled) {
            source.getServer().getPlayerList().getPlayers().forEach(player -> {
                if (player.containerMenu instanceof HonorRewardMenu) {
                    player.closeContainer();
                }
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
        if (hasOpenReward(player)) {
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
        var registries = player.serverLevel().registryAccess();
        if (!hasRewards && PlayerRewardManager.loadExistingHonor(player.getUUID(), registries).isEmpty()) {
            source.sendFailure(Component.literal("奖励模板为空，请联系管理员设置。"));
            return;
        }
        UUID playerId = player.getUUID();
        SimpleContainer rewards;
        try {
            rewards = PlayerRewardManager.loadOrCreateHonor(playerId, template.getContainerSize(), template, registries);
        } catch (RuntimeException error) {
            TimeReward.LOGGER.error("Failed to load honor rewards for {}", playerId, error);
            source.sendFailure(Component.literal("无法读取或保存奖励存档，请联系管理员。"));
            return;
        }
        if (player.openMenu(new SimpleMenuProvider((id, inventory, opener) -> {
            PaginationContainer menu = new HonorRewardMenu(id, inventory, rewards);
            menu.setSaveCallback(() -> PlayerRewardManager.saveHonor(playerId, rewards, registries));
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
        if (hasOpenReward(player)) {
            source.sendFailure(Component.literal("请先关闭当前奖励界面。"));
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
        return 1 + levelsAboveFirst / 2;
    }

    private static int cb_cleanReward(CommandSourceStack source) {
        RewardBoxTools.cleanReward();
        source.sendSuccess(() -> Component.literal("奖励库存已清空！"), true);
        return 1;
    }

    private static boolean hasOpenReward(ServerPlayer player) {
        return player.containerMenu instanceof PaginationContainer
                || player.containerMenu instanceof RednoteMenu
                || player.containerMenu instanceof BackpackContainer;
    }

    private static int cb_resetReward(CommandSourceStack source, ServerPlayer target) {
        UUID playerUUID = target.getUUID();
        if (hasOpenReward(target)) {
            target.closeContainer();
        }
        if (!PlayerRewardManager.reset(playerUUID)) {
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

        Optional<SimpleContainer> existing = PlayerRewardManager.loadExisting(playerUUID, viewer.serverLevel().registryAccess());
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

    private static int cb_addRecord(CommandSourceStack src, String targetName, int year, int month, int day) throws CommandSyntaxException {
        month = Math.min(Math.max(month, 1), 12);
        day = Math.min(Math.max(day, 1), 31);
        String msg = String.format("记录：%s : %d-%d-%d",targetName,year,month,day);
        if(src.isPlayer()){
            ServerPlayer player = src.getPlayerOrException();
            LZCommonForgeApi.sendCenterSystemMessage(player,msg,LZCommonForgeApi.MsgTypes.OTHER.getmFmt());
        }
        PlayerCommentTools.addPlayerRecord(targetName, year, month, day);
        return 0;
    }
}
