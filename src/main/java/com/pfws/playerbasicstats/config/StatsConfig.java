package com.pfws.playerbasicstats.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.annotations.SerializedName;
import com.pfws.playerbasicstats.PlayerBasicStats;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * 配置管理类 - 从 JSON 文件加载属性配置，支持 /statadmin reload 热重载
 */
public class StatsConfig {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = FabricLoader.getInstance()
            .getConfigDir().resolve("player_basic_stats").resolve("config.json");

    @SerializedName("displaySettings")
    private DisplaySettings displaySettings = new DisplaySettings();

    @SerializedName("stats")
    private StatsBlock stats = new StatsBlock();

    // ---- Display ----

    public DisplaySettings getDisplaySettings() {
        return displaySettings;
    }

    public static class DisplaySettings {
        @SerializedName("progressBarInterval")
        private int progressBarInterval = 50;

        @SerializedName("progressBarDuration")
        private int progressBarDuration = 2;

        @SerializedName("levelUpBarDuration")
        private int levelUpBarDuration = 5;

        public int getProgressBarInterval() { return progressBarInterval; }
        public int getProgressBarDuration() { return progressBarDuration; }
        public int getLevelUpBarDuration() { return levelUpBarDuration; }

        public void setProgressBarInterval(int v) { this.progressBarInterval = v; }
        public void setProgressBarDuration(int v) { this.progressBarDuration = v; }
        public void setLevelUpBarDuration(int v) { this.levelUpBarDuration = v; }
    }

    // ---- Stats Block ----

    public StatsBlock getStats() { return stats; }

    public static class StatsBlock {
        @SerializedName("health")
        private HealthConfig health = new HealthConfig();

        @SerializedName("combatInstinct")
        private CombatInstinctConfig combatInstinct = new CombatInstinctConfig();

        @SerializedName("legTraining")
        private LegTrainingConfig legTraining = new LegTrainingConfig();

        public HealthConfig getHealth() { return health; }
        public CombatInstinctConfig getCombatInstinct() { return combatInstinct; }
        public LegTrainingConfig getLegTraining() { return legTraining; }
    }

    // ---- Health ----

    public static class HealthConfig {
        @SerializedName("name")
        private String name = "健康";

        @SerializedName("levels")
        private List<HealthLevel> levels = new ArrayList<>();

        @SerializedName("foodProgress")
        private FoodProgress foodProgress = new FoodProgress();

        @SerializedName("highValueFoods")
        private List<String> highValueFoods = new ArrayList<>();

        public String getName() { return name; }
        public List<HealthLevel> getLevels() { return levels; }
        public FoodProgress getFoodProgress() { return foodProgress; }
        public List<String> getHighValueFoods() { return highValueFoods; }
    }

    public static class FoodProgress {
        @SerializedName("raw")
        private int raw = 2;

        @SerializedName("cooked")
        private int cooked = 3;

        @SerializedName("highValue")
        private int highValue = 5;

        public int getRaw() { return raw; }
        public int getCooked() { return cooked; }
        public int getHighValue() { return highValue; }
    }

    public static class HealthLevel {
        @SerializedName("level")
        private int level = 0;

        @SerializedName("requiredProgress")
        private int requiredProgress = 0;

        @SerializedName("maxHealthBonus")
        private int maxHealthBonus = 0;

        @SerializedName("poisonResistChance")
        private int poisonResistChance = 0;

        @SerializedName("poisonResistIncrement")
        private int poisonResistIncrement = 0;

        @SerializedName("poisonResistInterval")
        private int poisonResistInterval = 0;

        @SerializedName("poisonResistMax")
        private int poisonResistMax = 0;

        public int getLevel() { return level; }
        public int getRequiredProgress() { return requiredProgress; }
        public int getMaxHealthBonus() { return maxHealthBonus; }
        public int getPoisonResistChance() { return poisonResistChance; }
        public int getPoisonResistIncrement() { return poisonResistIncrement; }
        public int getPoisonResistInterval() { return poisonResistInterval; }
        public int getPoisonResistMax() { return poisonResistMax; }
    }

    // ---- Combat Instinct ----

    public static class CombatInstinctConfig {
        @SerializedName("name")
        private String name = "战斗本能";

        @SerializedName("levels")
        private List<CombatInstinctLevel> levels = new ArrayList<>();

        public String getName() { return name; }
        public List<CombatInstinctLevel> getLevels() { return levels; }
    }

    public static class CombatInstinctLevel {
        @SerializedName("level")
        private int level = 0;

        @SerializedName("requiredProgress")
        private int requiredProgress = 0;

        @SerializedName("attackSpeedBonus")
        private int attackSpeedBonus = 0;

        @SerializedName("witherChance")
        private int witherChance = 0;

        @SerializedName("witherDuration")
        private int witherDuration = 0;

        @SerializedName("witherLevel")
        private int witherLevel = 0;

        @SerializedName("damageBlockThreshold")
        private int damageBlockThreshold = 0;

        @SerializedName("damageBlockChance")
        private int damageBlockChance = 0;

        @SerializedName("damageBlockRatio")
        private int damageBlockRatio = 0;

        public int getLevel() { return level; }
        public int getRequiredProgress() { return requiredProgress; }
        public int getAttackSpeedBonus() { return attackSpeedBonus; }
        public int getWitherChance() { return witherChance; }
        public int getWitherDuration() { return witherDuration; }
        public int getWitherLevel() { return witherLevel; }
        public int getDamageBlockThreshold() { return damageBlockThreshold; }
        public int getDamageBlockChance() { return damageBlockChance; }
        public int getDamageBlockRatio() { return damageBlockRatio; }
    }

    // ---- Leg Training ----

    public static class LegTrainingConfig {
        @SerializedName("name")
        private String name = "腿部锻炼";

        @SerializedName("levels")
        private List<LegTrainingLevel> levels = new ArrayList<>();

        @SerializedName("fallProgressPerDamage")
        private int fallProgressPerDamage = 4;

        @SerializedName("maxProgressPerFall")
        private int maxProgressPerFall = 12;

        public String getName() { return name; }
        public List<LegTrainingLevel> getLevels() { return levels; }
        public int getFallProgressPerDamage() { return fallProgressPerDamage; }
        public int getMaxProgressPerFall() { return maxProgressPerFall; }
    }

    public static class LegTrainingLevel {
        @SerializedName("level")
        private int level = 0;

        @SerializedName("requiredProgress")
        private int requiredProgress = 0;

        @SerializedName("fallDamageReduction")
        private int fallDamageReduction = 0;

        @SerializedName("jumpBoostDuration")
        private int jumpBoostDuration = 0;

        @SerializedName("jumpBoostLevel")
        private int jumpBoostLevel = 0;

        public int getLevel() { return level; }
        public int getRequiredProgress() { return requiredProgress; }
        public int getFallDamageReduction() { return fallDamageReduction; }
        public int getJumpBoostDuration() { return jumpBoostDuration; }
        public int getJumpBoostLevel() { return jumpBoostLevel; }
    }

    // ---- I/O ----

    public static StatsConfig loadConfig() {
        if (Files.exists(CONFIG_PATH)) {
            try {
                String json = Files.readString(CONFIG_PATH);
                return GSON.fromJson(json, StatsConfig.class);
            } catch (IOException e) {
                PlayerBasicStats.LOGGER.error("Failed to load config, using defaults", e);
            }
        }
        // 首次运行时生成默认配置文件
        StatsConfig defaultCfg = new StatsConfig();
        defaultCfg.saveConfig();
        return defaultCfg;
    }

    public void saveConfig() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            Files.writeString(CONFIG_PATH, GSON.toJson(this));
        } catch (IOException e) {
            PlayerBasicStats.LOGGER.error("Failed to save config", e);
        }
    }
}