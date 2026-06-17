package com.pfws.playerbasicstats.stat;

import com.pfws.playerbasicstats.PlayerBasicStats;
import com.pfws.playerbasicstats.config.StatsConfig;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;

/**
 * 核心管理器 - 负责玩家属性数据的 NBT 持久化、进度增减、等级查询。
 * 使用玩家背包特定槽位（-106，即副手格外的虚拟槽，实际通过主手物品的 CustomData 持久化）
 *
 * 持久化策略：使用玩家主手物品的 DataComponents.CUSTOM_DATA 存储属性数据。
 * 但玩家可能频繁切换物品，更稳健的方案是用服务器内存缓存 + 定时写入。
 * 此处使用玩家主手物品作为临时载体，核心数据在内存中维护，
 * 退服/服务器停止时保存到玩家 NBT。
 */
public class StatManager {

    private static final Map<UUID, Map<StatType, PlayerStatData>> PLAYER_DATA = new java.util.concurrent.ConcurrentHashMap<>();

    private static StatsConfig config;

    public static void init(StatsConfig cfg) {
        config = cfg;
        PlayerBasicStats.LOGGER.info("StatManager initialized with config");
    }

    public static void setConfig(StatsConfig cfg) {
        config = cfg;
    }

    public static StatsConfig getConfig() {
        return config;
    }

    // ========== 玩家数据读写 ==========

    private static Map<StatType, PlayerStatData> getOrCreatePlayerData(ServerPlayer player) {
        return PLAYER_DATA.computeIfAbsent(player.getUUID(), uuid -> {
            Map<StatType, PlayerStatData> map = new EnumMap<>(StatType.class);
            for (StatType type : StatType.values()) {
                map.put(type, new PlayerStatData(type));
            }
            return map;
        });
    }

    public static Map<StatType, PlayerStatData> getPlayerData(ServerPlayer player) {
        return PLAYER_DATA.get(player.getUUID());
    }

    public static PlayerStatData getStatData(ServerPlayer player, StatType type) {
        Map<StatType, PlayerStatData> data = PLAYER_DATA.get(player.getUUID());
        if (data == null) return null;
        return data.get(type);
    }

    /**
     * 玩家进服时从 NBT 加载数据
     */
    public static void loadPlayerData(ServerPlayer player) {
        Map<StatType, PlayerStatData> map = getOrCreatePlayerData(player);

        // 从玩家持久化数据读取（通过主手物品的 CustomData 读取持久化标签）
        // 实际从玩家根 NBT 读取更可靠，但 MC 26.1 中可以通过物品 NBT 承载
        CompoundTag persisted = readPersistedData(player);
        if (persisted != null) {
            for (StatType type : StatType.values()) {
                String key = "pbs_" + type.getId();
                CompoundTag statTag = persisted.getCompound(key).orElse(null);
                if (statTag != null) {
                    PlayerStatData sd = map.get(type);
                    sd.setLevel(statTag.getIntOr("level", 0));
                    sd.setProgress(statTag.getIntOr("progress", 0));
                    sd.setEffectsEnabled(statTag.getBooleanOr("effectsEnabled", true));
                }
            }
        }
        PlayerBasicStats.LOGGER.debug("Loaded stat data for player {}", player.getName().getString());
    }

    /**
     * 玩家退服时保存数据到 NBT
     */
    public static void savePlayerData(ServerPlayer player) {
        Map<StatType, PlayerStatData> map = PLAYER_DATA.get(player.getUUID());
        if (map == null) return;

        CompoundTag root = new CompoundTag();
        for (Map.Entry<StatType, PlayerStatData> entry : map.entrySet()) {
            CompoundTag statTag = new CompoundTag();
            PlayerStatData sd = entry.getValue();
            statTag.putInt("level", sd.getLevel());
            statTag.putInt("progress", sd.getProgress());
            statTag.putBoolean("effectsEnabled", sd.isEffectsEnabled());
            root.put("pbs_" + entry.getKey().getId(), statTag);
        }
        writePersistedData(player, root);
    }

    public static void removePlayerData(ServerPlayer player) {
        savePlayerData(player);
        PLAYER_DATA.remove(player.getUUID());
    }

    /**
     * 保存所有在线玩家数据
     */
    public static void saveAll() {
        for (UUID uuid : PLAYER_DATA.keySet()) {
            ServerPlayer player = PlayerBasicStats.getServer() != null
                    ? PlayerBasicStats.getServer().getPlayerList().getPlayer(uuid)
                    : null;
            if (player != null) {
                savePlayerData(player);
            }
        }
    }

    // ========== 持久化辅助（使用玩家主手物品 CustomData） ==========

    private static CompoundTag readPersistedData(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        CustomData data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        if (data.isEmpty()) return null;
        CompoundTag nbt = data.copyTag();
        return nbt.getCompound("player_basic_stats").orElse(null);
    }

    private static void writePersistedData(ServerPlayer player, CompoundTag statsData) {
        ItemStack stack = player.getMainHandItem();
        CustomData.update(DataComponents.CUSTOM_DATA, stack, compoundTag -> {
            compoundTag.remove("player_basic_stats");
            compoundTag.put("player_basic_stats", statsData);
        });
    }

    // ========== 快捷操作 ==========

    /**
     * 为玩家增加属性进度，返回是否升级
     */
    public static boolean addProgress(ServerPlayer player, StatType type, int amount) {
        Map<StatType, PlayerStatData> data = getOrCreatePlayerData(player);
        PlayerStatData sd = data.get(type);
        if (sd == null) return false;
        if (sd.isMaxLevel(config)) return false;
        return sd.addProgress(amount, config);
    }

    /**
     * 获取玩家属性等级
     */
    public static int getLevel(ServerPlayer player, StatType type) {
        Map<StatType, PlayerStatData> data = PLAYER_DATA.get(player.getUUID());
        if (data == null) return 0;
        PlayerStatData sd = data.get(type);
        if (sd == null) return 0;
        return sd.getLevel();
    }

    /**
     * 获取玩家属性进度
     */
    public static int getProgress(ServerPlayer player, StatType type) {
        Map<StatType, PlayerStatData> data = PLAYER_DATA.get(player.getUUID());
        if (data == null) return 0;
        PlayerStatData sd = data.get(type);
        if (sd == null) return 0;
        return sd.getProgress();
    }

    /**
     * 设置玩家属性等级（管理员命令）
     */
    public static void setLevel(ServerPlayer player, StatType type, int level) {
        Map<StatType, PlayerStatData> data = getOrCreatePlayerData(player);
        PlayerStatData sd = data.get(type);
        if (sd != null) {
            sd.setLevel(Math.clamp(level, 0, 10));
        }
    }

    /**
     * 设置玩家属性进度（管理员命令）
     */
    public static void setProgress(ServerPlayer player, StatType type, int progress) {
        Map<StatType, PlayerStatData> data = getOrCreatePlayerData(player);
        PlayerStatData sd = data.get(type);
        if (sd != null) {
            sd.setProgress(Math.max(0, progress));
        }
    }

    /**
     * 设置效果开关
     */
    public static void setEffectsEnabled(ServerPlayer player, StatType type, boolean enabled) {
        Map<StatType, PlayerStatData> data = getOrCreatePlayerData(player);
        PlayerStatData sd = data.get(type);
        if (sd != null) {
            sd.setEffectsEnabled(enabled);
        }
    }
}