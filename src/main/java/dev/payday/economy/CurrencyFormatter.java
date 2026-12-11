package dev.payday.economy;

import java.util.logging.Logger;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Formats money through Vault's {@link Economy} provider
 * (e.g. EssentialsX Economy via Vault).
 */
public final class CurrencyFormatter {

    private final JavaPlugin plugin;
    private final Logger logger;
    private Economy economy;

    public CurrencyFormatter(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    public void hook() {
        economy = null;
        if (Bukkit.getPluginManager().getPlugin("Vault") == null) {
            logger.warning("Vault missing — currency formatting unavailable until Vault + Economy are present.");
            return;
        }
        RegisteredServiceProvider<Economy> registration =
                Bukkit.getServicesManager().getRegistration(Economy.class);
        if (registration == null) {
            logger.warning("No Vault Economy service registered yet.");
            return;
        }
        economy = registration.getProvider();
        logger.info("Currency via Vault (" + economy.getName() + "): sample='"
                + format(100.0) + "', symbol='" + currencySymbol() + "'");
    }

    public void scheduleRehooks() {
        Bukkit.getScheduler().runTaskLater(plugin, this::hook, 1L);
        Bukkit.getScheduler().runTaskLater(plugin, this::hook, 40L);
    }

    public boolean hasEconomy() {
        return economy != null;
    }

    public Economy economy() {
        return economy;
    }

    public String currencySymbol() {
        if (economy != null) {
            String singular = economy.currencyNameSingular();
            if (singular != null && !singular.isBlank()) {
                return singular;
            }
            String plural = economy.currencyNamePlural();
            if (plural != null && !plural.isBlank()) {
                return plural;
            }
        }
        return "$";
    }

    public String format(double amount) {
        if (economy != null) {
            try {
                String formatted = economy.format(amount);
                if (formatted != null && !formatted.isBlank()) {
                    return formatted.trim();
                }
            } catch (Exception exception) {
                logger.warning("Vault economy.format failed: " + exception.getMessage());
            }
        }
        if (Math.rint(amount) == amount) {
            return currencySymbol() + Math.round(amount);
        }
        return currencySymbol() + amount;
    }
}
