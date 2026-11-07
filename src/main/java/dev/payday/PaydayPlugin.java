package dev.payday;

import dev.payday.api.PaydayApi;
import dev.payday.api.PaydayApiService;
import dev.payday.command.PaydayCommand;
import dev.payday.config.ConfigUpdater;
import dev.payday.config.PluginConfig;
import dev.payday.config.StorageType;
import dev.payday.deps.DependencyReporter;
import dev.payday.economy.CurrencyFormatter;
import dev.payday.economy.CurrencyListener;
import dev.payday.economy.RewardService;
import dev.payday.economy.VaultRewardHandler;
import dev.payday.i18n.MessageService;
import dev.payday.metrics.MetricsService;
import dev.payday.placeholder.PaydayExpansion;
import dev.payday.session.ActivityListener;
import dev.payday.session.ActivityTracker;
import dev.payday.session.ProgressEngine;
import dev.payday.session.SessionService;
import dev.payday.storage.PlayerRepository;
import dev.payday.storage.PlayerStore;
import dev.payday.storage.SqliteStore;
import dev.payday.storage.YamlStore;
import java.io.File;
import java.sql.SQLException;
import java.util.logging.Level;
import org.bukkit.Bukkit;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.ServicePriority;
import org.bukkit.plugin.java.JavaPlugin;

public final class PaydayPlugin extends JavaPlugin {

    private PluginConfig config;
    private MessageService messages;
    private PlayerStore store;
    private PlayerRepository repository;
    private ActivityTracker activityTracker;
    private ProgressEngine progressEngine;
    private RewardService rewardService;
    private SessionService sessionService;
    private PaydayApiService apiService;
    private PaydayExpansion expansion;
    private final MetricsService metricsService = new MetricsService();
    private final DependencyReporter dependencyReporter = new DependencyReporter(getLogger());
    private boolean metricsStarted;

    @Override
    public void onEnable() {
        if (!getDataFolder().exists() && !getDataFolder().mkdirs()) {
            getLogger().warning("Could not create plugin data folder");
        }
        ConfigUpdater.updateConfig(this);
        messages = new MessageService(this);
        activityTracker = new ActivityTracker();
        progressEngine = new ProgressEngine();
        CurrencyFormatter currencyFormatter = new CurrencyFormatter(this);
        rewardService = new RewardService(getLogger(), currencyFormatter);
        rewardService.register(new VaultRewardHandler(getLogger(), currencyFormatter));
        currencyFormatter.hook();
        currencyFormatter.scheduleRehooks();
        Bukkit.getPluginManager().registerEvents(new CurrencyListener(currencyFormatter), this);

        PluginConfig bootstrap = PluginConfig.load(this);
        try {
            store = createStore(bootstrap);
            if (store instanceof YamlStore yamlStore) {
                yamlStore.migrateAllPlayerFiles();
            }
        } catch (Exception exception) {
            getLogger().log(Level.SEVERE, "Failed to open player storage", exception);
            Bukkit.getPluginManager().disablePlugin(this);
            return;
        }

        repository = new PlayerRepository(store);
        sessionService = new SessionService(
                this,
                repository,
                activityTracker,
                progressEngine,
                rewardService,
                messages
        );
        apiService = new PaydayApiService(repository, progressEngine, activityTracker, rewardService);

        reloadAll();

        Bukkit.getPluginManager().registerEvents(new ActivityListener(activityTracker, sessionService), this);
        Bukkit.getServicesManager().register(PaydayApi.class, apiService, this, ServicePriority.Normal);

        PaydayCommand command = new PaydayCommand(
                () -> config,
                messages,
                sessionService,
                apiService,
                rewardService,
                this::reloadAll
        );
        PluginCommand pluginCommand = getCommand("payday");
        if (pluginCommand != null) {
            pluginCommand.setExecutor(command);
            pluginCommand.setTabCompleter(command);
        } else {
            getLogger().severe("Command 'payday' missing from plugin.yml");
        }

        hookPlaceholderApi();
        if (!metricsStarted) {
            metricsService.start(this, () -> config);
            metricsStarted = true;
        }
    }

    @Override
    public void onDisable() {
        if (expansion != null) {
            expansion.unregister();
            expansion = null;
        }
        if (sessionService != null) {
            sessionService.shutdown();
        }
        Bukkit.getServicesManager().unregisterAll(this);
        if (store != null) {
            store.close();
        }
    }

    public void reloadAll() {
        reloadConfig();
        PluginConfig loaded = PluginConfig.load(this);
        if (config != null && config.storageType() != loaded.storageType()) {
            getLogger().warning("storage.type changed (" + config.storageType().name().toLowerCase()
                    + " -> " + loaded.storageType().name().toLowerCase()
                    + "). Restart the server to switch storage backends.");
        }
        config = loaded;
        messages.reload(config);
        activityTracker.reload(config);
        progressEngine.reload(config);
        rewardService.refresh();
        sessionService.reload(config);
        activityTracker.hookEssentials();
        hookPlaceholderApi();
        ConfigUpdater.logSummary(getLogger(), getConfig());
        dependencyReporter.report(config, rewardService, activityTracker);
    }

    private PlayerStore createStore(PluginConfig cfg) throws SQLException {
        if (cfg.storageType() == StorageType.SQLITE) {
            File db = new File(getDataFolder(), cfg.sqliteFile());
            getLogger().info("Using SQLite storage: " + db.getName());
            return new SqliteStore(db, getLogger());
        }
        File folder = new File(getDataFolder(), "players");
        getLogger().info("Using YAML storage: " + folder.getPath());
        return new YamlStore(folder, getLogger());
    }

    private void hookPlaceholderApi() {
        if (Bukkit.getPluginManager().getPlugin("PlaceholderAPI") == null) {
            return;
        }
        if (expansion != null) {
            return;
        }
        expansion = new PaydayExpansion(this, apiService, repository, progressEngine);
        if (expansion.register()) {
            getLogger().info("Registered PlaceholderAPI expansion.");
        } else {
            getLogger().warning("Failed to register PlaceholderAPI expansion.");
            expansion = null;
        }
    }
}
