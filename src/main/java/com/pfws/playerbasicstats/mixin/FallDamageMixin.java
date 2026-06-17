package com.pfws.playerbasicstats.mixin;

import com.pfws.playerbasicstats.stat.PlayerStatData;
import com.pfws.playerbasicstats.stat.StatEffects;
import com.pfws.playerbasicstats.stat.StatManager;
import com.pfws.playerbasicstats.stat.StatType;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Mixin - 修改摔落伤害，应用腿部锻炼摔落减伤
 */
@Mixin(LivingEntity.class)
public class FallDamageMixin {

    /**
     * 在 hurtServer 方法中修改伤害值，针对摔落伤害进行减免
     * 在伤害计算之后、实际应用之前修改 amount 参数。
     *
     * 目标方法: net.minecraft.world.entity.LivingEntity.hurtServer(ServerLevel, DamageSource, float)
     * 参数签名: (ServerLevel serverLevel, DamageSource damageSource, float amount)
     */
    @ModifyVariable(
            method = "hurtServer",
            at = @At("HEAD"),
            argsOnly = true,
            ordinal = 0
    )
    private float modifyFallDamage(float amount, net.minecraft.server.level.ServerLevel serverLevel,
                                    DamageSource damageSource) {
        // 获取 this
        LivingEntity self = (LivingEntity) (Object) this;

        if (!(self instanceof ServerPlayer player)) return amount;
        if (serverLevel.isClientSide()) return amount;

        // 只处理摔落伤害
        if (!damageSource.is(net.minecraft.tags.DamageTypeTags.IS_FALL)) return amount;

        PlayerStatData data = StatManager.getStatData(player, StatType.LEG_TRAINING);
        if (data == null || !data.isEffectsEnabled()) return amount;

        int level = data.getLevel();
        if (level <= 0) return amount;

        float reduced = StatEffects.reduceFallDamage(player, amount, level);
        return reduced;
    }
}