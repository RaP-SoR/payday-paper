package dev.payday.api;

import dev.payday.config.RewardDefinition;
import dev.payday.economy.RewardService;
import dev.payday.session.ActivityTracker;
import dev.payday.session.ProgressEngine;
import dev.payday.storage.PlayerRecord;
import dev.payday.storage.PlayerRepository;
import java.util.Optional;
import java.util.UUID;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;

public final class PaydayApiService implements PaydayApi {

    private final PlayerRepository repository;
    private final ProgressEngine progressEngine;
    private final ActivityTracker activityTracker;
    private final RewardService rewardService;

    public PaydayApiService(
            PlayerRepository repository,
            ProgressEngine progressEngine,
            ActivityTracker activityTracker,
            RewardService rewardService
    ) {
        this.repository = repository;
        this.progressEngine = progressEngine;
        this.activityTracker = activityTracker;
        this.rewardService = rewardService;
    }

    @Override
    public int getLevel(UUID uuid) {
        return repository.find(uuid).map(PlayerRecord::level).orElse(1);
    }

    @Override
    public int getPaydayCount(UUID uuid) {
        return repository.find(uuid).map(PlayerRecord::paydayCount).orElse(0);
    }

    @Override
    public long getActiveSeconds(UUID uuid) {
        return repository.find(uuid).map(PlayerRecord::activeSeconds).orElse(0L);
    }

    @Override
    public long getProgressSeconds(UUID uuid) {
        return repository.find(uuid).map(PlayerRecord::progressSeconds).orElse(0L);
    }

    @Override
    public long getRequiredSeconds(UUID uuid) {
        return repository.find(uuid).map(progressEngine::requiredSeconds).orElse(0L);
    }

    @Override
    public long getRemainingSeconds(UUID uuid) {
        return repository.find(uuid).map(progressEngine::remainingSeconds).orElse(0L);
    }

    @Override
    public double getNextAmount(UUID uuid) {
        return repository.find(uuid)
                .map(progressEngine::nextReward)
                .map(RewardDefinition::amount)
                .orElse(0.0);
    }

    @Override
    public boolean isAfk(UUID uuid) {
        Player player = Bukkit.getPlayer(uuid);
        if (player == null || !player.isOnline()) {
            return false;
        }
        return activityTracker.isAfk(player);
    }

    @Override
    public boolean isExempt(Player player) {
        return player != null && player.hasPermission("payday.exempt");
    }

    @Override
    public Optional<PlayerSnapshot> snapshot(UUID uuid) {
        return repository.find(uuid).map(record -> {
            RewardDefinition next = progressEngine.nextReward(record);
            return new PlayerSnapshot(
                    record.uuid(),
                    record.name(),
                    record.level(),
                    record.paydayCount(),
                    record.activeSeconds(),
                    record.progressSeconds(),
                    progressEngine.requiredSeconds(record),
                    progressEngine.remainingSeconds(record),
                    next.amount(),
                    isAfk(uuid)
            );
        });
    }

    @Override
    public String formatNextAmount(UUID uuid) {
        return repository.find(uuid)
                .map(progressEngine::nextReward)
                .map(rewardService::format)
                .orElseGet(() -> rewardService.formatAmount(0.0));
    }

    @Override
    public String currencySymbol() {
        return rewardService.currencySymbol();
    }
}
