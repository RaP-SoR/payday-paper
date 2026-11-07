package dev.payday.config;

public record LevelStage(int requiredMinutes, RewardDefinition reward) {

    public long requiredSeconds() {
        return Math.max(1, requiredMinutes) * 60L;
    }
}
