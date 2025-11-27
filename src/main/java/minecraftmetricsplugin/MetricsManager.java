package minecraftmetricsplugin;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import minecraftmetricsplugin.config.MetricsConfig;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.*;
import java.util.logging.Level;
import java.util.logging.Logger;
import java.util.zip.GZIPOutputStream;

/**
 * Singleton manager that coordinates metrics collection for all registered plugins
 * Sends a single batched request for all plugins instead of individual requests
 */
public class MetricsManager {

    // The version of the Metrics class
    public static final String METRICS_VERSION = "1.0.0";

    // The url to which the data is sent
    private static final String URL = "https://api.minecraftmetrics.net/api/plugin";

    // Singleton instance
    private static MetricsManager instance;

    // The logger
    private final Logger logger;

    // The config instance
    private final MetricsConfig config;

    // The server UUID
    private final String serverUUID;

    // Map of registered services (serviceId -> MetricsBase)
    private final Map<String, MetricsBase> registeredServices;

    // The scheduler to submit data
    private final ScheduledExecutorService scheduler;

    // Platform-specific data appender (shared across all plugins on same platform)
    private Callable<JsonObject> platformDataAppender;

    private MetricsManager(Logger logger, MetricsConfig config) {
        this.logger = logger;
        this.config = config;
        this.serverUUID = config.getServerUUID();
        this.registeredServices = new ConcurrentHashMap<>();

        if (!config.isEnabled()) {
            scheduler = null;
            return;
        }

        scheduler = Executors.newScheduledThreadPool(1, task -> {
            Thread thread = new Thread(task, "MinecraftMetricsPlugin-Scheduler");
            thread.setDaemon(true);
            return thread;
        });

        // Add randomness to prevent all servers from sending data at the same time
        // This prevents thundering herd problem when many servers reboot simultaneously
        java.util.Random random = new java.util.Random();
        // Initial delay: 2-10 minutes (randomized)
        int initialDelayMinutes = 2 + random.nextInt(9); // 2 to 10 minutes
        // Interval: 25-35 minutes (30 ± 5 minutes randomized)
        // This ensures we still get roughly 30-minute intervals but spread out
        int intervalMinutes = 25 + random.nextInt(11); // 25 to 35 minutes
        // Submit data every ~30 minutes with randomization
        scheduler.scheduleAtFixedRate(() -> {
                sendBatchedData();
            },
            initialDelayMinutes, // Randomized initial delay (2-10 minutes)
            intervalMinutes, // Randomized interval (25-35 minutes)
            TimeUnit.MINUTES
        );

    }

    /**
     * Gets or creates the singleton instance
     *
     * @param logger The logger
     * @param config The metrics configuration
     * @return The MetricsManager instance
     */
    public static synchronized MetricsManager getInstance(Logger logger, MetricsConfig config) {
        if (instance == null) {
            instance = new MetricsManager(logger, config);
        }
        return instance;
    }

    /**
     * Registers a service (plugin) with the metrics system
     *
     * @param metricsBase The MetricsBase instance for this service
     */
    public void registerService(MetricsBase metricsBase) {
        registeredServices.put(metricsBase.getServiceId(), metricsBase);
        logger.info("Registered plugin " + metricsBase.getServiceId() + " with MinecraftMetrics");
    }

    /**
     * Unregisters a service (plugin) from the metrics system
     *
     * @param serviceId The service ID to unregister
     */
    public void unregisterService(String serviceId) {
        registeredServices.remove(serviceId);
        logger.info("Unregistered plugin " + serviceId + " from MinecraftMetrics");
    }

    /**
     * Sets the platform data appender (called once by first plugin to register)
     *
     * @param appender The platform data appender
     */
    public void setPlatformDataAppender(Callable<JsonObject> appender) {
        if (this.platformDataAppender == null) {
            this.platformDataAppender = appender;
        }
    }

    /**
     * Shuts down the metrics system
     */
    public void shutdown() {
        if (scheduler != null) {
            scheduler.shutdown();
        }
        registeredServices.clear();
    }

    /**
     * Sends batched data for all registered plugins
     */
    private void sendBatchedData() {
        if (registeredServices.isEmpty()) {
            return;
        }
        // Remove disabled services
        registeredServices.entrySet().removeIf(entry -> {
            try {
                if (!entry.getValue().isServiceEnabled()) {
                    logger.info("Plugin " + entry.getKey() + " is disabled, removing from metrics");
                    return true;
                }
            } catch (Exception e) {
                logger.log(Level.WARNING, "Failed to check if service " + entry.getKey() + " is enabled", e);
            }
            return false;
        });
        final JsonObject data = getBatchedServerData();
        if (scheduler != null && !scheduler.isShutdown()) {
            scheduler.submit(() -> {
                try {
                    sendDataToServer(data);
                } catch (Exception e) {
                    if (config.shouldLogFailedRequests()) {
                        logger.log(Level.WARNING, "Could not submit batched metrics data", e);
                    }
                }
            });
        }
    }

    /**
     * Gets the batched server data for all registered plugins
     *
     * @return The batched data
     */
    private JsonObject getBatchedServerData() {
        JsonObject data = new JsonObject();

        // Add basic info
        data.addProperty("serverUUID", serverUUID);
        data.addProperty("metricsVersion", METRICS_VERSION);

        // Append platform data (shared across all plugins)
        try {
            if (platformDataAppender != null) {
                JsonObject platformData = platformDataAppender.call();
                for (String key : platformData.keySet()) {
                    data.add(key, platformData.get(key));
                }
            }
        } catch (Exception e) {
            logger.log(Level.WARNING, "Failed to append platform data", e);
        }

        // Create array of plugins
        JsonArray pluginsArray = new JsonArray();
        for (MetricsBase metricsBase : registeredServices.values()) {
            try {
                JsonObject pluginData = new JsonObject();
                pluginData.addProperty("pluginId", metricsBase.getServiceId());

                // Append service-specific data
                JsonObject serviceData = metricsBase.getServiceData();
                for (String key : serviceData.keySet()) {
                    pluginData.add(key, serviceData.get(key));
                }

                pluginsArray.add(pluginData);
            } catch (Exception e) {
                logger.log(Level.WARNING, "Failed to get data for plugin " + metricsBase.getServiceId(), e);
            }
        }

        data.add("plugins", pluginsArray);

        return data;
    }

    /**
     * Sends the data to the metrics backend
     *
     * @param data The data to send
     * @throws Exception If something went wrong
     */
    private void sendDataToServer(JsonObject data) throws Exception {
        if (config.shouldLogDataSent()) {
            logger.info("Sending batched data to MinecraftMetrics: " + data);
        }

        HttpURLConnection connection = (HttpURLConnection) new URL(URL).openConnection();

        // Compress the data to save bandwidth
        byte[] compressedData = compress(data.toString());

        // Add headers
        connection.setRequestMethod("POST");
        connection.addRequestProperty("Accept", "application/json");
        connection.addRequestProperty("Connection", "close");
        connection.addRequestProperty("Content-Encoding", "gzip");
        connection.addRequestProperty("Content-Length", String.valueOf(compressedData.length));
        connection.setRequestProperty("Content-Type", "application/json");
        connection.setRequestProperty("User-Agent", "MinecraftMetrics/" + METRICS_VERSION);

        // Send data
        connection.setDoOutput(true);
        try (DataOutputStream outputStream = new DataOutputStream(connection.getOutputStream())) {
            outputStream.write(compressedData);
        }

        // Get response
        StringBuilder builder = new StringBuilder();
        try (java.io.BufferedReader bufferedReader = new java.io.BufferedReader(
                new java.io.InputStreamReader(connection.getInputStream()))) {
            String line;
            while ((line = bufferedReader.readLine()) != null) {
                builder.append(line);
            }
        }

        if (config.shouldLogResponseStatus()) {
            logger.info("Sent batched data to MinecraftMetrics and received response: " + builder);
        }

        connection.disconnect();
    }

    /**
     * Gzip compresses the given string
     *
     * @param str The string to compress
     * @return The compressed string
     * @throws IOException If something went wrong
     */
    private static byte[] compress(final String str) throws IOException {
        if (str == null) {
            return null;
        }
        ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
        try (GZIPOutputStream gzip = new GZIPOutputStream(outputStream)) {
            gzip.write(str.getBytes(StandardCharsets.UTF_8));
        }
        return outputStream.toByteArray();
    }
}