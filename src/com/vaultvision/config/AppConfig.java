package com.vaultvision.config;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Loads settings from config/app.properties (kept out of Git).
 * Credentials and the encryption key live here, never in source code.
 */
public final class AppConfig {

    public static final Path CONFIG_FILE = Paths.get("config", "app.properties");
    public static final String MASTER_KEY = "security.master_key";

    private final Properties props;

    private AppConfig(Properties props) {
        this.props = props;
    }

    public static AppConfig load() throws ConfigException {
        if (!Files.isRegularFile(CONFIG_FILE)) {
            throw new ConfigException("Configuration file not found: " + CONFIG_FILE.toAbsolutePath()
                    + "\n\nCopy config/app.properties.example to config/app.properties and fill in your MySQL details.");
        }
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(CONFIG_FILE, StandardCharsets.UTF_8)) {
            p.load(r);
        } catch (IOException e) {
            throw new ConfigException("Could not read " + CONFIG_FILE + ": " + e.getMessage());
        }
        for (String key : new String[]{"db.url", "db.user"}) {
            if (p.getProperty(key, "").isBlank()) {
                throw new ConfigException("Missing value for '" + key + "' in " + CONFIG_FILE);
            }
        }
        return new AppConfig(p);
    }

    public String get(String key) {
        return props.getProperty(key, "").trim();
    }

    public int getInt(String key, int defaultValue) {
        try {
            return Integer.parseInt(get(key));
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }

    /** Returns true if a new key had to be generated (first run on a new machine). */
    public boolean hasMasterKey() {
        return !get(MASTER_KEY).isEmpty();
    }

    /** Saves a newly generated master key into the config file, keeping the rest of the file as-is. */
    public void saveMasterKey(String base64Key) throws ConfigException {
        try {
            List<String> lines = new ArrayList<>(Files.readAllLines(CONFIG_FILE, StandardCharsets.UTF_8));
            boolean replaced = false;
            for (int i = 0; i < lines.size(); i++) {
                if (lines.get(i).trim().startsWith(MASTER_KEY)) {
                    lines.set(i, MASTER_KEY + "=" + base64Key);
                    replaced = true;
                }
            }
            if (!replaced) lines.add(MASTER_KEY + "=" + base64Key);
            Files.write(CONFIG_FILE, lines, StandardCharsets.UTF_8);
            props.setProperty(MASTER_KEY, base64Key);
        } catch (IOException e) {
            throw new ConfigException("Could not save the encryption key to " + CONFIG_FILE + ": " + e.getMessage());
        }
    }

    public static class ConfigException extends Exception {

        private static final long serialVersionUID = 1L;
        public ConfigException(String message) {
            super(message);
        }
    }
}
