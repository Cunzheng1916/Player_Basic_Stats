package com.pfws.playerbasicstats.event;

import com.pfws.playerbasicstats.PlayerBasicStats;
import com.pfws.playerbasicstats.config.StatsConfig;
import com.pfws.playerbasicstats.display.BossBarDisplay;
import com.pfws.playerbasicstats.stat.PlayerStatData;
import com.pfws.playerbasicstats.stat.StatEffects;
import com.pfws.playerbasicstats.stat.StatManager;
import com.pfws.playerbasicstats.stat.StatType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/**
 * 事件注册中心 - 注册所有服务端事件回调
 */
public class StatEvents {

    private static int tickCounter = 0;

    public static void register() {
        registerAttackEvent();
        registerAfterDamageEvent();
        registerEntityUnload();
        registerServerTick();
        registerPlayerJoin();
        registerPlayerDisconnect();
        registerServerStopping();
        PlayerBasicStats.LOGGER.info("All events registered");
    }

    // ========== 战斗本能 - 攻击事件 ==========

    private static void registerAttackEvent() {
        AttackEntityCallback.EVENT.register((Player player, Level world, InteractionHand hand,
                net.minecraft.world.entity.Entity target, net.minecraft.world.phys.EntityHitResult hitResult) -> {
            if (world.isClientSide()) return InteractionResult.PASS;
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
            if (!(target instanceof LivingEntity)) return InteractionResult.PASS;

            PlayerStatData data = StatManager.getStatData(serverPlayer, StatType.COMBAT_INSTINCT);
            if (data == null || data.isMaxLevel(StatManager.getConfig())) return InteractionResult.PASS;

            // 造成伤害时获得1点进度
            boolean leveledUp = StatManager.addProgress(serverPlayer, StatType.COMBAT_INSTINCT, 1);

            int level = StatManager.getLevel(serverPlayer, StatType.COMBAT_INSTINCT);
            int progress = StatManager.getProgress(serverPlayer, StatType.COMBAT_INSTINCT);
            int required = data.getRequiredProgressForNextLevel(StatManager.getConfig());

            if (leveledUp) {
                BossBarDisplay.showLevelUp(serverPlayer, StatType.COMBAT_INSTINCT, level);
                StatEffects.applyCombatInstinctEffects(serverPlayer, level);
            } else {
                BossBarDisplay.showProgress(serverPlayer, StatType.COMBAT_INSTINCT, level, progress, required);
            }

            // 攻击时凋零效果
            StatEffects.procWitherOnAttack(serverPlayer, (LivingEntity) target, level);

            return InteractionResult.PASS;
        });
    }

    // ========== 战斗本能 - 受到伤害减免 ==========

    private static void registerAfterDamageEvent() {
        ServerLivingEntityEvents.AFTER_DAMAGE.register((entity, source, baseDamage, taken, blocked) -> {
            if (!(entity instanceof ServerPlayer player)) return;

            // 注意：AFTER_DAMAGE 无法修改伤害值，伤害减免需在 Mixin/ALLOW_DAMAGE 中处理
            // 这里用于记录摔落伤害（腿部锻炼获取进度）
            if (source.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) {
                handleFallDamageProgress(player, taken);
            }
        });
    }

    private static void handleFallDamageProgress(ServerPlayer player, float taken) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        PlayerStatData data = StatManager.getStatData(player, StatType.LEG_TRAINING);
        if (data == null || data.isMaxLevel(config)) return;

        int progressPerDamage = config.getStats().getLegTraining().getFallProgressPerDamage();
        int maxProgress = config.getStats().getLegTraining().getMaxProgressPerFall();

        // 每4点伤害积1点进度，单次最多12点
        int gained = Math.min((int) taken / progressPerDamage, maxProgress);
        if (gained <= 0) return;

        boolean leveledUp = StatManager.addProgress(player, StatType.LEG_TRAINING, gained);

        int level = StatManager.getLevel(player, StatType.LEG_TRAINING);
        int progress = StatManager.getProgress(player, StatType.LEG_TRAINING);
        int required = data.getRequiredProgressForNextLevel(config);

        if (leveledUp) {
            BossBarDisplay.showLevelUp(player, StatType.LEG_TRAINING, level);
        } else {
            BossBarDisplay.showProgress(player, StatType.LEG_TRAINING, level, progress, required);
        }

        // 摔落后跳跃提升
        StatEffects.procJumpBoostOnFall(player, level);
    }

    // ========== 实体卸载 - 玩家死亡时清理 ==========

    private static void registerEntityUnload() {
        ServerEntityEvents.ENTITY_UNLOAD.register((entity, world) -> {
            if (entity instanceof ServerPlayer player && player.isDeadOrDying()) {
                // 玩家死亡时保存数据
                StatManager.savePlayerData(player);
            }
        });
    }

    // ========== 服务器 Tick ==========

    private static void registerServerTick() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            tickCounter++;

            // 每秒执行一次（20 tick = 1秒）
            if (tickCounter % 20 == 0) {
                for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                    // 健康 - 中毒抗性判断
                    int healthLevel = StatManager.getLevel(player, StatType.HEALTH);
                    PlayerStatData healthData = StatManager.getStatData(player, StatType.HEALTH);
                    if (healthData != null && healthData.isEffectsEnabled()) {
                        StatEffects.processPoisonResist(player, healthLevel);
                    }

                    // 刷新属性效果
                    StatEffects.refreshAllEffects(player);
                }
            }

            // 处理 BossBar 延迟移除
            BossBarDisplay.PendingRemovals.tick();

            // 每5分钟自动保存
            if (tickCounter % 6000 == 0) {
                StatManager.saveAll();
            }
        });
    }

    // ========== 玩家进服 ==========

    private static void registerPlayerJoin() {
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> {
            ServerPlayer player = handler.getPlayer();
            server.execute(() -> {
                StatManager.loadPlayerData(player);

                // 进服时刷新全部属性效果
                int healthLevel = StatManager.getLevel(player, StatType.HEALTH);
                int combatLevel = StatManager.getLevel(player, StatType.COMBAT_INSTINCT);
                StatEffects.applyHealthEffects(player, healthLevel);
                StatEffects.applyCombatInstinctEffects(player, combatLevel);
            });
        });
    }

    // ========== 玩家退服 ==========

    private static void registerPlayerDisconnect() {
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            ServerPlayer player = handler.getPlayer();
            StatManager.removePlayerData(player);
            BossBarDisplay.removeAllForPlayer(player);
        });
    }

    // ========== 服务器停止 ==========

    private static void registerServerStopping() {
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            StatManager.saveAll();
            PlayerBasicStats.LOGGER.info("All player data saved on server stop");
        });
    }
}