package dev.payday.config;

public enum PayoutMode {
    INTERVAL,
    LEVELS;

    public static PayoutMode fromConfig(String raw) {
        if (raw == null) {
            return INTERVAL;
        }
        return switch (raw.trim().toLowerCase()) {
            case "levels", "level" -> LEVELS;
            default -> INTERVAL;
        };
    }
}
