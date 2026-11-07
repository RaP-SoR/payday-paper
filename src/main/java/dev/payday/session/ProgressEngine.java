package dev.payday.session;

import dev.payday.config.LevelStage;
import dev.payday.config.PayoutMode;
import dev.payday.config.PluginConfig;
import dev.payday.config.RewardDefinition;
import dev.payday.storage.PlayerRecord;
import java.util.ArrayList;
import java.util.List;

public final class ProgressEngine {

    public record PayoutEvent(int levelReached, RewardDefinition reward, boolean leveledUp) {
    }

    private PluginConfig config;

    public void reload(PluginConfig config) {
        this.config = config;
    }

    public long requiredSeconds(PlayerRecord record) {
        if (config.mode() == PayoutMode.INTERVAL) {
            return config.intervalSeconds();
        }
        return config.stageForLevel(record.level()).requiredSeconds();
    }

    public long remainingSeconds(PlayerRecord record) {
        return Math.max(0L, requiredSeconds(record) - record.progressSeconds());
    }

    public RewardDefinition nextReward(PlayerRecord record) {
        if (config.mode() == PayoutMode.INTERVAL) {
            return config.intervalReward();
        }
        if (!config.hasMoreLevels(record.level()) && record.level() > config.stages().size()) {
            return new RewardDefinition("vault", 0.0);
        }
        return config.stageForLevel(record.level()).reward();
    }

    public double progressPercent(PlayerRecord record) {
        long required = requiredSeconds(record);
        if (required <= 0L) {
            return 100.0;
        }
        return Math.min(100.0, (record.progressSeconds() * 100.0) / required);
    }

    public List<PayoutEvent> applyActiveSeconds(PlayerRecord record, long deltaSeconds) {
        List<PayoutEvent> events = new ArrayList<>();
        if (deltaSeconds <= 0L || config == null) {
            return events;
        }
        record.addActiveSeconds(deltaSeconds);
        record.addProgressSeconds(deltaSeconds);
        events.addAll(consumeProgress(record));
        return events;
    }

    /**
     * Sets the player to the absolute state matching {@code totalSeconds} of credited playtime
     * (as if that many seconds had been tracked from scratch). Returns only payouts that are
     * still missing compared to the previous payday count — never double-counts existing ones.
     */
    public List<PayoutEvent> reconcileToTotalSeconds(PlayerRecord record, long totalSeconds) {
        if (config == null) {
            return List.of();
        }
        long target = Math.max(0L, totalSeconds);
        int previousCount = record.paydayCount();

        PlayerRecord simulated = PlayerRecord.createNew(record.uuid(), record.name());
        List<PayoutEvent> allEvents = applyActiveSeconds(simulated, target);

        record.setActiveSeconds(simulated.activeSeconds());
        record.setProgressSeconds(simulated.progressSeconds());
        record.setLevel(simulated.level());

        int targetCount = simulated.paydayCount();
        if (targetCount <= previousCount) {
            // Keep higher historical count (e.g. admin force-pay); still snap time/progress absolute
            record.setPaydayCount(previousCount);
            return List.of();
        }

        record.setPaydayCount(targetCount);
        int missing = targetCount - previousCount;
        return new ArrayList<>(allEvents.subList(allEvents.size() - missing, allEvents.size()));
    }

    private List<PayoutEvent> consumeProgress(PlayerRecord record) {
        List<PayoutEvent> events = new ArrayList<>();
        if (config.mode() == PayoutMode.INTERVAL) {
            long required = config.intervalSeconds();
            while (record.progressSeconds() >= required) {
                record.setProgressSeconds(record.progressSeconds() - required);
                record.incrementPaydayCount();
                events.add(new PayoutEvent(record.level(), config.intervalReward(), false));
            }
            return events;
        }

        while (true) {
            if (!config.hasMoreLevels(record.level()) && record.level() > config.stages().size()) {
                record.setProgressSeconds(Math.min(record.progressSeconds(), requiredSeconds(record)));
                break;
            }
            LevelStage stage = config.stageForLevel(record.level());
            long required = stage.requiredSeconds();
            if (record.progressSeconds() < required) {
                break;
            }
            record.setProgressSeconds(record.progressSeconds() - required);
            record.incrementPaydayCount();
            int completedLevel = record.level();
            events.add(new PayoutEvent(completedLevel, stage.reward(), true));

            int nextLevel = completedLevel + 1;
            if (!config.repeatLast() && nextLevel > config.stages().size()) {
                record.setLevel(nextLevel);
                record.setProgressSeconds(0L);
                break;
            }
            record.setLevel(nextLevel);
        }
        return events;
    }
}
