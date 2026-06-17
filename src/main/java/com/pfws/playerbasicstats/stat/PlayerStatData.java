package com.pfws.playerbasicstats.stat;

import com.pfws.playerbasicstats.config.StatsConfig;

/**
 * 玩家单个属性的运行时数据。
 * 由 StatManager 统一从 NBT 读写。
 */
public class PlayerStatData {

    private final StatType type;
    private int level;
    private int progress;
    private boolean effectsEnabled;

    public PlayerStatData(StatType type) {
        this.type = type;
        this.level = 0;
        this.progress = 0;
        this.effectsEnabled = true;
    }

    public StatType getType() { return type; }
    public int getLevel() { return level; }
    public int getProgress() { return progress; }
    public boolean isEffectsEnabled() { return effectsEnabled; }

    public void setLevel(int level) { this.level = level; }
    public void setProgress(int progress) { this.progress = progress; }
    public void setEffectsEnabled(boolean enabled) { this.effectsEnabled = enabled; }

    /**
     * 增加进度，返回是否升级。
     */
    public boolean addProgress(int amount, StatsConfig config) {
        this.progress += amount;
        int maxLevel = getMaxLevel(config);
        // 循环检查升级（一次性可能升多级）
        int newLevel = this.level;
        int remainingProgress = this.progress;
        while (newLevel < maxLevel) {
            int required = getRequiredProgressForLevel(newLevel + 1, config);
            if (required > 0 && remainingProgress >= required) {
                remainingProgress -= required;
                newLevel++;
            } else {
                break;
            }
        }
        if (newLevel > this.level) {
            this.level = newLevel;
            this.progress = remainingProgress;
            return true;
        }
        return false;
    }

    /**
     * 获取指定等级的解锁需求进度（从配置读取）
     */
    private int getRequiredProgressForLevel(int targetLevel, StatsConfig config) {
        StatsConfig.StatsBlock stats = config.getStats();
        switch (this.type) {
            case HEALTH:
                for (StatsConfig.HealthLevel lv : stats.getHealth().getLevels()) {
                    if (lv.getLevel() == targetLevel) return lv.getRequiredProgress();
                }
                break;
            case COMBAT_INSTINCT:
                for (StatsConfig.CombatInstinctLevel lv : stats.getCombatInstinct().getLevels()) {
                    if (lv.getLevel() == targetLevel) return lv.getRequiredProgress();
                }
                break;
            case LEG_TRAINING:
                for (StatsConfig.LegTrainingLevel lv : stats.getLegTraining().getLevels()) {
                    if (lv.getLevel() == targetLevel) return lv.getRequiredProgress();
                }
                break;
        }
        return Integer.MAX_VALUE;
    }

    /**
     * 获取当前等级所需的升级进度
     */
    public int getRequiredProgressForNextLevel(StatsConfig config) {
        return getRequiredProgressForLevel(this.level + 1, config);
    }

    private int getMaxLevel(StatsConfig config) {
        StatsConfig.StatsBlock stats = config.getStats();
        switch (this.type) {
            case HEALTH: return stats.getHealth().getLevels().size() - 1;
            case COMBAT_INSTINCT: return stats.getCombatInstinct().getLevels().size() - 1;
            case LEG_TRAINING: return stats.getLegTraining().getLevels().size() - 1;
        }
        return 0;
    }

    /**
     * 是否已满级
     */
    public boolean isMaxLevel(StatsConfig config) {
        return level >= getMaxLevel(config);
    }
}