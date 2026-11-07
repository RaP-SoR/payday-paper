package dev.payday.api;

import java.util.Optional;
import java.util.UUID;
import org.bukkit.entity.Player;

/**
 * Public read-only facade for other plugins. Resolve via Bukkit ServicesManager.
 * Time values are in seconds.
 */
public interface PaydayApi {

    int getLevel(UUID uuid);

    int getPaydayCount(UUID uuid);

    long getActiveSeconds(UUID uuid);

    long getProgressSeconds(UUID uuid);

    long getRequiredSeconds(UUID uuid);

    long getRemainingSeconds(UUID uuid);

    double getNextAmount(UUID uuid);

    /** Display string for the next reward (includes Essentials currency symbol). */
    String formatNextAmount(UUID uuid);

    /** Currency symbol from Essentials config.yml when available. */
    String currencySymbol();

    boolean isExempt(Player player);

    Optional<PlayerSnapshot> snapshot(UUID uuid);

    record PlayerSnapshot(
            UUID uuid,
            String name,
            int level,
            int paydayCount,
            long activeSeconds,
            long progressSeconds,
            long requiredSeconds,
            long remainingSeconds,
            double nextAmount
    ) {
    }
}
