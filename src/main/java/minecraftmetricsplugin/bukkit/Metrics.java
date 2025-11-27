package minecraftmetricsplugin.bukkit;

import com.google.gson.JsonObject;
import minecraftmetricsplugin.MetricsBase;
import minecraftmetricsplugin.config.MetricsConfig;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

import java.lang.reflect.Method;
import java.util.Collection;
import java.util.logging.Logger;

/**
 * Bukkit/Spigot/Paper/Folia metrics class
 */
public class Metrics {

    private final JavaPlugin plugin;
    private final MetricsBase metricsBase;
    private static final Logger logger = Logger.getLogger("MinecraftMetricsPlugin");

    /**
     * Creates a new Metrics instance
     *
     * @param plugin The plugin instance
     * @param serviceId The id of the service (plugin)
     * Get your ID at https://minecraftmetrics.net/plugins
     */
    public Metrics(JavaPlugin plugin, String serviceId) {

        this.plugin = plugin;
        // Get the config
        MetricsConfig config = new MetricsConfig(
                plugin.getDataFolder().getParentFile().getParentFile(),
                logger
        );

        // Initialize metrics base
        this.metricsBase = new MetricsBase(
                logger,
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
     * Appends platform-specific data (Bukkit/Spigot/Paper/Folia info)
     *
     * @return The platform data
     */
    private JsonObject appendPlatformData() {
        JsonObject platformData = new JsonObject();
        // Server software
        String serverSoftware = detectServerSoftware();
        platformData.addProperty("serverType", "bukkit");
        platformData.addProperty("serverSoftware", serverSoftware);
        // Minecraft version
        String minecraftVersion = Bukkit.getVersion();
        // Extract just the version number (e.g., "1.20.4" from "git-Paper-123 (MC: 1.20.4)")
        if (minecraftVersion.contains("MC: ")) {
            minecraftVersion = minecraftVersion.substring(minecraftVersion.indexOf("MC: ") + 4);
            minecraftVersion = minecraftVersion.substring(0, minecraftVersion.indexOf(")"));
        }
        platformData.addProperty("minecraftVersion", minecraftVersion);
        // Server version (e.g., "git-Paper-123")
        platformData.addProperty("serverVersion", Bukkit.getVersion());
        // Java version
        platformData.addProperty("javaVersion", System.getProperty("java.version"));
        // OS info
        platformData.addProperty("osName", System.getProperty("os.name"));
        platformData.addProperty("osArch", System.getProperty("os.arch"));
        platformData.addProperty("osVersion", System.getProperty("os.version"));
        // Core count
        platformData.addProperty("coreCount", Runtime.getRuntime().availableProcessors());
        // Player count
        int playerAmount;
        try {
            Method onlinePlayersMethod = Class.forName("org.bukkit.Server").getMethod("getOnlinePlayers");
            playerAmount = onlinePlayersMethod.getReturnType().equals(Collection.class)
                    ? ((Collection<?>) onlinePlayersMethod.invoke(Bukkit.getServer())).size()
                    : ((Player[]) onlinePlayersMethod.invoke(Bukkit.getServer())).length;
        } catch (Exception e) {
            playerAmount = Bukkit.getOnlinePlayers().size();
        }
        platformData.addProperty("playerCount", playerAmount);
        // Online mode
        platformData.addProperty("onlineMode", Bukkit.getOnlineMode());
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
     * @return true if the plugin is enabled, false otherwise
     */
    private Boolean checkServiceEnabled() {
        return plugin.isEnabled();
    }

    /**
     * Detects the server software (Bukkit, Spigot, Paper, Folia, etc.)
     *
     * @return The server software name
     */
    private String detectServerSoftware() {
        String version = Bukkit.getVersion();
        // Check for Folia (multithreaded Paper fork)
        if (isFolia()) {
            return "Folia";
        }
        // Check for Paper
        if (version.contains("Paper")) {
            return "Paper";
        }
        // Check for Spigot
        if (version.contains("Spigot")) {
            return "Spigot";
        }
        // Check for Purpur (Paper fork)
        if (version.contains("Purpur")) {
            return "Purpur";
        }
        // Default to Bukkit
        return "Bukkit";
    }

    /**
     * Checks if the server is running Folia
     *
     * @return true if running on Folia, false otherwise
     */
    private boolean isFolia() {
        try {
            Class.forName("io.papermc.paper.threadedregions.RegionizedServer");
            return true;
        } catch (ClassNotFoundException e) {
            return false;
        }
    }
}