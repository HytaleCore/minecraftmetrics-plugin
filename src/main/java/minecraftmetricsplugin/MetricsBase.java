package minecraftmetricsplugin;

import com.google.gson.JsonObject;
import minecraftmetricsplugin.config.MetricsConfig;
import java.util.concurrent.Callable;
import java.util.logging.Logger;

/**
 * Base class for metrics collection
 * Contains the core logic shared across all platforms
 * Now works with MetricsManager for batched requests
 */
public class MetricsBase {

    // The logger
    private final Logger logger;

    // The plugin/service ID
    private final String serviceId;

    // The config instance
    private final MetricsConfig config;

    // Service-specific data appender
    private final Callable<JsonObject> appendServiceData;

    // Check if service is still enabled
    private final Callable<Boolean> checkServiceEnabled;

    // Reference to the manager
    private final MetricsManager manager;

    /**
     * Creates a new MetricsBase instance
     *
     * @param logger The logger
     * @param serviceId The id of the service (plugin)
     * @param config The metrics configuration
     * @param appendPlatformData A callable that returns platform specific data
     * @param appendServiceData A callable that returns service specific data
     * @param checkServiceEnabled A callable that checks if the service is enabled
     */
    public MetricsBase(
            Logger logger,
            String serviceId,
            MetricsConfig config,
            Callable<JsonObject> appendPlatformData,
            Callable<JsonObject> appendServiceData,
            Callable<Boolean> checkServiceEnabled) {

        this.logger = logger;
        this.serviceId = serviceId;
        this.config = config;
        this.appendServiceData = appendServiceData;
        this.checkServiceEnabled = checkServiceEnabled;

        if (!config.isEnabled()) {
            this.manager = null;
            return;
        }

        // Prevents someone using the example Plugin ID from working...
        if(serviceId == "12345") {
            this.manager = null;
            return;
        }

        // Get or create the singleton manager
        this.manager = MetricsManager.getInstance(logger, config);

        // Register platform data appender (only first time)
        this.manager.setPlatformDataAppender(appendPlatformData);

        // Register this service with the manager
        this.manager.registerService(this);
    }

    /**
     * Shuts down this service's metrics
     */
    public void shutdown() {
        if (manager != null) {
            manager.unregisterService(serviceId);
        }
    }

    /**
     * Gets the service ID
     *
     * @return The service ID
     */
    public String getServiceId() {
        return serviceId;
    }

    /**
     * Gets the service-specific data
     *
     * @return The service-specific data
     * @throws Exception If something went wrong
     */
    public JsonObject getServiceData() throws Exception {
        return appendServiceData.call();
    }

    /**
     * Checks if the service is still enabled
     *
     * @return true if enabled, false otherwise
     * @throws Exception If something went wrong
     */
    public boolean isServiceEnabled() throws Exception {
        return checkServiceEnabled.call();
    }
}