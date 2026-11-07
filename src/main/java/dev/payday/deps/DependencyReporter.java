package dev.payday.deps;

import dev.payday.config.AfkMode;
import dev.payday.config.PluginConfig;
import dev.payday.economy.RewardService;
import dev.payday.session.ActivityTracker;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public final class DependencyReporter {

    private final Logger logger;

    public DependencyReporter(Logger logger) {
        this.logger = logger;
    }

    public void report(PluginConfig config, RewardService rewardService, ActivityTracker activityTracker) {
        logger.info("—— Payday dependencies ——");
        logger.info("Storage: " + config.storageType().name().toLowerCase()
                + (config.storageType().name().equals("SQLITE")
                ? " (" + config.sqliteFile() + ")"
                : " (plugins/Payday/players/)"));

        String provider = config.economyProvider();
        boolean economyOk = rewardService.isAvailable(provider);
        if (economyOk) {
            logger.info("Economy (" + provider + "): OK — payouts enabled; display sample '"
                    + rewardService.formatAmount(100.0) + "' (symbol '"
                    + rewardService.currencySymbol() + "')");
        } else {
            logger.warning("Economy (" + provider + "): MISSING — progress tracked, payouts skipped");
            if ("vault".equalsIgnoreCase(provider) && Bukkit.getPluginManager().getPlugin("Vault") == null) {
                logger.warning("  Install Vault + an economy provider (e.g. EssentialsX Economy).");
            } else if ("vault".equalsIgnoreCase(provider)) {
                logger.warning("  Vault is present but no Economy service is registered.");
            }
        }

        AfkMode configured = config.afkMode();
        AfkMode effective = activityTracker.effectiveMode();
        Plugin essentials = Bukkit.getPluginManager().getPlugin("Essentials");
        if (configured.usesEssentials()) {
            if (essentials != null && essentials.isEnabled() && activityTracker.isEssentialsHooked()) {
                logger.info("Essentials AFK: OK (mode " + configured.name().toLowerCase() + ")");
            } else {
                logger.warning("Essentials AFK: MISSING — using internal AFK"
                        + " (configured " + configured.name().toLowerCase()
                        + ", effective " + effective.name().toLowerCase() + ")");
            }
        } else {
            logger.info("Essentials AFK: not required (mode internal)");
        }
        logger.info("Internal AFK: "
                + (effective.usesInternal() ? "active" : "off")
                + " (timeout " + config.afkTimeoutSeconds() + "s)");

        Plugin papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (papi != null && papi.isEnabled()) {
            logger.info("PlaceholderAPI: OK — %payday_*% available");
        } else {
            logger.warning("PlaceholderAPI: MISSING — /payday and PaydayApi still work; no placeholders");
        }

        logger.info("Playtime: only active (non-AFK) seconds count; AFK pauses progress.");
        logger.info("—— end dependencies ——");
    }
}
