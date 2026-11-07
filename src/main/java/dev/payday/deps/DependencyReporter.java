package dev.payday.deps;

import dev.payday.config.PluginConfig;
import dev.payday.economy.RewardService;
import java.util.logging.Logger;
import org.bukkit.Bukkit;
import org.bukkit.plugin.Plugin;

public final class DependencyReporter {

    private final Logger logger;

    public DependencyReporter(Logger logger) {
        this.logger = logger;
    }

    public void report(PluginConfig config, RewardService rewardService) {
        logger.info("—— Payday dependencies ——");
        logger.info("Storage: yaml (plugins/Payday/players/)");

        String provider = config.economyProvider();
        boolean economyOk = rewardService.isAvailable(provider);
        if (economyOk) {
            logger.info("Economy (" + provider + "): OK — sample '"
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

        Plugin essentials = Bukkit.getPluginManager().getPlugin("Essentials");
        if (essentials != null && essentials.isEnabled()) {
            logger.info("Essentials: OK — currency-symbol from plugins/Essentials/config.yml");
        } else {
            logger.warning("Essentials: MISSING — currency symbol falls back; Vault may still pay out");
        }

        Plugin papi = Bukkit.getPluginManager().getPlugin("PlaceholderAPI");
        if (papi != null && papi.isEnabled()) {
            logger.info("PlaceholderAPI: OK — %payday_*% available");
        } else {
            logger.warning("PlaceholderAPI: MISSING — /payday and PaydayApi still work");
        }

        logger.info("Playtime: online seconds while not payday.exempt");
        logger.info("—— end dependencies ——");
    }
}
