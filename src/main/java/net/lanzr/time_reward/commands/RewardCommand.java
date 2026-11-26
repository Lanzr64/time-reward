package net.lanzr.time_reward.commands;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.BoolArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.util.Optional;
import java.util.UUID;
import net.lanzr.time_reward.api.CommentInfo;
import net.lanzr.time_reward.api.LZCommonForgeApi;
import net.lanzr.time_reward.api.PlayerCommentTools;
import net.lanzr.time_reward.api.RewardTag;
import net.lanzr.time_reward.container.PaginationContainer;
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
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> dispatcher = event.getDispatcher();
        LiteralArgumentBuilder<CommandSourceStack> root = Commands.literal("tyj-reward")
                .executes(ctx -> cb_showURL(ctx.getSource().getPlayer()));
        root.then(Commands.literal("rednote").executes(ctx -> cb_rednote(ctx.getSource())));

        LiteralArgumentBuilder<CommandSourceStack> admin = Commands.literal("admin")
                .requires(source -> source.hasPermission(4));
        admin.then(Commands.literal("set").executes(ctx -> cb_setReward(ctx.getSource().getPlayer())));
        admin.then(Commands.literal("enable")
                .executes(ctx -> cb_enableRednote(ctx.getSource(), true))
                .then(Commands.argument("enabled", BoolArgumentType.bool())
                        .executes(ctx -> cb_enableRednote(ctx.getSource(), BoolArgumentType.getBool(ctx, "enabled")))));
        admin.then(Commands.literal("preset").executes(ctx -> cb_presetReward(ctx.getSource())));
        admin.then(Commands.literal("clean").executes(ctx -> cb_cleanReward(ctx.getSource().getPlayer())));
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
        source.sendSuccess(() -> Component.literal(enabled ? "评论奖励抽奖已开启。" : "评论奖励抽奖已关闭。"), true);
        return 1;
    }

    private static int cb_rednote(CommandSourceStack source) throws CommandSyntaxException {
        ServerPlayer player = source.getPlayerOrException();
        LZSavedData savedData = LZSavedData.INSTANCE;
        if (!savedData.isRednoteEnabled()) {
            source.sendFailure(Component.literal("评论奖励抽奖尚未开启。"));
            return 0;
        }
        if (!player.isAlive()) {
            source.sendFailure(Component.literal("请复活后再抽奖。"));
            return 0;
        }
        if (player.containerMenu instanceof RednoteMenu) {
            source.sendFailure(Component.literal("请先关闭当前抽奖箱。"));
            return 0;
        }

        CommentInfo comment = new CommentInfo();
        if (PlayerCommentTools.getPlayerComment(player.getGameProfile().getName(), comment) < 0) {
            source.sendFailure(Component.literal("你还没有评论记录，暂时无法抽奖。"));
            return 0;
        }

        UUID playerId = player.getUUID();
        long remainingDraws = getRednoteDrawLimit(comment.level) - savedData.getRednoteDraws(playerId);
        if (remainingDraws <= 0) {
            source.sendFailure(Component.literal("你的可用抽奖次数已用完。"));
            return 0;
        }

        SimpleContainer prizes = new SimpleContainer(RednoteMenu.SLOT_COUNT);
        if (!RewardBoxTools.drawTemplateRewards(prizes)) {
            source.sendFailure(Component.literal("奖励模板为空，暂时无法抽奖。"));
            return 0;
        }
        if (player.openMenu(new SimpleMenuProvider(
                (id, inventory, opener) -> new RednoteMenu(id, inventory, prizes),
                Component.literal("抽奖奖励（关箱掉落）"))).isEmpty()) {
            source.sendFailure(Component.literal("未能打开抽奖箱，请重试。"));
            return 0;
        }

        savedData.recordRednoteDraw(playerId);
        source.sendSuccess(() -> Component.literal("关闭抽奖箱后奖品会掉落在你的位置。剩余 "
                + (remainingDraws - 1) + " 次。"), false);
        return 1;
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

    private static int cb_addRecord(CommandSourceStack src, String targetName, int year, int month, int day) throws CommandSyntaxException {
        month = Math.min(Math.max(month, 1), 12);
        day = Math.min(Math.max(day, 1), 31);
        String msg = String.format("\u8bb0\u5f55\uff1a%s : %d-%d-%d", targetName, year, month, day);
        if (src.isPlayer()) {
            ServerPlayer player = src.getPlayerOrException();
            LZCommonForgeApi.sendCenterSystemMessage(player, msg, LZCommonForgeApi.MsgTypes.OTHER.getmFmt());
        }
        PlayerCommentTools.addPlayerRecord(targetName, year, month, day);
        return 0;
    }
}
