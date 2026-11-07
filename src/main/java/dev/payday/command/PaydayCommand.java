package dev.payday.command;

import dev.payday.api.PaydayApiService;
import dev.payday.config.PayoutMode;
import dev.payday.config.PluginConfig;
import dev.payday.economy.RewardService;
import dev.payday.i18n.MessageService;
import dev.payday.session.ProgressEngine;
import dev.payday.session.SessionService;
import dev.payday.storage.PlayerRecord;
import dev.payday.storage.PlayerRepository;
import dev.payday.util.TimeFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabCompleter;
import org.bukkit.entity.Player;

public final class PaydayCommand implements CommandExecutor, TabCompleter {

    private final Supplier<PluginConfig> configSupplier;
    private final MessageService messages;
    private final SessionService sessionService;
    private final PaydayApiService api;
    private final RewardService rewardService;
    private final Runnable reloadAction;

    public PaydayCommand(
            Supplier<PluginConfig> configSupplier,
            MessageService messages,
            SessionService sessionService,
            PaydayApiService api,
            RewardService rewardService,
            Runnable reloadAction
    ) {
        this.configSupplier = configSupplier;
        this.messages = messages;
        this.sessionService = sessionService;
        this.api = api;
        this.rewardService = rewardService;
        this.reloadAction = reloadAction;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 0) {
            if (!(sender instanceof Player player)) {
                messages.send(sender, "player-only");
                return true;
            }
            if (!sender.hasPermission("payday.use")) {
                messages.send(sender, "no-permission");
                return true;
            }
            sendStatus(sender, player.getUniqueId(), player.getName(), player);
            return true;
        }

        String sub = args[0].toLowerCase(Locale.ROOT);
        return switch (sub) {
            case "top" -> handleTop(sender);
            case "playtime", "time" -> handlePlaytime(sender, args);
            case "sync", "catchup" -> handleSync(sender, args);
            case "reload" -> handleReload(sender);
            case "check" -> handleCheck(sender, args);
            case "pay" -> handlePay(sender, args);
            case "set" -> handleSet(sender, args);
            case "reset" -> handleReset(sender, args);
            default -> {
                messages.send(sender, "invalid-usage", Map.of(
                        "usage", "/" + label + " [top|playtime|sync|reload|check|pay|set|reset]"
                ));
                yield true;
            }
        };
    }

    private boolean handleTop(CommandSender sender) {
        if (!sender.hasPermission("payday.top")) {
            messages.send(sender, "no-permission");
            return true;
        }
        PlayerRepository repository = sessionService.repository();
        List<PlayerRecord> top = repository.top(10);
        messages.sendRaw(sender, "top-header", Map.of());
        if (top.isEmpty()) {
            messages.send(sender, "top-empty");
            return true;
        }
        int rank = 1;
        for (PlayerRecord entry : top) {
            messages.sendRaw(sender, "top-entry", Map.of(
                    "rank", String.valueOf(rank),
                    "name", entry.name(),
                    "count", String.valueOf(entry.paydayCount())
            ));
            rank++;
        }
        if (sender instanceof Player player) {
            Optional<Integer> selfRank = repository.rank(player.getUniqueId());
            selfRank.ifPresent(value -> messages.sendRaw(sender, "top-self", Map.of(
                    "rank", String.valueOf(value),
                    "count", String.valueOf(api.getPaydayCount(player.getUniqueId()))
            )));
        }
        return true;
    }

    private boolean handlePlaytime(CommandSender sender, String[] args) {
        OfflinePlayer target;
        if (args.length >= 2) {
            if (!sender.hasPermission("payday.admin")) {
                messages.send(sender, "no-permission");
                return true;
            }
            target = resolveOffline(args[1]);
            if (target == null) {
                messages.send(sender, "player-not-found");
                return true;
            }
        } else if (sender instanceof Player player) {
            if (!sender.hasPermission("payday.use")) {
                messages.send(sender, "no-permission");
                return true;
            }
            target = player;
        } else {
            messages.send(sender, "invalid-usage", Map.of("usage", "/payday playtime [player]"));
            return true;
        }

        String name = target.getName() == null ? args[args.length - 1] : target.getName();
        PlayerRecord record = sessionService.repository().getOrLoad(target.getUniqueId(), name);
        long vanilla = sessionService.vanillaPlaySeconds(target);
        long tracked = record.activeSeconds();
        long gap = Math.max(0L, vanilla - tracked);
        messages.send(sender, "playtime-info", Map.of(
                "name", name,
                "vanilla", TimeFormat.formatSeconds(vanilla),
                "tracked", TimeFormat.formatSeconds(tracked),
                "gap", TimeFormat.formatSeconds(gap),
                "count", String.valueOf(record.paydayCount())
        ));
        return true;
    }

    private boolean handleSync(CommandSender sender, String[] args) {
        if (!sender.hasPermission("payday.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "invalid-usage", Map.of("usage", "/payday sync <player>"));
            return true;
        }
        OfflinePlayer target = resolveOffline(args[1]);
        if (target == null) {
            messages.send(sender, "player-not-found");
            return true;
        }
        String name = target.getName() == null ? args[1] : target.getName();
        SessionService.SyncResult result = sessionService.syncFromVanillaPlaytime(target, true);
        if (result.onlineRequiredForPay()) {
            messages.send(sender, "sync-offline-no-pay", Map.of("name", name));
            return true;
        }
        if (result.creditedSeconds() <= 0L) {
            messages.send(sender, "sync-nothing", Map.of(
                    "name", name,
                    "vanilla", TimeFormat.formatSeconds(result.vanillaSeconds()),
                    "tracked", TimeFormat.formatSeconds(result.trackedSeconds())
            ));
            return true;
        }
        messages.send(sender, "sync-ok", Map.of(
                "name", name,
                "credited", TimeFormat.formatSeconds(result.creditedSeconds()),
                "payouts", String.valueOf(result.payouts()),
                "paid", String.valueOf(result.paidOut()),
                "vanilla", TimeFormat.formatSeconds(result.vanillaSeconds())
        ));
        return true;
    }

    private boolean handleReload(CommandSender sender) {
        if (!sender.hasPermission("payday.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        try {
            reloadAction.run();
            messages.send(sender, "reload-ok");
        } catch (Exception exception) {
            messages.send(sender, "reload-fail");
            Bukkit.getLogger().severe("Payday reload failed: " + exception.getMessage());
        }
        return true;
    }

    private boolean handleCheck(CommandSender sender, String[] args) {
        if (!sender.hasPermission("payday.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "invalid-usage", Map.of("usage", "/payday check <player>"));
            return true;
        }
        OfflinePlayer target = resolveOffline(args[1]);
        if (target == null) {
            messages.send(sender, "player-not-found");
            return true;
        }
        String name = target.getName() == null ? args[1] : target.getName();
        sendStatus(sender, target.getUniqueId(), name, target.getPlayer());
        return true;
    }

    private boolean handlePay(CommandSender sender, String[] args) {
        if (!sender.hasPermission("payday.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "invalid-usage", Map.of("usage", "/payday pay <player>"));
            return true;
        }
        Player target = Bukkit.getPlayerExact(args[1]);
        if (target == null) {
            messages.send(sender, "player-not-found");
            return true;
        }
        PlayerRecord record = sessionService.repository().getOrCreate(target);
        String amount = rewardService.format(sessionService.progressEngine().nextReward(record));
        boolean paid = sessionService.forcePay(target);
        if (!paid) {
            messages.send(sender, "admin-no-reward");
            return true;
        }
        messages.send(sender, "admin-paid", Map.of(
                "name", target.getName(),
                "amount", amount
        ));
        return true;
    }

    private boolean handleSet(CommandSender sender, String[] args) {
        if (!sender.hasPermission("payday.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        // /payday set <player> <level> <count> <progressSeconds>
        if (args.length < 5) {
            messages.send(sender, "invalid-usage", Map.of(
                    "usage", "/payday set <player> <level> <count> <progressSeconds>"
            ));
            return true;
        }
        OfflinePlayer target = resolveOffline(args[1]);
        if (target == null) {
            messages.send(sender, "player-not-found");
            return true;
        }
        Integer level = parseInt(sender, args[2]);
        Integer count = parseInt(sender, args[3]);
        Long progress = parseLong(sender, args[4]);
        if (level == null || count == null || progress == null) {
            return true;
        }
        String name = target.getName() == null ? args[1] : target.getName();
        PlayerRecord record = sessionService.repository().getOrLoad(target.getUniqueId(), name);
        record.setName(name);
        record.setLevel(level);
        record.setPaydayCount(count);
        record.setProgressSeconds(progress);
        sessionService.repository().save(record);
        messages.send(sender, "admin-set", Map.of(
                "name", name,
                "level", String.valueOf(record.level()),
                "count", String.valueOf(record.paydayCount()),
                "progress_sec", String.valueOf(record.progressSeconds())
        ));
        return true;
    }

    private boolean handleReset(CommandSender sender, String[] args) {
        if (!sender.hasPermission("payday.admin")) {
            messages.send(sender, "no-permission");
            return true;
        }
        if (args.length < 2) {
            messages.send(sender, "invalid-usage", Map.of("usage", "/payday reset <player>"));
            return true;
        }
        OfflinePlayer target = resolveOffline(args[1]);
        if (target == null) {
            messages.send(sender, "player-not-found");
            return true;
        }
        String name = target.getName() == null ? args[1] : target.getName();
        PlayerRecord record = sessionService.repository().getOrLoad(target.getUniqueId(), name);
        record.setName(name);
        record.reset();
        sessionService.repository().save(record);
        messages.send(sender, "admin-reset", Map.of("name", name));
        return true;
    }

    private void sendStatus(CommandSender viewer, UUID uuid, String name, Player onlineTarget) {
        PluginConfig config = configSupplier.get();
        ProgressEngine engine = sessionService.progressEngine();
        PlayerRecord record = sessionService.repository().getOrLoad(uuid, name);
        Map<String, String> values = new HashMap<>();
        values.put("name", name);
        values.put("level", String.valueOf(record.level()));
        values.put("count", String.valueOf(record.paydayCount()));
        values.put("active", TimeFormat.formatSeconds(record.activeSeconds()));
        values.put("progress", TimeFormat.formatSeconds(record.progressSeconds()));
        values.put("percent", String.format(Locale.ROOT, "%.0f", engine.progressPercent(record)));
        values.put("remaining", TimeFormat.formatSeconds(engine.remainingSeconds(record)));
        values.put("amount", rewardService.format(engine.nextReward(record)));

        messages.sendRaw(viewer, "status-header", Map.of());
        messages.sendRaw(
                viewer,
                config.mode() == PayoutMode.LEVELS ? "status-mode-levels" : "status-mode-interval",
                Map.of()
        );
        if (config.mode() == PayoutMode.LEVELS) {
            messages.sendRaw(viewer, "status-level", values);
        }
        messages.sendRaw(viewer, "status-count", values);
        messages.sendRaw(viewer, "status-active", values);
        messages.sendRaw(viewer, "status-progress", values);
        messages.sendRaw(viewer, "status-next", values);
        messages.sendRaw(viewer, "status-next-amount", values);

        if (onlineTarget != null) {
            if (onlineTarget.hasPermission("payday.exempt")) {
                messages.sendRaw(viewer, "status-exempt", Map.of());
            } else if (sessionService.activityTracker().isAfk(onlineTarget)) {
                messages.sendRaw(viewer, "status-afk", Map.of());
            } else {
                messages.sendRaw(viewer, "status-active-now", Map.of());
            }
        }
        messages.sendRaw(viewer, "status-hint", Map.of());

        if (viewer.hasPermission("payday.admin") && !viewer.equals(onlineTarget)) {
            messages.send(viewer, "admin-check", values);
        }
    }

    private OfflinePlayer resolveOffline(String name) {
        Player online = Bukkit.getPlayerExact(name);
        if (online != null) {
            return online;
        }
        OfflinePlayer cached = Bukkit.getOfflinePlayerIfCached(name);
        if (cached != null) {
            return cached;
        }
        OfflinePlayer offline = Bukkit.getOfflinePlayer(name);
        if (offline.hasPlayedBefore() || offline.isOnline()) {
            return offline;
        }
        return null;
    }

    private Integer parseInt(CommandSender sender, String raw) {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException exception) {
            messages.send(sender, "invalid-number", Map.of("value", raw));
            return null;
        }
    }

    private Long parseLong(CommandSender sender, String raw) {
        try {
            return Long.parseLong(raw);
        } catch (NumberFormatException exception) {
            messages.send(sender, "invalid-number", Map.of("value", raw));
            return null;
        }
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (args.length == 1) {
            List<String> options = new ArrayList<>();
            if (sender.hasPermission("payday.use")) {
                options.add("top");
                options.add("playtime");
            }
            if (sender.hasPermission("payday.admin")) {
                options.addAll(Arrays.asList("sync", "reload", "check", "pay", "set", "reset"));
            }
            return filter(options, args[0]);
        }
        if (args.length == 2 && List.of("check", "pay", "set", "reset", "playtime", "sync")
                .contains(args[0].toLowerCase(Locale.ROOT))) {
            if (args[0].equalsIgnoreCase("playtime") && !sender.hasPermission("payday.admin")
                    && sender instanceof Player) {
                return List.of();
            }
            if (!sender.hasPermission("payday.admin") && !args[0].equalsIgnoreCase("playtime")) {
                return List.of();
            }
            return null;
        }
        return List.of();
    }

    private static List<String> filter(List<String> options, String input) {
        String lower = input.toLowerCase(Locale.ROOT);
        List<String> result = new ArrayList<>();
        for (String option : options) {
            if (option.startsWith(lower)) {
                result.add(option);
            }
        }
        return result;
    }
}
