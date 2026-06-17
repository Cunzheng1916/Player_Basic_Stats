package com.pfws.playerbasicstats.display;

import com.pfws.playerbasicstats.config.StatsConfig;
import com.pfws.playerbasicstats.stat.PlayerStatData;
import com.pfws.playerbasicstats.stat.StatManager;
import com.pfws.playerbasicstats.stat.StatType;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;

import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * BossBar 显示管理器
 * - 获得进度时显示绿色进度条2秒
 * - 属性升级时显示金色进度条5秒
 * - 支持打开/关闭进度条显示
 */
public class BossBarDisplay {

    private static final Map<UUID, Map<StatType, ServerBossEvent>> BOSS_BARS = new java.util.concurrent.ConcurrentHashMap<>();

    // 显示开关
    private static final Map<UUID, Map<StatType, Boolean>> SHOW_SETTINGS = new java.util.concurrent.ConcurrentHashMap<>();

    private static StatsConfig config;
    // 距离上次展示进度的计数器（每个玩家每种属性）
    private static final Map<UUID, Map<StatType, Integer>> PROGRESS_COUNTERS = new java.util.concurrent.ConcurrentHashMap<>();

    public static void init(StatsConfig cfg) {
        config = cfg;
    }

    public static void setConfig(StatsConfig cfg) {
        config = cfg;
    }

    /**
     * 显示进度条 - 获得进度时调用
     */
    public static void showProgress(ServerPlayer player, StatType type, int level, int progress, int requiredForNext) {
        if (!isShowEnabled(player, type)) return;

        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        // 检查展示间隔
        int interval = config.getDisplaySettings().getProgressBarInterval();
        int counter = getAndIncrementCounter(player, type);
        if (counter % interval != 0) return;

        String typeName = getStatName(type, config);
        float ratio = requiredForNext > 0 ? (float) progress / (float) requiredForNext : 1.0f;

        Component title = Component.literal(typeName + " 等级 " + level + " - 进度 " + progress + "/" + requiredForNext);
        ServerBossEvent bossBar = getOrCreateBossBar(player, type);
        bossBar.setName(title);
        bossBar.setProgress(Math.clamp(ratio, 0.0f, 1.0f));
        bossBar.setColor(BossEvent.BossBarColor.GREEN);
        bossBar.addPlayer(player);

        // 2秒后移除
        int showDuration = config.getDisplaySettings().getProgressBarDuration() * 20;
        scheduleRemoval(bossBar, player, showDuration);
    }

    /**
     * 显示升级进度条 - 属性升级时调用
     */
    public static void showLevelUp(ServerPlayer player, StatType type, int newLevel) {
        if (!isShowEnabled(player, type)) return;

        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        String typeName = getStatName(type, config);
        Component title = Component.literal("§6§l" + typeName + " 升级至等级 " + newLevel + "!");
        ServerBossEvent bossBar = getOrCreateBossBar(player, type);
        bossBar.setName(title);
        bossBar.setProgress(1.0f);
        bossBar.setColor(BossEvent.BossBarColor.YELLOW);
        bossBar.addPlayer(player);

        // 5秒后移除
        int showDuration = config.getDisplaySettings().getLevelUpBarDuration() * 20;
        scheduleRemoval(bossBar, player, showDuration);
    }

    /**
     * 开关属性进度栏显示
     */
    public static void toggleShow(ServerPlayer player, StatType type) {
        Map<StatType, Boolean> settings = SHOW_SETTINGS.computeIfAbsent(player.getUUID(), u -> {
            Map<StatType, Boolean> m = new EnumMap<>(StatType.class);
            for (StatType t : StatType.values()) m.put(t, true);
            return m;
        });
        boolean current = settings.getOrDefault(type, true);
        settings.put(type, !current);
    }

    public static boolean isShowEnabled(ServerPlayer player, StatType type) {
        Map<StatType, Boolean> settings = SHOW_SETTINGS.get(player.getUUID());
        if (settings == null) return true;
        return settings.getOrDefault(type, true);
    }

    /**
     * 清理玩家所有 BossBar
     */
    public static void removeAllForPlayer(ServerPlayer player) {
        Map<StatType, ServerBossEvent> bars = BOSS_BARS.remove(player.getUUID());
        if (bars != null) {
            for (ServerBossEvent bar : bars.values()) {
                bar.removeAllPlayers();
            }
        }
        SHOW_SETTINGS.remove(player.getUUID());
        PROGRESS_COUNTERS.remove(player.getUUID());
    }

    // ========== 内部方法 ==========

    private static ServerBossEvent getOrCreateBossBar(ServerPlayer player, StatType type) {
        Map<StatType, ServerBossEvent> bars = BOSS_BARS.computeIfAbsent(player.getUUID(),
                u -> new EnumMap<>(StatType.class));
        return bars.computeIfAbsent(type, t -> new ServerBossEvent(
                UUID.randomUUID(),
                Component.empty(),
                BossEvent.BossBarColor.GREEN,
                BossEvent.BossBarOverlay.PROGRESS
        ));
    }

    private static void scheduleRemoval(ServerBossEvent bossBar, ServerPlayer player, int ticks) {
        // 使用服务器 tick 调度移除
        // 这里用一个简单的延迟计数器，在 tick 中处理
        // 实际通过 StatEvents 的 tick 处理
        RemovalTask task = new RemovalTask(bossBar, player, ticks, player.getUUID());
        PendingRemovals.add(task);
    }

    private static int getAndIncrementCounter(ServerPlayer player, StatType type) {
        Map<StatType, Integer> counters = PROGRESS_COUNTERS.computeIfAbsent(player.getUUID(),
                u -> new EnumMap<>(StatType.class));
        int val = counters.getOrDefault(type, 0);
        counters.put(type, val + 1);
        return val + 1;
    }

    private static String getStatName(StatType type, StatsConfig config) {
        return switch (type) {
            case HEALTH -> config.getStats().getHealth().getName();
            case COMBAT_INSTINCT -> config.getStats().getCombatInstinct().getName();
            case LEG_TRAINING -> config.getStats().getLegTraining().getName();
        };
    }

    // ========== 延迟移除任务 ==========

    public static class RemovalTask {
        public final ServerBossEvent bossBar;
        public final ServerPlayer player;
        public int remainingTicks;
        public final UUID playerUuid;

        public RemovalTask(ServerBossEvent bossBar, ServerPlayer player, int remainingTicks, UUID playerUuid) {
            this.bossBar = bossBar;
            this.player = player;
            this.remainingTicks = remainingTicks;
            this.playerUuid = playerUuid;
        }
    }

    public static class PendingRemovals {
        private static final java.util.List<RemovalTask> tasks = new java.util.concurrent.CopyOnWriteArrayList<>();

        public static void add(RemovalTask task) {
            tasks.add(task);
        }

        public static void tick() {
            tasks.removeIf(task -> {
                task.remainingTicks--;
                if (task.remainingTicks <= 0) {
                    task.bossBar.removePlayer(task.player);
                    return true;
                }
                return false;
            });
        }
    }
}