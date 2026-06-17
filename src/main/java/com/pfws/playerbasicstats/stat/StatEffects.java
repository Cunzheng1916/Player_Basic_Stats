package com.pfws.playerbasicstats.stat;

import com.pfws.playerbasicstats.config.StatsConfig;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

import java.util.Random;

/**
 * 属性效果应用器 - 根据等级从配置读取效果数值并应用到玩家。
 */
public class StatEffects {

    private static final Random RANDOM = new Random();

    /**
     * 应用健康属性效果（最大血量加成）
     */
    public static void applyHealthEffects(ServerPlayer player, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        StatsConfig.HealthLevel healthLevel = getHealthLevel(config, level);
        if (healthLevel == null) return;

        double bonus = healthLevel.getMaxHealthBonus();
        // 通过玩家属性修改最大生命值
        var attribute = player.getAttribute(Attributes.MAX_HEALTH);
        if (attribute != null) {
            // 移除旧的 modifier 并添加新的
            attribute.removeModifier(StatAttributeModifiers.HEALTH_BONUS_ID);
            if (bonus > 0) {
                AttributeModifier modifier = new AttributeModifier(
                        StatAttributeModifiers.HEALTH_BONUS_ID,
                        bonus,
                        AttributeModifier.Operation.ADD_VALUE
                );
                attribute.addPermanentModifier(modifier);
            }
            // 确保当前血量不超过上限
            if (player.getHealth() > player.getMaxHealth()) {
                player.setHealth(player.getMaxHealth());
            }
        }
    }

    /**
     * 处理中毒抗性（在 tick 中调用）
     */
    public static void processPoisonResist(ServerPlayer player, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        PlayerStatData data = StatManager.getStatData(player, StatType.HEALTH);
        if (data == null || !data.isEffectsEnabled()) return;

        StatsConfig.HealthLevel healthLevel = getHealthLevel(config, level);
        if (healthLevel == null) return;

        int baseChance = healthLevel.getPoisonResistChance();
        if (baseChance <= 0) return;

        MobEffectInstance poison = player.getEffect(MobEffects.POISON);
        if (poison == null) return;

        // 每过2秒（40 tick）判断一次，这里简化：每 tick 调用由外部控制频率
        // 实际由 StatEvents 中的 tick 控制每秒判断
        double currentChance = Math.min(
                baseChance + (double) healthLevel.getPoisonResistIncrement() / 100.0,
                (double) healthLevel.getPoisonResistMax() / 100.0
        );

        if (RANDOM.nextDouble() < currentChance) {
            player.removeEffect(MobEffects.POISON);
        }
    }

    /**
     * 应用战斗本能效果 - 攻击速度加成
     */
    public static void applyCombatInstinctEffects(ServerPlayer player, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        StatsConfig.CombatInstinctLevel ciLevel = getCombatInstinctLevel(config, level);
        if (ciLevel == null) return;

        double speedBonus = ciLevel.getAttackSpeedBonus() / 100.0;
        var attribute = player.getAttribute(Attributes.ATTACK_SPEED);
        if (attribute != null) {
            attribute.removeModifier(StatAttributeModifiers.ATTACK_SPEED_BONUS_ID);
            if (speedBonus > 0) {
                AttributeModifier modifier = new AttributeModifier(
                        StatAttributeModifiers.ATTACK_SPEED_BONUS_ID,
                        speedBonus,
                        AttributeModifier.Operation.MULTIPLY_BASE
                );
                attribute.addPermanentModifier(modifier);
            }
        }
    }

    /**
     * 处理战斗本能 - 攻击时凋零效果
     */
    public static void procWitherOnAttack(ServerPlayer attacker, LivingEntity target, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        StatsConfig.CombatInstinctLevel ciLevel = getCombatInstinctLevel(config, level);
        if (ciLevel == null) return;

        int witherChance = ciLevel.getWitherChance();
        if (witherChance <= 0) return;

        if (RANDOM.nextInt(100) < witherChance) {
            int duration = ciLevel.getWitherDuration() * 20; // 秒转 tick
            int witherLevel = ciLevel.getWitherLevel();
            target.addEffect(new MobEffectInstance(
                    MobEffects.WITHER,
                    duration,
                    witherLevel,
                    false,
                    true,
                    true
            ));
        }
    }

    /**
     * 处理战斗本能 - 受到伤害时减免
     * @return 减免后的伤害值
     */
    public static float procDamageBlock(ServerPlayer player, float damage, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return damage;

        StatsConfig.CombatInstinctLevel ciLevel = getCombatInstinctLevel(config, level);
        if (ciLevel == null) return damage;

        int threshold = ciLevel.getDamageBlockThreshold();
        int blockChance = ciLevel.getDamageBlockChance();
        int blockRatio = ciLevel.getDamageBlockRatio();

        if (threshold <= 0 || blockChance <= 0) return damage;
        if (damage <= threshold) return damage;

        if (RANDOM.nextInt(100) < blockChance) {
            return damage * (1.0f - blockRatio / 100.0f);
        }
        return damage;
    }

    /**
     * 应用腿部锻炼效果 - 摔落伤害减免
     * @return 减免后的摔落伤害值
     */
    public static float reduceFallDamage(ServerPlayer player, float fallDamage, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return fallDamage;

        PlayerStatData data = StatManager.getStatData(player, StatType.LEG_TRAINING);
        if (data == null || !data.isEffectsEnabled()) return fallDamage;

        StatsConfig.LegTrainingLevel ltLevel = getLegTrainingLevel(config, level);
        if (ltLevel == null) return fallDamage;

        int reduction = ltLevel.getFallDamageReduction();
        if (reduction <= 0) return fallDamage;

        return fallDamage * (1.0f - reduction / 100.0f);
    }

    /**
     * 应用腿部锻炼效果 - 跳跃提升
     */
    public static void procJumpBoostOnFall(ServerPlayer player, int level) {
        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        PlayerStatData data = StatManager.getStatData(player, StatType.LEG_TRAINING);
        if (data == null || !data.isEffectsEnabled()) return;

        StatsConfig.LegTrainingLevel ltLevel = getLegTrainingLevel(config, level);
        if (ltLevel == null) return;

        int duration = ltLevel.getJumpBoostDuration();
        if (duration <= 0) return;

        player.addEffect(new MobEffectInstance(
                MobEffects.JUMP,
                duration * 20,
                ltLevel.getJumpBoostLevel(),
                false,
                true,
                true
        ));
    }

    /**
     * 刷新全部属性效果
     */
    public static void refreshAllEffects(ServerPlayer player) {
        int healthLevel = StatManager.getLevel(player, StatType.HEALTH);
        int combatLevel = StatManager.getLevel(player, StatType.COMBAT_INSTINCT);
        int legLevel = StatManager.getLevel(player, StatType.LEG_TRAINING);

        applyHealthEffects(player, healthLevel);
        applyCombatInstinctEffects(player, combatLevel);
    }

    // ========== 配置查找辅助 ==========

    private static StatsConfig.HealthLevel getHealthLevel(StatsConfig config, int level) {
        for (StatsConfig.HealthLevel lv : config.getStats().getHealth().getLevels()) {
            if (lv.getLevel() == level) return lv;
        }
        return null;
    }

    private static StatsConfig.CombatInstinctLevel getCombatInstinctLevel(StatsConfig config, int level) {
        for (StatsConfig.CombatInstinctLevel lv : config.getStats().getCombatInstinct().getLevels()) {
            if (lv.getLevel() == level) return lv;
        }
        return null;
    }

    private static StatsConfig.LegTrainingLevel getLegTrainingLevel(StatsConfig config, int level) {
        for (StatsConfig.LegTrainingLevel lv : config.getStats().getLegTraining().getLevels()) {
            if (lv.getLevel() == level) return lv;
        }
        return null;
    }

    /**
     * 属性修改器 ID 常量
     */
    public static class StatAttributeModifiers {
        public static final net.minecraft.resources.ResourceLocation HEALTH_BONUS_ID =
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("player_basic_stats", "health_bonus");
        public static final net.minecraft.resources.ResourceLocation ATTACK_SPEED_BONUS_ID =
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("player_basic_stats", "attack_speed_bonus");
    }
}