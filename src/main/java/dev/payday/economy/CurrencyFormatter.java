package dev.payday.economy;

import com.earth2me.essentials.Essentials;
import java.io.File;
import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;
import java.util.logging.Logger;
import net.milkbowl.vault.economy.Economy;
import org.bukkit.Bukkit;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.plugin.Plugin;
import org.bukkit.plugin.RegisteredServiceProvider;
import org.bukkit.plugin.java.JavaPlugin;

/**
 * Formats money using {@code currency-symbol} / {@code currency-symbol-suffix}
 * from {@code plugins/Essentials/config.yml} (file on disk — not the Essentials API,
 * which often collapses custom symbols to {@code $}).
 */
public final class CurrencyFormatter {

    private final JavaPlugin plugin;
    private final Logger logger;
    private Economy economy;
    private Essentials essentials;
    private String cachedSymbol = "$";
    private boolean cachedSuffix;
    private File essentialsConfigFile;

    public CurrencyFormatter(JavaPlugin plugin) {
        this.plugin = plugin;
        this.logger = plugin.getLogger();
    }

    public void hook() {
        economy = null;
        essentials = null;
        essentialsConfigFile = null;
        cachedSymbol = "$";
        cachedSuffix = false;

        if (Bukkit.getPluginManager().getPlugin("Vault") != null) {
            RegisteredServiceProvider<Economy> registration =
                    Bukkit.getServicesManager().getRegistration(Economy.class);
            if (registration != null) {
                economy = registration.getProvider();
            }
        }

        Plugin essPlugin = Bukkit.getPluginManager().getPlugin("Essentials");
        if (essPlugin != null && essPlugin.isEnabled()) {
            if (essPlugin instanceof Essentials essentialsPlugin) {
                essentials = essentialsPlugin;
            }
            essentialsConfigFile = new File(essPlugin.getDataFolder(), "config.yml");
            loadSymbolFromEssentialsConfig();
        } else {
            // Essentials folder may still exist even if plugin name differs
            File fallback = new File(plugin.getDataFolder().getParentFile(), "Essentials/config.yml");
            if (fallback.isFile()) {
                essentialsConfigFile = fallback;
                loadSymbolFromEssentialsConfig();
            }
        }

        logger.info("Currency from Essentials config: symbol='" + cachedSymbol + "'"
                + (cachedSuffix ? " (suffix)" : " (prefix)")
                + ", file=" + (essentialsConfigFile == null ? "none" : essentialsConfigFile.getAbsolutePath())
                + ", sample='" + format(100.0) + "'");
    }

    /**
     * Reads {@code currency-symbol} and {@code currency-symbol-suffix} from Essentials config.yml.
     */
    private void loadSymbolFromEssentialsConfig() {
        if (essentialsConfigFile == null || !essentialsConfigFile.isFile()) {
            logger.warning("Essentials config.yml not found — currency falls back to '$'");
            return;
        }
        YamlConfiguration cfg = YamlConfiguration.loadConfiguration(essentialsConfigFile);
        String symbol = cfg.getString("currency-symbol");
        if (symbol != null && !symbol.isBlank()) {
            // Keep raw config value (trim only ends); do not use Essentials API sanitizer
            cachedSymbol = symbol.trim();
            if (cachedSymbol.isEmpty()) {
                cachedSymbol = "$";
            }
        } else {
            logger.warning("Essentials config.yml has no currency-symbol — using '$'");
            cachedSymbol = "$";
        }
        cachedSuffix = cfg.getBoolean("currency-symbol-suffix", false);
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

    public boolean hasEssentials() {
        return essentials != null || (essentialsConfigFile != null && essentialsConfigFile.isFile());
    }

    public String currencySymbol() {
        return cachedSymbol == null || cachedSymbol.isBlank() ? "$" : cachedSymbol;
    }

    public boolean isCurrencySymbolSuffix() {
        return cachedSuffix;
    }

    /** Refresh symbol from Essentials config.yml (call after /ess reload or /payday reload). */
    public void reloadSymbol() {
        if (essentialsConfigFile != null && essentialsConfigFile.isFile()) {
            loadSymbolFromEssentialsConfig();
        }
    }

    public String currencyNameSingular() {
        if (economy != null) {
            String name = economy.currencyNameSingular();
            if (name != null && !name.isBlank() && !"$".equals(name)) {
                return name;
            }
        }
        return currencySymbol();
    }

    public String currencyNamePlural() {
        if (economy != null) {
            String name = economy.currencyNamePlural();
            if (name != null && !name.isBlank() && !"$".equals(name)) {
                return name;
            }
        }
        return currencyNameSingular();
    }

    public String format(double amount) {
        return applySymbol(formatAmountNumber(amount));
    }

    /**
     * Whole amounts without decimals (100 not 100.00); fractional only when needed.
     */
    private static String formatAmountNumber(double amount) {
        if (Double.isNaN(amount) || Double.isInfinite(amount)) {
            return "0";
        }
        if (Math.rint(amount) == amount) {
            long whole = Math.round(amount);
            DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.GERMANY);
            DecimalFormat format = new DecimalFormat("#,##0", symbols);
            return format.format(whole);
        }
        DecimalFormatSymbols symbols = DecimalFormatSymbols.getInstance(Locale.GERMANY);
        DecimalFormat format = new DecimalFormat("#,##0.##", symbols);
        return format.format(amount);
    }

    private String applySymbol(String numberPart) {
        String symbol = currencySymbol();
        if (symbol.isEmpty()) {
            return numberPart;
        }
        // Space so "100 Taler" / "Taler 100" stays readable (not "100.00Taler")
        if (isCurrencySymbolSuffix()) {
            return numberPart + " " + symbol;
        }
        if (symbol.length() > 1) {
            return symbol + " " + numberPart;
        }
        return symbol + numberPart;
    }
}
