package com.pfws.playerbasicstats.mixin;

import com.pfws.playerbasicstats.config.StatsConfig;
import com.pfws.playerbasicstats.display.BossBarDisplay;
import com.pfws.playerbasicstats.stat.PlayerStatData;
import com.pfws.playerbasicstats.stat.StatManager;
import com.pfws.playerbasicstats.stat.StatType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Mixin - 玩家食用食物时获取健康进度。
 * 注入 LivingEntity.completeUsingItem() 方法。
 */
@Mixin(LivingEntity.class)
public class FoodEatMixin {

    @Inject(method = "completeUsingItem", at = @At("HEAD"))
    private void onCompleteUsingItem(CallbackInfo ci) {
        LivingEntity self = (LivingEntity) (Object) this;

        if (!(self instanceof ServerPlayer player)) return;
        if (player.level().isClientSide()) return;

        ItemStack stack = player.getUseItem();
        if (stack.isEmpty()) return;

        // 检查是否为食物
        FoodProperties foodProps = stack.get(DataComponents.FOOD);
        if (foodProps == null) return;

        StatsConfig config = StatManager.getConfig();
        if (config == null) return;

        PlayerStatData data = StatManager.getStatData(player, StatType.HEALTH);
        if (data == null || data.isMaxLevel(config)) return;

        // 计算食物进度值
        int progressGain = 0;
        String itemId = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();

        // 检查是否为高价值食物
        if (config.getStats().getHealth().getHighValueFoods().contains(itemId)) {
            progressGain = config.getStats().getHealth().getFoodProgress().getHighValue();
        } else {
            // 判断生食/熟食：熟食通常有更高的 nutrition 值或饱和度
            // 简单判断：nutrition >= 6 视为熟食
            int nutrition = foodProps.nutrition();
            if (nutrition >= 6) {
                progressGain = config.getStats().getHealth().getFoodProgress().getCooked();
            } else {
                progressGain = config.getStats().getHealth().getFoodProgress().getRaw();
            }
        }

        boolean leveledUp = StatManager.addProgress(player, StatType.HEALTH, progressGain);

        int level = StatManager.getLevel(player, StatType.HEALTH);
        int progress = StatManager.getProgress(player, StatType.HEALTH);
        int required = data.getRequiredProgressForNextLevel(config);

        if (leveledUp) {
            BossBarDisplay.showLevelUp(player, StatType.HEALTH, level);
            // 升级后刷新血量效果
            com.pfws.playerbasicstats.stat.StatEffects.applyHealthEffects(player, level);
        } else {
            BossBarDisplay.showProgress(player, StatType.HEALTH, level, progress, required);
        }
    }
}