package dev.payday.storage;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.bukkit.entity.Player;

public final class PlayerRepository {

    private final PlayerStore store;
    private final Map<UUID, PlayerRecord> cache = new ConcurrentHashMap<>();

    public PlayerRepository(PlayerStore store) {
        this.store = store;
    }

    public PlayerStore store() {
        return store;
    }

    public PlayerRecord getOrCreate(Player player) {
        return cache.computeIfAbsent(player.getUniqueId(), uuid ->
                store.load(uuid).orElseGet(() -> PlayerRecord.createNew(uuid, player.getName()))
        );
    }

    public Optional<PlayerRecord> find(UUID uuid) {
        PlayerRecord cached = cache.get(uuid);
        if (cached != null) {
            return Optional.of(cached);
        }
        return store.load(uuid).map(record -> {
            cache.put(uuid, record);
            return record;
        });
    }

    public PlayerRecord getOrLoad(UUID uuid, String fallbackName) {
        return find(uuid).orElseGet(() -> {
            PlayerRecord created = PlayerRecord.createNew(uuid, fallbackName);
            cache.put(uuid, created);
            return created;
        });
    }

    public void unload(UUID uuid) {
        PlayerRecord record = cache.remove(uuid);
        if (record != null && record.isDirty()) {
            store.save(record);
        }
    }

    public void save(PlayerRecord record) {
        store.save(record);
    }

    public void saveDirty() {
        for (PlayerRecord record : cache.values()) {
            if (record.isDirty()) {
                store.save(record);
            }
        }
    }

    public void saveAll() {
        for (PlayerRecord record : cache.values()) {
            store.save(record);
        }
    }

    public Collection<PlayerRecord> cached() {
        return cache.values();
    }

    public List<PlayerRecord> top(int limit) {
        saveDirty();
        return store.topByPaydayCount(limit);
    }

    public Optional<Integer> rank(UUID uuid) {
        saveDirty();
        return store.rankOf(uuid);
    }
}
