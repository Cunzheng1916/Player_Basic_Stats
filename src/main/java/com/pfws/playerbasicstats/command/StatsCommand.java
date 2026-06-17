package com.pfws.playerbasicstats.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import com.pfws.playerbasicstats.config.StatsConfig;
import com.pfws.playerbasicstats.display.BossBarDisplay;
import com.pfws.playerbasicstats.stat.PlayerStatData;
import com.pfws.playerbasicstats.stat.StatManager;
import com.pfws.playerbasicstats.stat.StatType;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;

import java.util.concurrent.CompletableFuture;

/**
 * 玩家指令 /playerstats
 * - /playerstats health - 查看健康属性详情
 * - /playerstats combatInstinct - 查看战斗本能属性详情
 * - /playerstats legTraining - 查看腿部锻炼属性详情
 * - /playerstats toggle <属性> - 打开/关闭该属性的 BossBar 显示
 * - /playerstats interval <数值> - 设置多少点进度展示一次进度栏
 */
public class StatsCommand {

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("playerstats")
                .requires(Commands.hasPermission(Commands.LEVEL_ALL)) // 所有人可用
                // /playerstats <statType> - 查看属性
                .then(Commands.argument("statType", StringArgumentType.word())
                        .suggests(StatsCommand::suggestStatTypes)
                        .executes(StatsCommand::showStat))
                // /playerstats toggle <statType> - 开关显示
                .then(Commands.literal("toggle")
                        .then(Commands.argument("statType", StringArgumentType.word())
                                .suggests(StatsCommand::suggestStatTypes)
                                .executes(StatsCommand::toggleDisplay)))
                // /playerstats interval <value> - 设置进度栏间隔
                .then(Commands.literal("interval")
                        .then(Commands.argument("value", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 1000))
                                .executes(StatsCommand::setInterval)))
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

    // ========== /playerstats <statType> ==========

    private static int showStat(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("此命令只能由玩家执行"));
            return 0;
        }

        String statId = StringArgumentType.getString(ctx, "statType");
        StatType type = StatType.fromId(statId);
        if (type == null) {
            ctx.getSource().sendFailure(Component.literal("未知属性: " + statId
                    + "。可用属性: health, combatInstinct, legTraining"));
            return 0;
        }

        StatsConfig config = StatManager.getConfig();
        if (config == null) return 0;

        PlayerStatData data = StatManager.getStatData(player, type);
        if (data == null) {
            ctx.getSource().sendFailure(Component.literal("无法获取属性数据"));
            return 0;
        }

        int level = data.getLevel();
        int progress = data.getProgress();
        int required = data.getRequiredProgressForNextLevel(config);
        boolean enabled = data.isEffectsEnabled();

        String typeName = getStatName(type, config);

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("=== ").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                .append(Component.literal(typeName).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD))
                .append(Component.literal(" ===").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD))
                , false);

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("等级: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.valueOf(level)).withStyle(ChatFormatting.GREEN))
                .append(Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal("10").withStyle(ChatFormatting.GREEN))
                , false);

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("当前进度: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(String.valueOf(progress)).withStyle(ChatFormatting.AQUA))
                .append(Component.literal(" / ").withStyle(ChatFormatting.DARK_GRAY))
                .append(Component.literal(data.isMaxLevel(config) ? "已满级" : String.valueOf(required)).withStyle(ChatFormatting.AQUA))
                , false);

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("效果状态: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(enabled ? "§a开启" : "§c关闭"))
                , false);

        // 详细效果描述
        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal("--- 当前等级效果 ---").withStyle(ChatFormatting.DARK_GREEN))
                , false);

        appendEffectDetails(ctx, type, level, config);

        return 1;
    }

    private static void appendEffectDetails(CommandContext<CommandSourceStack> ctx, StatType type, int level, StatsConfig config) {
        switch (type) {
            case HEALTH -> {
                for (StatsConfig.HealthLevel lv : config.getStats().getHealth().getLevels()) {
                    if (lv.getLevel() == level) {
                        int hp = lv.getMaxHealthBonus();
                        ctx.getSource().sendSuccess(() -> Component.empty()
                                .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                .append(Component.literal("最大血量上限 +" + hp).withStyle(ChatFormatting.RED))
                                , false);
                        if (lv.getPoisonResistChance() > 0) {
                            ctx.getSource().sendSuccess(() -> Component.empty()
                                    .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(Component.literal("中毒时 " + lv.getPoisonResistChance() + "% 概率解除，每" + lv.getPoisonResistInterval() + "秒提升" + lv.getPoisonResistIncrement() + "%，最高" + lv.getPoisonResistMax() + "%").withStyle(ChatFormatting.DARK_PURPLE))
                                    , false);
                        }
                        break;
                    }
                }
            }
            case COMBAT_INSTINCT -> {
                for (StatsConfig.CombatInstinctLevel lv : config.getStats().getCombatInstinct().getLevels()) {
                    if (lv.getLevel() == level) {
                        ctx.getSource().sendSuccess(() -> Component.empty()
                                .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                .append(Component.literal("武器攻击速度 +" + lv.getAttackSpeedBonus() + "%").withStyle(ChatFormatting.GOLD))
                                , false);
                        if (lv.getWitherChance() > 0) {
                            String witherLevelName = lv.getWitherLevel() == 0 ? "I" : "II";
                            ctx.getSource().sendSuccess(() -> Component.empty()
                                    .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(Component.literal("攻击时 " + lv.getWitherChance() + "% 概率添加" + lv.getWitherDuration() + "秒凋零" + witherLevelName).withStyle(ChatFormatting.DARK_GRAY))
                                    , false);
                        }
                        if (lv.getDamageBlockThreshold() > 0) {
                            ctx.getSource().sendSuccess(() -> Component.empty()
                                    .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(Component.literal("受到 >" + lv.getDamageBlockThreshold() + "点伤害时 " + lv.getDamageBlockChance() + "% 概率免疫" + lv.getDamageBlockRatio() + "% 伤害").withStyle(ChatFormatting.BLUE))
                                    , false);
                        }
                        break;
                    }
                }
            }
            case LEG_TRAINING -> {
                for (StatsConfig.LegTrainingLevel lv : config.getStats().getLegTraining().getLevels()) {
                    if (lv.getLevel() == level) {
                        ctx.getSource().sendSuccess(() -> Component.empty()
                                .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                .append(Component.literal("摔落伤害 -" + lv.getFallDamageReduction() + "%").withStyle(ChatFormatting.GREEN))
                                , false);
                        if (lv.getJumpBoostDuration() > 0) {
                            String jumpLevelName = lv.getJumpBoostLevel() == 0 ? "I" : "II";
                            ctx.getSource().sendSuccess(() -> Component.empty()
                                    .append(Component.literal("  ◆ ").withStyle(ChatFormatting.DARK_GRAY))
                                    .append(Component.literal("摔落后获得" + lv.getJumpBoostDuration() + "秒跳跃提升" + jumpLevelName).withStyle(ChatFormatting.AQUA))
                                    , false);
                        }
                        break;
                    }
                }
            }
        }
    }

    // ========== /playerstats toggle <statType> ==========

    private static int toggleDisplay(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("此命令只能由玩家执行"));
            return 0;
        }

        String statId = StringArgumentType.getString(ctx, "statType");
        StatType type = StatType.fromId(statId);
        if (type == null) {
            ctx.getSource().sendFailure(Component.literal("未知属性: " + statId));
            return 0;
        }

        BossBarDisplay.toggleShow(player, type);
        boolean nowEnabled = BossBarDisplay.isShowEnabled(player, type);

        ctx.getSource().sendSuccess(() -> Component.empty()
                .append(Component.literal(getStatName(type, StatManager.getConfig())).withStyle(ChatFormatting.YELLOW))
                .append(Component.literal(" 的进度栏显示已: ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(nowEnabled ? "§a开启" : "§c关闭"))
                , false);

        return 1;
    }

    // ========== /playerstats interval <value> ==========

    private static int setInterval(CommandContext<CommandSourceStack> ctx) {
        ServerPlayer player = ctx.getSource().getPlayer();
        if (player == null) {
            ctx.getSource().sendFailure(Component.literal("此命令只能由玩家执行"));
            return 0;
        }

        int interval = com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "value");
        StatsConfig config = StatManager.getConfig();
        if (config != null) {
            config.getDisplaySettings().setProgressBarInterval(interval);
            ctx.getSource().sendSuccess(() -> Component.literal("进度栏显示间隔已设为: 每 " + interval + " 点进度展示一次"), false);
        }
        return 1;
    }

    // ========== 辅助 ==========

    private static String getStatName(StatType type, StatsConfig config) {
        return switch (type) {
            case HEALTH -> config.getStats().getHealth().getName();
            case COMBAT_INSTINCT -> config.getStats().getCombatInstinct().getName();
            case LEG_TRAINING -> config.getStats().getLegTraining().getName();
        };
    }
}