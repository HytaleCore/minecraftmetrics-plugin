package minecraftmetricsplugin.bungeecord;

import com.google.gson.JsonObject;
import minecraftmetricsplugin.MetricsBase;
import minecraftmetricsplugin.config.MetricsConfig;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.plugin.Plugin;
import java.util.logging.Logger;

/**
 * BungeeCord metrics class
 */
public class Metrics {

    private final Plugin plugin;
    private final MetricsBase metricsBase;
    private static final Logger logger = Logger.getLogger("MinecraftMetricsPlugin");

    /**
     * Creates a new Metrics instance
     *
     * @param plugin The plugin instance
     * @param serviceId The id of the service (plugin)
     * Get your ID at https://minecraftmetrics.net/plugins
     */
    public Metrics(Plugin plugin, String serviceId) {
        this.plugin = plugin;
        // Get the config
        MetricsConfig config = new MetricsConfig(
            plugin.getDataFolder().getParentFile(),
                logger
        );
        // Initialize metrics base
        this.metricsBase = new MetricsBase(
            plugin.getLogger(),
            serviceId,
            config,
            this::appendPlatformData,
            this::appendServiceData,
            this::checkServiceEnabled
        );
    }

    /**
     * Shuts down the metrics
     */
    public void shutdown() {
        metricsBase.shutdown();
    }

    /**
     * Appends platform-specific data (BungeeCord info)
     *
     * @return The platform data
     */
    private JsonObject appendPlatformData() {
        JsonObject platformData = new JsonObject();
        // Server software
        platformData.addProperty("serverType", "bungee");
        platformData.addProperty("serverSoftware", "BungeeCord");
        // BungeeCord version
        platformData.addProperty("serverVersion", ProxyServer.getInstance().getVersion());
        // Java version
        platformData.addProperty("javaVersion", System.getProperty("java.version"));
        // OS info
        platformData.addProperty("osName", System.getProperty("os.name"));
        platformData.addProperty("osArch", System.getProperty("os.arch"));
        platformData.addProperty("osVersion", System.getProperty("os.version"));
        // Core count
        platformData.addProperty("coreCount", Runtime.getRuntime().availableProcessors());
        // Player count
        platformData.addProperty("playerCount", ProxyServer.getInstance().getOnlineCount());
        // Online mode
        platformData.addProperty("onlineMode", ProxyServer.getInstance().getConfig().isOnlineMode());
        return platformData;
    }

    /**
     * Appends service-specific data (plugin info)
     *
     * @return The service data
     */
    private JsonObject appendServiceData() {
        JsonObject serviceData = new JsonObject();
        // Plugin version
        serviceData.addProperty("pluginVersion", plugin.getDescription().getVersion());
        return serviceData;
    }

    /**
     * Checks if the service (plugin) is still enabled
     *
     * @return Always true for BungeeCord plugins
     */
    private Boolean checkServiceEnabled() {
        // BungeeCord doesn't have a isEnabled() method, so we assume it's always enabled
        return true;
    }
}
