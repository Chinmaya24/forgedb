package com.minidb.minidb.storage;

import java.nio.file.Path;

public final class DatabasePaths {

    private DatabasePaths() {
    }

    public static Path dataDirectory() {
        String configuredDirectory = System.getProperty("forgedb.data-dir");
        if (configuredDirectory == null || configuredDirectory.isBlank()) {
            configuredDirectory = System.getenv("FORGEDB_DATA_DIR");
        }
        if (configuredDirectory == null || configuredDirectory.isBlank()) {
            configuredDirectory = "data";
        }
        return Path.of(configuredDirectory).toAbsolutePath().normalize();
    }

    public static Path resolve(String... pathSegments) {
        Path root = dataDirectory();
        Path resolved = root;
        for (String pathSegment : pathSegments) {
            resolved = resolved.resolve(pathSegment);
        }
        resolved = resolved.normalize();
        if (!resolved.startsWith(root)) {
            throw new IllegalArgumentException("Database files must remain inside the configured data directory.");
        }
        return resolved;
    }
}
