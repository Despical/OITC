/*
 * One in the Chamber - A one-shot archery minigame for Minecraft.
 * Copyright (C) 2026  Berke Akçen
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package dev.despical.oitc.database;

import dev.despical.commons.configuration.ConfigUtils;
import dev.despical.commons.database.MySQLDatabase;
import dev.despical.oitc.stats.StatisticType;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.stats.offline.OfflineStats;
import dev.despical.oitc.user.User;
import org.bukkit.OfflinePlayer;
import org.bukkit.configuration.file.FileConfiguration;

import java.sql.*;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.logging.Level;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public final class MySQLStorage extends Database {

    private final String statsTable;
    private final String legacyTable;
    private final MySQLDatabase database;
    private final ExecutorService executor;
    private boolean initialized;

    private final String selectQuery;
    private final String upsertQuery;

    public MySQLStorage() {
        this.executor = Executors.newSingleThreadExecutor();

        FileConfiguration config = ConfigUtils.getConfig(plugin, "mysql");
        this.statsTable = config.getString("stats-table", "oitc_stats_v3");
        this.legacyTable = config.getString("legacy-stats-table", "");

        if (!statsTable.matches("[A-Za-z0-9_]{1,64}") || !legacyTable.matches("[A-Za-z0-9_]{0,64}")
            || statsTable.equalsIgnoreCase(legacyTable)) {
            throw new IllegalArgumentException("Check the OITC stats table names in mysql.yml.");
        }

        this.database = new MySQLDatabase(config);
        this.database.setLogger(plugin.getLogger());

        this.selectQuery = "SELECT * FROM `%s` WHERE `uuid` = ?;".formatted(statsTable);
        this.upsertQuery = buildUpsertQuery();

        this.initializeDatabase();
    }

    private String buildUpsertQuery() {
        StringBuilder columnBuilder = new StringBuilder("`uuid`, `name`");
        StringBuilder valuesBuilder = new StringBuilder("?, ?");
        StringBuilder updateBuilder = new StringBuilder("`name` = VALUES(`name`)");

        for (StatisticType<?> type : Statistics.getPersistentStats()) {
            columnBuilder.append(", `").append(type.getKey()).append("`");
            valuesBuilder.append(", ?");
            updateBuilder.append(", `").append(type.getKey()).append("` = VALUES(`").append(type.getKey()).append("`)");
        }

        return "INSERT INTO `%s` (%s) VALUES (%s) ON DUPLICATE KEY UPDATE %s;"
            .formatted(statsTable, columnBuilder, valuesBuilder, updateBuilder);
    }

    private void initializeDatabase() {
        executor.submit(() -> {
            try (Connection connection = database.getConnection();
                 Statement statement = connection.createStatement()
            ) {
                StringBuilder columns = new StringBuilder();
                for (StatisticType<?> type : Statistics.getPersistentStats()) {
                    columns.append(",\n    `").append(type.getKey()).append("` ").append(getColumnDefinition(type));
                }

                String tableQuery = """
                    CREATE TABLE IF NOT EXISTS `%s` (
                        `uuid` CHAR(36) PRIMARY KEY,
                        `name` VARCHAR(32) NOT NULL%s
                    );
                    """.formatted(statsTable, columns.toString());

                statement.executeUpdate(tableQuery);
                ensureMissingColumns(connection);
                if (!legacyTable.isEmpty()) {
                    int imported = statement.executeUpdate(legacyImportQuery(statsTable, legacyTable));
                    plugin.getLogger().info("Imported " + imported + " missing player records from OITC 2.x.");
                }
                initialized = true;
            } catch (Exception exception) {
                plugin.getLogger().log(Level.SEVERE, "Database initialization failed. OITC will disable to protect player data.", exception);
                if (plugin.isEnabled()) {
                    plugin.getServer().getScheduler().runTask(plugin, () -> plugin.getServer().getPluginManager().disablePlugin(plugin));
                }
            }
        });
    }

    static String legacyImportQuery(String target, String source) {
        return """
            INSERT INTO %s (uuid, name, kills, deaths, highest_score, games_played, wins, loses)
            SELECT old.UUID, old.name, old.kills, old.deaths, old.highestscore, old.gamesplayed, old.wins, old.loses
            FROM %s AS old
            LEFT JOIN %s AS current_stats ON current_stats.uuid = old.UUID
            WHERE current_stats.uuid IS NULL
            """.formatted("`" + target + "`", "`" + source + "`", "`" + target + "`");
    }

    private void ensureMissingColumns(Connection connection) throws SQLException {
        Set<String> existingColumns = new HashSet<>();

        try (ResultSet columns = connection.getMetaData().getColumns(connection.getCatalog(), null, statsTable, null)) {
            while (columns.next()) {
                existingColumns.add(columns.getString("COLUMN_NAME").toLowerCase(Locale.ENGLISH));
            }
        }

        List<String> missingColumns = new ArrayList<>();
        for (StatisticType<?> type : Statistics.getPersistentStats()) {
            if (!existingColumns.contains(type.getKey().toLowerCase(Locale.ENGLISH))) {
                missingColumns.add("ADD COLUMN `" + type.getKey() + "` " + getColumnDefinition(type));
            }
        }

        if (missingColumns.isEmpty()) {
            return;
        }

        String alterTableQuery = "ALTER TABLE `" + statsTable + "` " + String.join(", ", missingColumns) + ";";
        try (Statement statement = connection.createStatement()) {
            statement.executeUpdate(alterTableQuery);
        }

        plugin.getLogger().info("MySQL stats table updated with new statistic columns: " + missingColumns.size());
    }

    private String getColumnDefinition(StatisticType<?> type) {
        if (type.getType() == Integer.class) {
            return "INT NOT NULL DEFAULT " + type.getDefaultValue();
        }

        return "LONGTEXT";
    }

    @Override
    public void loadData(User user) {
        executor.execute(() -> {
            if (!initialized) return;

            try (Connection connection = database.getConnection();
                 PreparedStatement statement = connection.prepareStatement(selectQuery)) {
                statement.setString(1, user.getUUID().toString());

                try (ResultSet result = statement.executeQuery()) {
                    OfflineStats record = result.next() ? mapResultSetToOfflineStats(result)
                        : new OfflineStats(user.getUUID(), user.getName());

                    if (!plugin.isEnabled()) return;
                    plugin.getServer().getScheduler().runTask(plugin, () -> {
                        if (plugin.getUserManager().getUser(user.getUUID()) != user) return;

                        for (StatisticType<?> type : Statistics.getPersistentStats()) {
                            loadStatistic(user, type, record);
                        }

                        user.markStatisticsLoaded();
                    });
                }
            } catch (Exception exception) {
                plugin.getLogger().log(Level.WARNING, "Failed to load stats for " + user.getName() + ". Reconnect to retry.", exception);
            }
        });
    }

    private <T> void loadStatistic(User user, StatisticType<T> type, OfflineStats record) {
        user.loadStatistic(type, record.getStat(type));
    }

    @Override
    public CompletableFuture<OfflineStats> fetchOfflineData(OfflinePlayer player) {
        return CompletableFuture.supplyAsync(() -> loadOfflineData(player), executor);
    }

    @Override
    public CompletableFuture<Set<OfflineStats>> fetchAllPlayers() {
        return CompletableFuture.supplyAsync(() -> initialized ? getAllPlayers() : Set.of(), executor);
    }

    @Override
    public OfflineStats loadOfflineData(OfflinePlayer player) {
        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(selectQuery)
        ) {
            statement.setString(1, player.getUniqueId().toString());

            try (ResultSet result = statement.executeQuery()) {
                if (!result.next()) {
                    return null;
                }

                return mapResultSetToOfflineStats(result);
            }
        } catch (SQLException exception) {
            plugin.getLogger().log(Level.WARNING, "Failed to load offline stats for " + player.getName(), exception);
            return null;
        }
    }

    @Override
    public Set<OfflineStats> getAllPlayers() {
        Set<OfflineStats> allStats = new HashSet<>();
        String query = "SELECT * FROM `%s`".formatted(statsTable);

        try (Connection connection = database.getConnection();
             PreparedStatement statement = connection.prepareStatement(query);
             ResultSet result = statement.executeQuery()) {

            while (result.next()) {
                allStats.add(mapResultSetToOfflineStats(result));
            }
        } catch (SQLException exception) {
            plugin.getLogger().log(Level.WARNING, "Failed to load all offline stats.", exception);
        }

        return allStats;
    }

    private OfflineStats mapResultSetToOfflineStats(ResultSet result) throws SQLException {
        UUID uuid = UUID.fromString(result.getString("uuid"));
        String name = result.getString("name");
        OfflineStats offlineStats = new OfflineStats(uuid, name);

        for (StatisticType<?> type : Statistics.getPersistentStats()) {
            applyStatToOfflineStats(offlineStats, type, result);
        }

        return offlineStats;
    }

    private <T> void applyStatToOfflineStats(OfflineStats offlineStats, StatisticType<T> type, ResultSet result) throws SQLException {
        Object rawValue = result.getObject(type.getKey());

        if (rawValue != null) {
            offlineStats.setStat(type, type.deserialize(rawValue));
        } else {
            offlineStats.setStat(type, type.getDefaultValue());
        }
    }

    @Override
    public void saveData(User user) {
        if (!user.isStatisticsLoaded()) return;

        PlayerSnapshot snapshot = PlayerSnapshot.of(user, null);
        executor.execute(() -> {
            try (Connection connection = database.getConnection();
                 PreparedStatement statement = connection.prepareStatement(upsertQuery)) {

                snapshot.bind(statement);
                statement.executeUpdate();
            } catch (SQLException exception) {
                plugin.getLogger().log(Level.WARNING, "An error occurred while saving stats.", exception);
            }
        });
    }

    @Override
    public void saveAllData() {
        List<PlayerSnapshot> activeUsers = snapshots(plugin.getUserManager().getUsers(), null);
        if (activeUsers.isEmpty()) return;

        executor.submit(() -> {
            try (Connection connection = database.getConnection();
                 PreparedStatement statement = connection.prepareStatement(upsertQuery)) {

                boolean originalAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);

                try {
                    for (PlayerSnapshot snapshot : activeUsers) {
                        snapshot.bind(statement);
                        statement.addBatch();
                    }

                    statement.executeBatch();
                    connection.commit();
                } catch (SQLException exception) {
                    connection.rollback();
                    plugin.getLogger().log(Level.WARNING, "Failed to execute batch data update.", exception);
                } finally {
                    connection.setAutoCommit(originalAutoCommit);
                }
            } catch (SQLException exception) {
                plugin.getLogger().log(Level.WARNING, "Database connection error during 'save all' operation.", exception);
            }
        });
    }

    @Override
    public CompletableFuture<Void> resetArenaRecords(String arenaId, Collection<User> activeUsers) {
        List<PlayerSnapshot> snapshots = snapshots(activeUsers, arenaId);
        CompletableFuture<Void> future = new CompletableFuture<>();

        executor.submit(() -> {
            String selectAllQuery = "SELECT `uuid`, `arena_best_scores` FROM `%s`;".formatted(statsTable);
            String updateRecordsQuery = "UPDATE `%s` SET `arena_best_scores` = ? WHERE `uuid` = ?;".formatted(statsTable);

            try (Connection connection = database.getConnection()) {
                boolean originalAutoCommit = connection.getAutoCommit();
                connection.setAutoCommit(false);

                try (PreparedStatement upsertStatement = connection.prepareStatement(upsertQuery);
                     PreparedStatement selectStatement = connection.prepareStatement(selectAllQuery);
                     PreparedStatement updateStatement = connection.prepareStatement(updateRecordsQuery)) {

                    for (PlayerSnapshot snapshot : snapshots) {
                        snapshot.bind(upsertStatement);
                        upsertStatement.addBatch();
                    }

                    if (!snapshots.isEmpty()) {
                        upsertStatement.executeBatch();
                    }

                    try (ResultSet result = selectStatement.executeQuery()) {
                        while (result.next()) {
                            Map<String, Long> arenaBestScores = deserializeArenaBestScores(result.getObject(Statistics.ARENA_BEST_SCORES.getKey()));
                            Map<String, Long> sanitizedArenaScores = sanitizeArenaBestScores(arenaBestScores, arenaId);

                            if (arenaBestScores.equals(sanitizedArenaScores)) {
                                continue;
                            }

                            updateStatement.setObject(1, Statistics.ARENA_BEST_SCORES.serialize(sanitizedArenaScores));
                            updateStatement.setString(2, result.getString("uuid"));
                            updateStatement.addBatch();
                        }
                    }

                    updateStatement.executeBatch();
                    connection.commit();
                    future.complete(null);
                } catch (SQLException exception) {
                    connection.rollback();
                    future.completeExceptionally(exception);
                } finally {
                    connection.setAutoCommit(originalAutoCommit);
                }
            } catch (Exception exception) {
                future.completeExceptionally(exception);
            }
        });

        return future;
    }

    private List<PlayerSnapshot> snapshots(Collection<User> players, String arenaId) {
        return players.stream().filter(User::isStatisticsLoaded)
            .map(user -> PlayerSnapshot.of(user, arenaId))
            .toList();
    }

    private Map<String, Long> deserializeArenaBestScores(Object rawValue) {
        if (rawValue == null) {
            return new HashMap<>();
        }

        return Statistics.ARENA_BEST_SCORES.deserialize(rawValue);
    }

    @Override
    public void shutdown() {
        saveAllData();
        executor.shutdown();

        try {
            if (!executor.awaitTermination(10, TimeUnit.SECONDS)) {
                plugin.getLogger().log(Level.WARNING, "Database operations timed out after 10 seconds. Forcing shutdown.");
                executor.shutdownNow();
            }
        } catch (InterruptedException exception) {
            executor.shutdownNow();
            Thread.currentThread().interrupt();
        } finally {
            database.shutdownConnPool();
        }
    }
}
