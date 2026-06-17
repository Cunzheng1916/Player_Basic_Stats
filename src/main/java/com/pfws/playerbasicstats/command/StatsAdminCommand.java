package com.pfws.playerbasicstats.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.pfws.playerbasicstats.PlayerBasicStats;
import com.pfws.playerbasicstats.config.StatsConfig;
import com.pfws.playerbasicstats.stat.PlayerStatData;
import com.pfws.playerbasicstats.stat.StatEffects;
import com.pfws.playerbasicstats.stat.StatManager;
import com.pfws.playerbasicstats.stat.StatType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.concurrent.CompletableFuture;

/**
 * 管理员指令 /statadmin
 * - /statadmin setLevel <player> <statType> <level>
 * - /statadmin setProgress <player> <statType> <progress>
 * - /statadmin toggleEffects <player> <statType>
 * - /statadmin reload
 */
public class StatsAdminCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("statadmin")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS)) // OP 权限

                // /statadmin setLevel <player> <statType> <level>
                .then(Commands.literal("setLevel")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("statType", StringArgumentType.word())
                                        .suggests(StatsAdminCommand::suggestStatTypes)
                                        .then(Commands.argument("level", IntegerArgumentType.integer(0, 10))
                                                .executes(StatsAdminCommand::setLevel)))))

                // /statadmin setProgress <player> <statType> <progress>
                .then(Commands.literal("setProgress")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("statType", StringArgumentType.word())
                                        .suggests(StatsAdminCommand::suggestStatTypes)
                                        .then(Commands.argument("progress", IntegerArgumentType.integer(0))
                                                .executes(StatsAdminCommand::setProgress)))))

                // /statadmin toggleEffects <player> <statType>
                .then(Commands.literal("toggleEffects")
                        .then(Commands.argument("target", EntityArgument.player())
                                .then(Commands.argument("statType", StringArgumentType.word())
                                        .suggests(StatsAdminCommand::suggestStatTypes)
                                        .executes(StatsAdminCommand::toggleEffects))))

                // /statadmin reload
                .then(Commands.literal("reload")
                        .executes(StatsAdminCommand::reloadConfig))
        );
    }

    private static CompletableFuture<Suggestions> suggestStatTypes(
            CommandContext<CommandSourceStack> ctx, SuggestionsBuilder builder) {
        for (String id : StatType.allIds()) {
            if (id.startsWith(builder.getRemainingLowerCase())) {
                builder.suggest(id);
            }
        }
        return builder.buildFuture();
    }

    // ========== /statadmin setLevel <player> <statType> <level> ==========

    private static int setLevel(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        String statId = StringArgumentType.getString(ctx, "statType");
        int level = IntegerArgumentType.getInteger(ctx, "level");

        StatType type = StatType.fromId(statId);
        if (type == null) {
            ctx.getSource().sendFailure(Component.literal("未知属性: " + statId));
            return 0;
        }

        StatManager.setLevel(target, type, level);

        // 刷新效果
        int newLevel = StatManager.getLevel(target, type);
        switch (type) {
            case HEALTH -> StatEffects.applyHealthEffects(target, newLevel);
            case COMBAT_INSTINCT -> StatEffects.applyCombatInstinctEffects(target, newLevel);
        }

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("已将 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(target.getName().getString()).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" 的 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(getStatName(type)).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" 等级设为 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.valueOf(newLevel)).withStyle(ChatFormatting.GREEN))
                , true);

        return 1;
    }

    // ========== /statadmin setProgress <player> <statType> <progress> ==========

    private static int setProgress(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        String statId = StringArgumentType.getString(ctx, "statType");
        int progress = IntegerArgumentType.getInteger(ctx, "progress");

        StatType type = StatType.fromId(statId);
        if (type == null) {
            ctx.getSource().sendFailure(Component.literal("未知属性: " + statId));
            return 0;
        }

        StatManager.setProgress(target, type, progress);

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("已将 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(target.getName().getString()).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" 的 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(getStatName(type)).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" 进度设为 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.valueOf(progress)).withStyle(ChatFormatting.GREEN))
                , true);

        return 1;
    }

    // ========== /statadmin toggleEffects <player> <statType> ==========

    private static int toggleEffects(CommandContext<CommandSourceStack> ctx) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "target");
        String statId = StringArgumentType.getString(ctx, "statType");

        StatType type = StatType.fromId(statId);
        if (type == null) {
            ctx.getSource().sendFailure(Component.literal("未知属性: " + statId));
            return 0;
        }

        PlayerStatData data = StatManager.getStatData(target, type);
        if (data == null) {
            ctx.getSource().sendFailure(Component.literal("无法获取玩家属性数据"));
            return 0;
        }

        boolean newState = !data.isEffectsEnabled();
        StatManager.setEffectsEnabled(target, type, newState);

        // 如果关闭效果，移除对应属性加成
        if (!newState) {
            switch (type) {
                case HEALTH -> StatEffects.applyHealthEffects(target, 0);
                case COMBAT_INSTINCT -> StatEffects.applyCombatInstinctEffects(target, 0);
            }
        } else {
            // 重新应用效果
            int level = StatManager.getLevel(target, type);
            switch (type) {
                case HEALTH -> StatEffects.applyHealthEffects(target, level);
                case COMBAT_INSTINCT -> StatEffects.applyCombatInstinctEffects(target, level);
            }
        }

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal(target.getName().getString()).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" 的 ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(getStatName(type)).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" 效果已: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(newState ? "§a开启" : "§c关闭"))
                , true);

        return 1;
    }

    // ========== /statadmin reload ==========

    private static int reloadConfig(CommandContext<CommandSourceStack> ctx) {
        try {
            StatsConfig newConfig = StatsConfig.loadConfig();
            StatManager.setConfig(newConfig);
            PlayerBasicStats.LOGGER.info("Config reloaded via /statadmin reload");

            // 刷新所有在线玩家的效果
            if (PlayerBasicStats.getServer() != null) {
                for (ServerPlayer player : PlayerBasicStats.getServer().getPlayerList().getPlayers()) {
                    StatEffects.refreshAllEffects(player);
                }
            }

            ctx.getSource().sendSuccess(() -> Component.literal("§a配置文件已重新加载，所有在线玩家效果已刷新"), true);
            return 1;
        } catch (Exception e) {
            ctx.getSource().sendFailure(Component.literal("§c重载配置失败: " + e.getMessage()));
            return 0;
        }
    }

    // ========== 辅助 ==========

    private static String getStatName(StatType type) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return type.getId();
        return switch (type) {
            case HEALTH -> config.getStats().getHealth().getName();
            case COMBAT_INSTINCT -> config.getStats().getCombatInstinct().getName();
            case LEG_TRAINING -> config.getStats().getLegTraining().getName();
        };
    }
}