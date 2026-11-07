package dev.payday.storage;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.logging.Level;
import java.util.logging.Logger;

public final class SqliteStore implements PlayerStore {

    private final Logger logger;
    private final Connection connection;

    public SqliteStore(File databaseFile, Logger logger) throws SQLException {
        this.logger = logger;
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException exception) {
            throw new SQLException("SQLite JDBC driver missing", exception);
        }
        this.connection = DriverManager.getConnection("jdbc:sqlite:" + databaseFile.getAbsolutePath());
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate("""
                    CREATE TABLE IF NOT EXISTS players (
                        uuid TEXT PRIMARY KEY NOT NULL,
                        name TEXT NOT NULL,
                        active_seconds INTEGER NOT NULL DEFAULT 0,
                        payday_count INTEGER NOT NULL DEFAULT 0,
                        level INTEGER NOT NULL DEFAULT 1,
                        progress_seconds INTEGER NOT NULL DEFAULT 0
                    )
                    """);
        }
        migrateFromMillisIfNeeded();
    }

    private void migrateFromMillisIfNeeded() throws SQLException {
        boolean hasMillis = false;
        boolean hasSeconds = false;
        try (Statement statement = connection.createStatement();
             ResultSet columns = statement.executeQuery("PRAGMA table_info(players)")) {
            while (columns.next()) {
                String name = columns.getString("name");
                if ("active_millis".equals(name) || "progress_millis".equals(name)) {
                    hasMillis = true;
                }
                if ("active_seconds".equals(name) || "progress_seconds".equals(name)) {
                    hasSeconds = true;
                }
            }
        }
        if (!hasMillis) {
            return;
        }
        try (Statement statement = connection.createStatement()) {
            if (!hasSeconds) {
                statement.executeUpdate("ALTER TABLE players ADD COLUMN active_seconds INTEGER NOT NULL DEFAULT 0");
                statement.executeUpdate("ALTER TABLE players ADD COLUMN progress_seconds INTEGER NOT NULL DEFAULT 0");
            }
            statement.executeUpdate("""
                    UPDATE players SET
                        active_seconds = CASE
                            WHEN active_seconds = 0 AND active_millis > 0 THEN active_millis / 1000
                            ELSE active_seconds
                        END,
                        progress_seconds = CASE
                            WHEN progress_seconds = 0 AND progress_millis > 0 THEN progress_millis / 1000
                            ELSE progress_seconds
                        END
                    """);
            logger.info("Migrated SQLite player times from milliseconds to seconds.");
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "SQLite millis→seconds migration skipped or partial", exception);
        }
    }

    @Override
    public String type() {
        return "sqlite";
    }

    @Override
    public Optional<PlayerRecord> load(UUID uuid) {
        String sql = """
                SELECT uuid, name, active_seconds, payday_count, level, progress_seconds
                FROM players WHERE uuid = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(map(result));
            }
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Failed to load player " + uuid, exception);
            return Optional.empty();
        }
    }

    @Override
    public void save(PlayerRecord record) {
        String sql = """
                INSERT INTO players (uuid, name, active_seconds, payday_count, level, progress_seconds)
                VALUES (?, ?, ?, ?, ?, ?)
                ON CONFLICT(uuid) DO UPDATE SET
                    name = excluded.name,
                    active_seconds = excluded.active_seconds,
                    payday_count = excluded.payday_count,
                    level = excluded.level,
                    progress_seconds = excluded.progress_seconds
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, record.uuid().toString());
            statement.setString(2, record.name());
            statement.setLong(3, record.activeSeconds());
            statement.setInt(4, record.paydayCount());
            statement.setInt(5, record.level());
            statement.setLong(6, record.progressSeconds());
            statement.executeUpdate();
            record.markClean();
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Failed to save player " + record.uuid(), exception);
        }
    }

    @Override
    public List<PlayerRecord> topByPaydayCount(int limit) {
        String sql = """
                SELECT uuid, name, active_seconds, payday_count, level, progress_seconds
                FROM players
                ORDER BY payday_count DESC, active_seconds DESC
                LIMIT ?
                """;
        List<PlayerRecord> results = new ArrayList<>();
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setInt(1, Math.max(1, limit));
            try (ResultSet result = statement.executeQuery()) {
                while (result.next()) {
                    results.add(map(result));
                }
            }
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Failed to load payday top list", exception);
        }
        return results;
    }

    @Override
    public Optional<Integer> rankOf(UUID uuid) {
        String sql = """
                SELECT 1 + (
                    SELECT COUNT(*) FROM players other
                    WHERE other.payday_count > me.payday_count
                       OR (other.payday_count = me.payday_count AND other.active_seconds > me.active_seconds)
                ) AS rank
                FROM players me
                WHERE me.uuid = ?
                """;
        try (PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, uuid.toString());
            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return Optional.empty();
                }
                return Optional.of(result.getInt("rank"));
            }
        } catch (SQLException exception) {
            logger.log(Level.SEVERE, "Failed to resolve payday rank for " + uuid, exception);
            return Optional.empty();
        }
    }

    private static PlayerRecord map(ResultSet result) throws SQLException {
        return new PlayerRecord(
                UUID.fromString(result.getString("uuid")),
                result.getString("name"),
                result.getLong("active_seconds"),
                result.getInt("payday_count"),
                result.getInt("level"),
                result.getLong("progress_seconds")
        );
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException exception) {
            logger.log(Level.WARNING, "Failed to close SQLite connection", exception);
        }
    }
}
