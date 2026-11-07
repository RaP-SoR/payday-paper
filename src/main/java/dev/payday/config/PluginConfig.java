package dev.payday.config;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.plugin.java.JavaPlugin;

public final class PluginConfig {

    public enum LanguageMode {
        PLAYER,
        FIXED
    }

    public enum PayoutChannel {
        CHAT,
        ACTIONBAR,
        BOTH
    }

    private final LanguageMode languageMode;
    private final String defaultLanguage;
    private final PayoutMode mode;
    private final int intervalMinutes;
    private final RewardDefinition intervalReward;
    private final boolean repeatLast;
    private final List<LevelStage> stages;
    private final AfkMode afkMode;
    private final int afkTimeoutSeconds;
    private final int maxTickDeltaSeconds;
    private final StorageType storageType;
    private final String sqliteFile;
    private final int saveIntervalSeconds;
    private final String economyProvider;
    private final PayoutChannel payoutChannel;

    private PluginConfig(
            LanguageMode languageMode,
            String defaultLanguage,
            PayoutMode mode,
            int intervalMinutes,
            RewardDefinition intervalReward,
            boolean repeatLast,
            List<LevelStage> stages,
            AfkMode afkMode,
            int afkTimeoutSeconds,
            int maxTickDeltaSeconds,
            StorageType storageType,
            String sqliteFile,
            int saveIntervalSeconds,
            String economyProvider,
            PayoutChannel payoutChannel
    ) {
        this.languageMode = languageMode;
        this.defaultLanguage = defaultLanguage;
        this.mode = mode;
        this.intervalMinutes = intervalMinutes;
        this.intervalReward = intervalReward;
        this.repeatLast = repeatLast;
        this.stages = stages;
        this.afkMode = afkMode;
        this.afkTimeoutSeconds = afkTimeoutSeconds;
        this.maxTickDeltaSeconds = maxTickDeltaSeconds;
        this.storageType = storageType;
        this.sqliteFile = sqliteFile;
        this.saveIntervalSeconds = saveIntervalSeconds;
        this.economyProvider = economyProvider;
        this.payoutChannel = payoutChannel;
    }

    public static PluginConfig load(JavaPlugin plugin) {
        ConfigUpdater.updateConfig(plugin);
        FileConfiguration cfg = plugin.getConfig();

        LanguageMode languageMode = "fixed".equalsIgnoreCase(cfg.getString("language-mode", "player"))
                ? LanguageMode.FIXED
                : LanguageMode.PLAYER;
        String defaultLanguage = normalizeLanguage(cfg.getString("default-language", "de"));
        PayoutMode mode = PayoutMode.fromConfig(cfg.getString("mode", "interval"));

        ConfigurationSection interval = cfg.getConfigurationSection("interval");
        int intervalMinutes = interval == null ? 60 : Math.max(1, interval.getInt("minutes", 60));
        RewardDefinition intervalReward = RewardDefinition.from(
                interval == null ? null : interval.getConfigurationSection("reward")
        );

        ConfigurationSection levels = cfg.getConfigurationSection("levels");
        boolean repeatLast = levels == null || levels.getBoolean("repeat-last", true);
        List<LevelStage> stages = new ArrayList<>();
        if (levels != null) {
            for (java.util.Map<?, ?> map : levels.getMapList("stages")) {
                Object minutesRaw = map.get("required-minutes");
                int minutes = 60;
                if (minutesRaw instanceof Number number) {
                    minutes = Math.max(1, number.intValue());
                }
                RewardDefinition reward = new RewardDefinition("vault", 0.0);
                Object rewardRaw = map.get("reward");
                if (rewardRaw instanceof java.util.Map<?, ?> rewardMap) {
                    Object typeRaw = rewardMap.get("type");
                    Object amountRaw = rewardMap.get("amount");
                    String type = typeRaw == null ? "vault" : String.valueOf(typeRaw);
                    double amount = amountRaw instanceof Number number ? number.doubleValue() : 0.0;
                    reward = new RewardDefinition(type, amount);
                }
                stages.add(new LevelStage(minutes, reward));
            }
        }
        if (stages.isEmpty()) {
            stages.add(new LevelStage(60, new RewardDefinition("vault", 100.0)));
        }

        ConfigurationSection afk = cfg.getConfigurationSection("afk");
        boolean legacyRespect = afk == null || afk.getBoolean("respect-essentials", true);
        AfkMode afkMode = AfkMode.fromConfig(afk == null ? null : afk.getString("mode"), legacyRespect);
        int afkTimeoutSeconds = afk == null ? 180 : Math.max(5, afk.getInt("timeout-seconds", 180));
        int maxTickDeltaSeconds = afk == null ? 5 : Math.max(1, afk.getInt("max-tick-delta-seconds", 5));

        ConfigurationSection storage = cfg.getConfigurationSection("storage");
        StorageType storageType = StorageType.fromConfig(
                storage == null ? "yaml" : storage.getString("type", "yaml")
        );
        String sqliteFile = storage == null ? "payday.db" : storage.getString("sqlite-file", "payday.db");
        if (sqliteFile == null || sqliteFile.isBlank()) {
            sqliteFile = "payday.db";
        }
        int saveIntervalSeconds = storage == null
                ? 60
                : Math.max(10, storage.getInt("save-interval-seconds", 60));

        ConfigurationSection economy = cfg.getConfigurationSection("economy");
        String economyProvider = economy == null
                ? "vault"
                : String.valueOf(economy.getString("provider", "vault")).trim().toLowerCase(Locale.ROOT);
        if (economyProvider.isBlank()) {
            economyProvider = "vault";
        }

        PayoutChannel payoutChannel = parseChannel(
                cfg.getString("messages.payout-channel", "chat")
        );

        return new PluginConfig(
                languageMode,
                defaultLanguage,
                mode,
                intervalMinutes,
                intervalReward,
                repeatLast,
                Collections.unmodifiableList(stages),
                afkMode,
                afkTimeoutSeconds,
                maxTickDeltaSeconds,
                storageType,
                sqliteFile,
                saveIntervalSeconds,
                economyProvider,
                payoutChannel
        );
    }

    private static PayoutChannel parseChannel(String raw) {
        if (raw == null) {
            return PayoutChannel.CHAT;
        }
        return switch (raw.trim().toLowerCase(Locale.ROOT)) {
            case "actionbar" -> PayoutChannel.ACTIONBAR;
            case "both" -> PayoutChannel.BOTH;
            default -> PayoutChannel.CHAT;
        };
    }

    public static String normalizeLanguage(String raw) {
        if (raw == null || raw.isBlank()) {
            return "en";
        }
        String lower = raw.toLowerCase(Locale.ROOT).replace('-', '_');
        if (lower.startsWith("de")) {
            return "de";
        }
        if (lower.startsWith("en")) {
            return "en";
        }
        int underscore = lower.indexOf('_');
        return underscore > 0 ? lower.substring(0, underscore) : lower;
    }

    public LanguageMode languageMode() {
        return languageMode;
    }

    public String defaultLanguage() {
        return defaultLanguage;
    }

    public PayoutMode mode() {
        return mode;
    }

    public int intervalMinutes() {
        return intervalMinutes;
    }

    public long intervalSeconds() {
        return intervalMinutes * 60L;
    }

    public RewardDefinition intervalReward() {
        return intervalReward;
    }

    public boolean repeatLast() {
        return repeatLast;
    }

    public List<LevelStage> stages() {
        return stages;
    }

    public AfkMode afkMode() {
        return afkMode;
    }

    /** @deprecated use {@link #afkMode()} */
    @Deprecated
    public boolean respectEssentials() {
        return afkMode.usesEssentials();
    }

    public int afkTimeoutSeconds() {
        return afkTimeoutSeconds;
    }

    public long afkTimeoutMillis() {
        return afkTimeoutSeconds * 1000L;
    }

    public int maxTickDeltaSeconds() {
        return maxTickDeltaSeconds;
    }

    public long maxTickDeltaMillis() {
        return maxTickDeltaSeconds * 1000L;
    }

    public StorageType storageType() {
        return storageType;
    }

    public String sqliteFile() {
        return sqliteFile;
    }

    public int saveIntervalSeconds() {
        return saveIntervalSeconds;
    }

    public String economyProvider() {
        return economyProvider;
    }

    public PayoutChannel payoutChannel() {
        return payoutChannel;
    }

    public LevelStage stageForLevel(int level) {
        if (stages.isEmpty()) {
            return new LevelStage(60, intervalReward);
        }
        int index = Math.max(0, level - 1);
        if (index < stages.size()) {
            return stages.get(index);
        }
        if (repeatLast) {
            return stages.get(stages.size() - 1);
        }
        return stages.get(stages.size() - 1);
    }

    public boolean hasMoreLevels(int level) {
        if (repeatLast) {
            return true;
        }
        return level <= stages.size();
    }
}
