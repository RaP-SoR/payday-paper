package dev.payday.storage;

import java.util.UUID;

public final class PlayerRecord {

    private final UUID uuid;
    private String name;
    private long activeSeconds;
    private int paydayCount;
    private int level;
    private long progressSeconds;
    private boolean dirty;

    public PlayerRecord(UUID uuid, String name, long activeSeconds, int paydayCount, int level, long progressSeconds) {
        this.uuid = uuid;
        this.name = name == null ? "" : name;
        this.activeSeconds = Math.max(0L, activeSeconds);
        this.paydayCount = Math.max(0, paydayCount);
        this.level = Math.max(1, level);
        this.progressSeconds = Math.max(0L, progressSeconds);
        this.dirty = false;
    }

    public static PlayerRecord createNew(UUID uuid, String name) {
        PlayerRecord record = new PlayerRecord(uuid, name, 0L, 0, 1, 0L);
        record.dirty = true;
        return record;
    }

    public UUID uuid() {
        return uuid;
    }

    public String name() {
        return name;
    }

    public void setName(String name) {
        String next = name == null ? "" : name;
        if (!this.name.equals(next)) {
            this.name = next;
            dirty = true;
        }
    }

    public long activeSeconds() {
        return activeSeconds;
    }

    public void setActiveSeconds(long activeSeconds) {
        long next = Math.max(0L, activeSeconds);
        if (this.activeSeconds != next) {
            this.activeSeconds = next;
            dirty = true;
        }
    }

    public void addActiveSeconds(long delta) {
        if (delta <= 0L) {
            return;
        }
        activeSeconds += delta;
        dirty = true;
    }

    public int paydayCount() {
        return paydayCount;
    }

    public void setPaydayCount(int paydayCount) {
        int next = Math.max(0, paydayCount);
        if (this.paydayCount != next) {
            this.paydayCount = next;
            dirty = true;
        }
    }

    public void incrementPaydayCount() {
        paydayCount++;
        dirty = true;
    }

    public int level() {
        return level;
    }

    public void setLevel(int level) {
        int next = Math.max(1, level);
        if (this.level != next) {
            this.level = next;
            dirty = true;
        }
    }

    public long progressSeconds() {
        return progressSeconds;
    }

    public void setProgressSeconds(long progressSeconds) {
        long next = Math.max(0L, progressSeconds);
        if (this.progressSeconds != next) {
            this.progressSeconds = next;
            dirty = true;
        }
    }

    public void addProgressSeconds(long delta) {
        if (delta <= 0L) {
            return;
        }
        progressSeconds += delta;
        dirty = true;
    }

    public boolean isDirty() {
        return dirty;
    }

    public void markClean() {
        dirty = false;
    }

    public void markDirty() {
        dirty = true;
    }

    public void reset() {
        activeSeconds = 0L;
        paydayCount = 0;
        level = 1;
        progressSeconds = 0L;
        dirty = true;
    }
}
