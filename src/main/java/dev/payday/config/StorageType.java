package dev.payday.config;

import java.util.Locale;

public enum StorageType {
    YAML,
    SQLITE;

    public static StorageType fromConfig(String raw) {
        if (raw == null || raw.isBlank()) {
            return YAML;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "sqlite", "sql", "db" -> SQLITE;
            default -> YAML;
        };
    }
}
