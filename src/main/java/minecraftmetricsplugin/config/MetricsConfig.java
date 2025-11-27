package minecraftmetricsplugin.config;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Handles the metrics configuration file
 */
public class MetricsConfig {

    private final File configFile;
    private final Logger logger;
    private boolean enabled = true;
    private String serverUUID;
    private boolean logFailedRequests = false;
    private boolean logDataSent = false;
    private boolean logResponseStatus = false;

    public MetricsConfig(File dataFolder, Logger logger) {

        this.configFile = new File(dataFolder, "minecraftmetrics-config.yml");
        this.logger = logger;
        loadConfig();
    }

    private void loadConfig() {
        if (!configFile.exists()) {
            createDefaultConfig();
        }

        try (BufferedReader reader = new BufferedReader(
                new InputStreamReader(new FileInputStream(configFile), StandardCharsets.UTF_8))) {

            Map<String, String> config = new HashMap<>();
            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty() || line.startsWith("#")) {
                    continue;
                }
                String[] parts = line.split(":", 2);
                if (parts.length == 2) {
                    config.put(parts[0].trim(), parts[1].trim());
                }
            }

            this.enabled = Boolean.parseBoolean(config.getOrDefault("enabled", "true"));
            this.serverUUID = config.get("serverUuid");
            this.logFailedRequests = Boolean.parseBoolean(config.getOrDefault("logFailedRequests", "false"));
            this.logDataSent = Boolean.parseBoolean(config.getOrDefault("logDataSent", "false"));
            this.logResponseStatus = Boolean.parseBoolean(config.getOrDefault("logResponseStatus", "false"));

            // Generate UUID if not present
            if (this.serverUUID == null || this.serverUUID.isEmpty()) {
                this.serverUUID = java.util.UUID.randomUUID().toString();
                saveConfig();
            }

        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to load MinecraftMetrics config", e);
            createDefaultConfig();
        }
    }

    private void createDefaultConfig() {
        try {

            // Ensure parent directory exists
            File parentDir = configFile.getParentFile();
            if (parentDir != null && !parentDir.exists()) {
                parentDir.mkdirs();
            }

            try (BufferedWriter writer = new BufferedWriter(
                    new OutputStreamWriter(new FileOutputStream(configFile), StandardCharsets.UTF_8))) {

                writer.write("# MinecraftMetrics Configuration\n");
                writer.write("# Learn more at: https://minecraftmetrics.net\n");
                writer.write("#\n");
                writer.write("# Set to false to disable metrics collection\n");
                writer.write("enabled: true\n");
                writer.write("#\n");
                writer.write("# Unique server identifier (auto-generated)\n");
                writer.write("serverUuid: " + java.util.UUID.randomUUID().toString() + "\n");
                writer.write("#\n");
                writer.write("# Debug options\n");
                writer.write("logFailedRequests: false\n");
                writer.write("logDataSent: false\n");
                writer.write("logResponseStatus: false\n");
            }

            this.serverUUID = java.util.UUID.randomUUID().toString();
            this.enabled = true;

        } catch (IOException e) {
            logger.log(Level.SEVERE, "Failed to create MinecraftMetrics config", e);
        }
    }

    private void saveConfig() {
        try (BufferedWriter writer = new BufferedWriter(
                new OutputStreamWriter(new FileOutputStream(configFile), StandardCharsets.UTF_8))) {

            writer.write("# MinecraftMetrics Configuration\n");
            writer.write("# Learn more at: https://minecraftmetrics.net\n");
            writer.write("#\n");
            writer.write("# Set to false to disable metrics collection\n");
            writer.write("enabled: " + enabled + "\n");
            writer.write("#\n");
            writer.write("# Unique server identifier (auto-generated)\n");
            writer.write("serverUuid: " + serverUUID + "\n");
            writer.write("#\n");
            writer.write("# Debug options\n");
            writer.write("logFailedRequests: " + logFailedRequests + "\n");
            writer.write("logDataSent: " + logDataSent + "\n");
            writer.write("logResponseStatus: " + logResponseStatus + "\n");

        } catch (IOException e) {
            logger.log(Level.WARNING, "Failed to save MinecraftMetrics config", e);
        }
    }

    public boolean isEnabled() {
        return enabled;
    }

    public String getServerUUID() {
        return serverUUID;
    }

    public boolean shouldLogFailedRequests() {
        return logFailedRequests;
    }

    public boolean shouldLogDataSent() {
        return logDataSent;
    }

    public boolean shouldLogResponseStatus() {
        return logResponseStatus;
    }
}