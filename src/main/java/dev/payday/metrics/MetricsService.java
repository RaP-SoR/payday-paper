package dev.payday.metrics;

import dev.payday.config.PluginConfig;
import java.util.function.Supplier;
import org.bstats.bukkit.Metrics;
import org.bstats.charts.SimplePie;
import org.bukkit.plugin.java.JavaPlugin;

public final class MetricsService {

    /**
     * Replace with the numeric plugin id from bstats.org after registering the project.
     */
    public static final int BSTATS_PLUGIN_ID = 0;

    private Metrics metrics;

    public void start(JavaPlugin plugin, Supplier<PluginConfig> configSupplier) {
        if (BSTATS_PLUGIN_ID <= 0) {
            plugin.getLogger().info("bStats disabled until BSTATS_PLUGIN_ID is set.");
            return;
        }
        metrics = new Metrics(plugin, BSTATS_PLUGIN_ID);
        metrics.addCustomChart(new SimplePie("payout_mode", () ->
                configSupplier.get().mode().name().toLowerCase()));
        metrics.addCustomChart(new SimplePie("default_language", () ->
                configSupplier.get().defaultLanguage()));
        metrics.addCustomChart(new SimplePie("afk_mode", () ->
                configSupplier.get().afkMode().name().toLowerCase()));
        metrics.addCustomChart(new SimplePie("storage_type", () ->
                configSupplier.get().storageType().name().toLowerCase()));
    }
}
