package dev.payday.storage;

import java.io.File;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;
import org.bukkit.configuration.file.YamlConfiguration;

public final class YamlStore implements PlayerStore {

    private final File playersFolder;
    private final Logger logger;

    public YamlStore(File playersFolder, Logger logger) {
        this.playersFolder = playersFolder;
        this.logger = logger;
        if (!playersFolder.exists() && !playersFolder.mkdirs()) {
            logger.warning("Could not create players folder: " + playersFolder.getAbsolutePath());
        }
    }

    @Override
    public String type() {
        return "yaml";
    }

    /**
     * Rewrites all player YAML files to the seconds schema and drops legacy millis keys.
     */
    public int migrateAllPlayerFiles() {
        File[] files = playersFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null || files.length == 0) {
            return 0;
        }
        int migrated = 0;
        for (File file : files) {
            try {
                if (migrateFile(file)) {
                    migrated++;
                }
            } catch (Exception exception) {
                logger.log(Level.WARNING, "Failed to migrate player file " + file.getName(), exception);
            }
        }
        if (migrated > 0) {
            logger.info("Migrated " + migrated + " player YAML file(s) to seconds format.");
        }
        return migrated;
    }

    private boolean migrateFile(File file) throws IOException {
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        boolean hasLegacy = yaml.contains("active-millis") || yaml.contains("progress-millis");
        boolean missingSeconds = !yaml.contains("active-seconds") || !yaml.contains("progress-seconds");
        if (!hasLegacy && !missingSeconds) {
            return false;
        }

        String uuidRaw = yaml.getString("uuid");
        UUID uuid;
        try {
            if (uuidRaw != null && !uuidRaw.isBlank()) {
                uuid = UUID.fromString(uuidRaw);
            } else {
                String base = file.getName();
                int dot = base.lastIndexOf('.');
                uuid = UUID.fromString(dot > 0 ? base.substring(0, dot) : base);
            }
        } catch (IllegalArgumentException exception) {
            logger.warning("Skipping invalid player file name: " + file.getName());
            return false;
        }

        long active = readSeconds(yaml, "active-seconds", "active-millis");
        long progress = readSeconds(yaml, "progress-seconds", "progress-millis");
        PlayerRecord record = new PlayerRecord(
                uuid,
                yaml.getString("name", ""),
                active,
                yaml.getInt("payday-count", 0),
                yaml.getInt("level", 1),
                progress
        );
        save(record);
        return true;
    }

    @Override
    public Optional<PlayerRecord> load(UUID uuid) {
        File file = fileFor(uuid);
        if (!file.exists()) {
            return Optional.empty();
        }
        YamlConfiguration yaml = YamlConfiguration.loadConfiguration(file);
        long active = readSeconds(yaml, "active-seconds", "active-millis");
        long progress = readSeconds(yaml, "progress-seconds", "progress-millis");
        PlayerRecord record = new PlayerRecord(
                uuid,
                yaml.getString("name", ""),
                active,
                yaml.getInt("payday-count", 0),
                yaml.getInt("level", 1),
                progress
        );
        if (!yaml.contains("active-seconds") || !yaml.contains("progress-seconds")
                || yaml.contains("active-millis") || yaml.contains("progress-millis")) {
            save(record);
        }
        return Optional.of(record);
    }

    private static long readSeconds(YamlConfiguration yaml, String secondsKey, String legacyMillisKey) {
        if (yaml.contains(secondsKey)) {
            return Math.max(0L, yaml.getLong(secondsKey, 0L));
        }
        if (yaml.contains(legacyMillisKey)) {
            return Math.max(0L, yaml.getLong(legacyMillisKey, 0L) / 1000L);
        }
        return 0L;
    }

    @Override
    public void save(PlayerRecord record) {
        File file = fileFor(record.uuid());
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.set("uuid", record.uuid().toString());
        yaml.set("name", record.name());
        yaml.set("active-seconds", record.activeSeconds());
        yaml.set("payday-count", record.paydayCount());
        yaml.set("level", record.level());
        yaml.set("progress-seconds", record.progressSeconds());
        try {
            yaml.save(file);
            record.markClean();
        } catch (IOException exception) {
            logger.log(Level.SEVERE, "Failed to save player yaml " + record.uuid(), exception);
        }
    }

    @Override
    public List<PlayerRecord> topByPaydayCount(int limit) {
        List<PlayerRecord> all = loadAll();
        all.sort(Comparator
                .comparingInt(PlayerRecord::paydayCount).reversed()
                .thenComparing(Comparator.comparingLong(PlayerRecord::activeSeconds).reversed()));
        int capped = Math.min(Math.max(1, limit), all.size());
        return new ArrayList<>(all.subList(0, capped));
    }

    @Override
    public Optional<Integer> rankOf(UUID uuid) {
        List<PlayerRecord> all = loadAll();
        all.sort(Comparator
                .comparingInt(PlayerRecord::paydayCount).reversed()
                .thenComparing(Comparator.comparingLong(PlayerRecord::activeSeconds).reversed()));
        for (int i = 0; i < all.size(); i++) {
            if (all.get(i).uuid().equals(uuid)) {
                return Optional.of(i + 1);
            }
        }
        return Optional.empty();
    }

    private List<PlayerRecord> loadAll() {
        List<PlayerRecord> records = new ArrayList<>();
        File[] files = playersFolder.listFiles((dir, name) -> name.endsWith(".yml"));
        if (files == null) {
            return records;
        }
        for (File file : files) {
            String base = file.getName();
            int dot = base.lastIndexOf('.');
            String uuidPart = dot > 0 ? base.substring(0, dot) : base;
            try {
                UUID uuid = UUID.fromString(uuidPart);
                load(uuid).ifPresent(records::add);
            } catch (IllegalArgumentException ignored) {
                logger.warning("Skipping invalid player file name: " + file.getName());
            }
        }
        return records;
    }

    private File fileFor(UUID uuid) {
        return new File(playersFolder, uuid + ".yml");
    }

    @Override
    public void close() {
        // no-op
    }
}
