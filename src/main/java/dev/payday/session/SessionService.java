package dev.payday.session;

import dev.payday.config.PluginConfig;
import dev.payday.config.RewardDefinition;
import dev.payday.economy.RewardService;
import dev.payday.i18n.MessageService;
import dev.payday.storage.PlayerRecord;
import dev.payday.storage.PlayerRepository;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

public final class SessionService {

    public record SyncResult(
            long vanillaSeconds,
            long trackedSeconds,
            long creditedSeconds,
            int payouts,
            int paidOut,
            boolean onlineRequiredForPay
    ) {
    }

    private final JavaPlugin plugin;
    private final PlayerRepository repository;
    private final ActivityTracker activityTracker;
    private final ProgressEngine progressEngine;
    private final RewardService rewardService;
    private final MessageService messages;
    private final PlaytimeService playtimeService = new PlaytimeService();

    private PluginConfig config;
    private BukkitTask tickTask;
    private BukkitTask saveTask;
    private final Map<UUID, Long> lastTick = new ConcurrentHashMap<>();
    private final Map<UUID, Long> leftoverMillis = new ConcurrentHashMap<>();

    public SessionService(
            JavaPlugin plugin,
            PlayerRepository repository,
            ActivityTracker activityTracker,
            ProgressEngine progressEngine,
            RewardService rewardService,
            MessageService messages
    ) {
        this.plugin = plugin;
        this.repository = repository;
        this.activityTracker = activityTracker;
        this.progressEngine = progressEngine;
        this.rewardService = rewardService;
        this.messages = messages;
    }

    public void start(PluginConfig config) {
        this.config = config;
        stopTasks();
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            repository.getOrCreate(player).setName(player.getName());
            activityTracker.trackJoin(player);
            lastTick.put(player.getUniqueId(), now);
            leftoverMillis.putIfAbsent(player.getUniqueId(), 0L);
        }
        tickTask = Bukkit.getScheduler().runTaskTimer(plugin, this::tick, 20L, 20L);
        long saveTicks = Math.max(20L, config.saveIntervalSeconds() * 20L);
        saveTask = Bukkit.getScheduler().runTaskTimerAsynchronously(plugin, repository::saveDirty, saveTicks, saveTicks);
    }

    public void reload(PluginConfig config) {
        this.config = config;
        start(config);
    }

    public void shutdown() {
        stopTasks();
        for (Player player : Bukkit.getOnlinePlayers()) {
            handleQuit(player);
        }
        repository.saveAll();
        lastTick.clear();
        leftoverMillis.clear();
    }

    private void stopTasks() {
        if (tickTask != null) {
            tickTask.cancel();
            tickTask = null;
        }
        if (saveTask != null) {
            saveTask.cancel();
            saveTask = null;
        }
    }

    public void handleJoin(Player player) {
        PlayerRecord record = repository.getOrCreate(player);
        record.setName(player.getName());
        lastTick.put(player.getUniqueId(), System.currentTimeMillis());
        leftoverMillis.putIfAbsent(player.getUniqueId(), 0L);
    }

    public void handleQuit(Player player) {
        lastTick.remove(player.getUniqueId());
        leftoverMillis.remove(player.getUniqueId());
        repository.unload(player.getUniqueId());
    }

    private void tick() {
        if (config == null) {
            return;
        }
        long now = System.currentTimeMillis();
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (player.hasPermission("payday.exempt")) {
                lastTick.put(player.getUniqueId(), now);
                leftoverMillis.put(player.getUniqueId(), 0L);
                continue;
            }
            Long previous = lastTick.put(player.getUniqueId(), now);
            if (previous == null) {
                continue;
            }
            if (activityTracker.isAfk(player)) {
                continue;
            }
            long rawDelta = Math.min(now - previous, config.maxTickDeltaMillis());
            if (rawDelta <= 0L) {
                continue;
            }
            long carry = leftoverMillis.getOrDefault(player.getUniqueId(), 0L) + rawDelta;
            long seconds = carry / 1000L;
            leftoverMillis.put(player.getUniqueId(), carry % 1000L);
            if (seconds <= 0L) {
                continue;
            }
            PlayerRecord record = repository.getOrCreate(player);
            List<ProgressEngine.PayoutEvent> events = progressEngine.applyActiveSeconds(record, seconds);
            for (ProgressEngine.PayoutEvent event : events) {
                payOut(player, record, event);
            }
        }
    }

    private void payOut(Player player, PlayerRecord record, ProgressEngine.PayoutEvent event) {
        RewardDefinition reward = event.reward();
        boolean paid = rewardService.pay(player, reward);
        String amountText = rewardService.format(reward);
        if (!paid) {
            if (player.hasPermission("payday.notify")) {
                messages.send(player, "economy-unavailable");
            }
            return;
        }
        repository.save(record);
        if (!player.hasPermission("payday.notify")) {
            return;
        }
        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("amount", amountText);
        placeholders.put("level", String.valueOf(event.levelReached()));
        String key = event.leveledUp() ? "payout-level" : "payout";
        switch (config.payoutChannel()) {
            case ACTIONBAR -> messages.sendActionBar(player, key, placeholders);
            case BOTH -> {
                messages.send(player, key, placeholders);
                messages.sendActionBar(player, key, placeholders);
            }
            case CHAT -> messages.send(player, key, placeholders);
        }
    }

    public boolean forcePay(Player player) {
        PlayerRecord record = repository.getOrCreate(player);
        RewardDefinition reward = progressEngine.nextReward(record);
        if (!reward.isPayable()) {
            return false;
        }
        boolean paid = rewardService.pay(player, reward);
        if (paid) {
            record.incrementPaydayCount();
            repository.save(record);
            if (player.hasPermission("payday.notify")) {
                Map<String, String> placeholders = Map.of(
                        "amount", rewardService.format(reward),
                        "level", String.valueOf(record.level())
                );
                messages.send(player, "payout", placeholders);
            }
        }
        return paid;
    }

    /**
     * Reconciles payday state to vanilla total playtime (absolute).
     * Example: 12h vanilla, 8h already tracked → only the missing 4h / missing paydays are awarded.
     * Requires the player online when {@code payRewards} is true.
     */
    public SyncResult syncFromVanillaPlaytime(OfflinePlayer offline, boolean payRewards) {
        String name = offline.getName() == null ? offline.getUniqueId().toString() : offline.getName();
        PlayerRecord record = repository.getOrLoad(offline.getUniqueId(), name);
        record.setName(name);

        long vanilla = playtimeService.vanillaPlaySeconds(offline);
        long trackedBefore = record.activeSeconds();
        int countBefore = record.paydayCount();

        Player online = offline.getPlayer();
        if (payRewards && (online == null || !online.isOnline())) {
            return new SyncResult(vanilla, trackedBefore, 0L, 0, 0, true);
        }

        List<ProgressEngine.PayoutEvent> events = progressEngine.reconcileToTotalSeconds(record, vanilla);
        long credited = Math.max(0L, record.activeSeconds() - trackedBefore);
        // If active was already ahead of vanilla, reconcile still snaps down — credited stays 0
        if (record.activeSeconds() < trackedBefore) {
            credited = 0L;
        }

        int paid = 0;
        if (payRewards && online != null) {
            for (ProgressEngine.PayoutEvent event : events) {
                if (rewardService.pay(online, event.reward())) {
                    paid++;
                    if (online.hasPermission("payday.notify")) {
                        Map<String, String> placeholders = Map.of(
                                "amount", rewardService.format(event.reward()),
                                "level", String.valueOf(event.levelReached())
                        );
                        String key = event.leveledUp() ? "payout-level" : "payout";
                        messages.send(online, key, placeholders);
                    }
                }
            }
        }

        repository.save(record);

        if (events.isEmpty() && trackedBefore == vanilla && record.paydayCount() == countBefore) {
            return new SyncResult(vanilla, trackedBefore, 0L, 0, 0, false);
        }

        return new SyncResult(vanilla, trackedBefore, credited, events.size(), paid, false);
    }

    public long vanillaPlaySeconds(OfflinePlayer player) {
        return playtimeService.vanillaPlaySeconds(player);
    }

    public ProgressEngine progressEngine() {
        return progressEngine;
    }

    public ActivityTracker activityTracker() {
        return activityTracker;
    }

    public PlayerRepository repository() {
        return repository;
    }
}
