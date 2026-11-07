package dev.payday.config;

import java.util.Locale;

public enum AfkMode {
    INTERNAL,
    ESSENTIALS,
    BOTH;

    public static AfkMode fromConfig(String raw, boolean legacyRespectEssentials) {
        if (raw != null && !raw.isBlank()) {
            return switch (raw.trim().toLowerCase(Locale.ROOT)) {
                case "internal", "own", "self" -> INTERNAL;
                case "essentials", "ess" -> ESSENTIALS;
                default -> BOTH;
            };
        }
        return legacyRespectEssentials ? BOTH : INTERNAL;
    }

    public boolean usesInternal() {
        return this == INTERNAL || this == BOTH;
    }

    public boolean usesEssentials() {
        return this == ESSENTIALS || this == BOTH;
    }
}
