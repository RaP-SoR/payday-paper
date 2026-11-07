package dev.payday.placeholder;

import dev.payday.api.PaydayApiService;
import dev.payday.session.ProgressEngine;
import dev.payday.storage.PlayerRecord;
import dev.payday.storage.PlayerRepository;
import dev.payday.util.TimeFormat;
import java.util.Locale;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public final class PaydayExpansion extends PlaceholderExpansion {

    private final JavaPlugin plugin;
    private final PaydayApiService api;
    private final PlayerRepository repository;
    private final ProgressEngine progressEngine;

    public PaydayExpansion(
            JavaPlugin plugin,
            PaydayApiService api,
            PlayerRepository repository,
            ProgressEngine progressEngine
    ) {
        this.plugin = plugin;
        this.api = api;
        this.repository = repository;
        this.progressEngine = progressEngine;
    }

    @Override
    public @NotNull String getIdentifier() {
        return "payday";
    }

    @Override
    public @NotNull String getAuthor() {
        return String.join(", ", plugin.getPluginMeta().getAuthors());
    }

    @Override
    public @NotNull String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Override
    public @Nullable String onPlaceholderRequest(Player player, @NotNull String params) {
        if (player == null) {
            return "";
        }
        PlayerRecord record = repository.getOrCreate(player);
        return switch (params.toLowerCase(Locale.ROOT)) {
            case "level" -> String.valueOf(record.level());
            case "count" -> String.valueOf(record.paydayCount());
            case "active_time" -> TimeFormat.formatSeconds(record.activeSeconds());
            case "progress" -> TimeFormat.formatSeconds(record.progressSeconds());
            case "progress_percent" -> String.format(Locale.ROOT, "%.0f", progressEngine.progressPercent(record));
            case "next" -> TimeFormat.formatSeconds(progressEngine.remainingSeconds(record));
            case "next_amount" -> api.formatNextAmount(player.getUniqueId());
            case "currency", "currency_symbol" -> api.currencySymbol();
            case "afk" -> api.isAfk(player.getUniqueId()) ? "true" : "false";
            default -> null;
        };
    }
}
