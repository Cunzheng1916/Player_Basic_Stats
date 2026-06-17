package com.pfws.playerbasicstats;

import com.pfws.playerbasicstats.command.StatsAdminCommand;
import com.pfws.playerbasicstats.command.StatsCommand;
import com.pfws.playerbasicstats.config.StatsConfig;
import com.pfws.playerbasicstats.display.BossBarDisplay;
import com.pfws.playerbasicstats.event.StatEvents;
import com.pfws.playerbasicstats.stat.StatManager;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.server.MinecraftServer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Player Basic Stats - 玩家基础属性 Mod 主入口
 *
 * 一个纯服务端 Fabric Mod，为玩家提供 RPG 风格的属性成长系统：
 * - 健康（Health）：通过食用食物提升，增加最大血量上限
 * - 战斗本能（Combat Instinct）：通过攻击生物提升，增加攻速、凋零效果、伤害减免
 * - 腿部锻炼（Leg Training）：通过摔落伤害提升，减免摔落伤害、获得跳跃提升
 */
public class PlayerBasicStats implements ModInitializer {
    public static final String MOD_ID = "player_basic_stats";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static MinecraftServer serverInstance;

    @Override
    public void onInitialize() {
        LOGGER.info("========================================");
        LOGGER.info("Player Basic Stats v1.0.0 Initializing...");
        LOGGER.info("========================================");

        // 1. 加载配置
        StatsConfig config = StatsConfig.loadConfig();
        StatManager.init(config);
        BossBarDisplay.init(config);
        LOGGER.info("Config loaded successfully");

        // 2. 注册事件
        StatEvents.register();

        // 3. 注册命令
        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
            StatsCommand.register(dispatcher);
            StatsAdminCommand.register(dispatcher);
        });
        LOGGER.info("Commands registered: /playerstats, /statadmin");

        // 监控服务器实例获取
        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            serverInstance = server;
            LOGGER.info("Server instance captured");
        });

        net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            serverInstance = null;
        });

        LOGGER.info("========================================");
        LOGGER.info("Player Basic Stats Initialized!");
        LOGGER.info("========================================");
    }

    public static MinecraftServer getServer() {
        return serverInstance;
    }
}