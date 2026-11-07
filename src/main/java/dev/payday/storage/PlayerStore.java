package dev.payday.storage;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PlayerStore extends AutoCloseable {

    Optional<PlayerRecord> load(UUID uuid);

    void save(PlayerRecord record);

    List<PlayerRecord> topByPaydayCount(int limit);

    Optional<Integer> rankOf(UUID uuid);

    String type();

    @Override
    void close();
}
