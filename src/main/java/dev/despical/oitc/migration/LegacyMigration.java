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

package dev.despical.oitc.migration;

import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;

import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Imports the 2.x layout once, before any services read the configuration.
 * <p>
 * A backup is created only after the source files and converted YAML have
 * passed validation. The original flat file and MySQL table stay untouched.
 *
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
public final class LegacyMigration {

    private static final Map<String, String> STATISTICS = Map.of(
        "kills", "kills", "deaths", "deaths", "highestscore", "highest_score",
        "gamesplayed", "games_played", "wins", "wins", "loses", "loses"
    );

    private final Path folder;

    public LegacyMigration(Path folder) {
        this.folder = folder;
    }

    /**
     * @return true if a 2.x installation was upgraded
     * @throws IOException if the input cannot be read or backed up safely
     * @throws InvalidConfigurationException if a YAML file is malformed
     */
    public boolean migrate() throws IOException, InvalidConfigurationException {
        if (!Files.isDirectory(folder)) return false;

        YamlConfiguration config = read("config.yml");
        YamlConfiguration arenas = read("arenas.yml");
        if (config.contains("database")) return false;
        if (!config.contains("Winning-Score") && !config.contains("Database-Enabled")
            && !arenas.isConfigurationSection("instances")) {
            return false;
        }

        if (Files.exists(folder.resolve("legacy-2.x")) || Files.exists(folder.resolve("data/stats.yml"))) {
            throw new IOException("Mixed OITC data. Back up both versions and restore a clean 2.x folder before retrying.");
        }

        Map<String, YamlConfiguration> converted = new LinkedHashMap<>();
        if (Files.exists(folder.resolve("stats.yml"))) {
            converted.put("data/stats.yml", convertStatistics(read("stats.yml")));
        }

        converted.put("mysql.yml", convertDatabase(read("mysql.yml"), config.getBoolean("Database-Enabled")));
        converted.put("messages.yml", defaults("messages.yml"));
        converted.put("items.yml", defaults("items.yml"));
        converted.put("rewards.yml", defaults("rewards.yml"));
        converted.put("arenas.yml", convertArenas(arenas, config.getInt("Winning-Score", 25)));
        converted.put("config.yml", convertConfig(config));

        for (YamlConfiguration file : converted.values()) {
            new YamlConfiguration().loadFromString(file.saveToString());
        }

        Path backup = Files.createDirectory(folder.resolve("legacy-2.x"));
        try (var files = Files.list(folder)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (file.toString().endsWith(".yml")) {
                    Files.copy(file, backup.resolve(file.getFileName()));
                }
            }
        }

        for (var entry : converted.entrySet()) {
            Path target = folder.resolve(entry.getKey());
            Files.createDirectories(target.getParent());
            Path staged = target.resolveSibling(target.getFileName() + ".new");
            Files.writeString(staged, entry.getValue().saveToString());
            Files.move(staged, target, StandardCopyOption.REPLACE_EXISTING);
        }

        return true;
    }

    private YamlConfiguration read(String name) throws IOException, InvalidConfigurationException {
        Path file = folder.resolve(name);
        YamlConfiguration yaml = new YamlConfiguration();
        if (Files.exists(file)) yaml.load(file.toFile());
        return yaml;
    }

    private YamlConfiguration defaults(String name) throws IOException, InvalidConfigurationException {
        YamlConfiguration yaml = new YamlConfiguration();

        try (var resource = LegacyMigration.class.getResourceAsStream("/" + name)) {
            if (resource == null) throw new IOException("Missing bundled " + name);
            yaml.load(new InputStreamReader(resource, StandardCharsets.UTF_8));
        }

        return yaml;
    }

    private YamlConfiguration convertConfig(YamlConfiguration old) throws IOException, InvalidConfigurationException {
        YamlConfiguration config = defaults("config.yml");
        config.set("database", old.getBoolean("Database-Enabled") ? "mysql" : "flat");
        copy(old, config, "Time-Settings.Default-Gameplay-Time", "time-settings.game-time");
        copy(old, config, "Time-Settings.Lobby-Waiting-Time", "time-settings.waiting-time");
        copy(old, config, "Time-Settings.Lobby-Starting-Time", "time-settings.pre-game-waiting-time");
        copy(old, config, "Time-Settings.Ending-Time", "time-settings.ending-time");
        copy(old, config, "Respawn-Protection.Invulnerable", "combat.spawn-protection");
        copy(old, config, "Heal-On-Kill", "combat.heal-on-kill");
        copy(old, config, "Regen-Enabled", "combat.regeneration");
        copy(old, config, "Instant-Leave", "instant-leave");
        copy(old, config, "Name-Tags-Hidden", "name-tags-hidden");
        copy(old, config, "Level-Countdown-Enabled", "level-bar-timer");
        copy(old, config, "Chat-Format-Enabled", "chat-settings.enable-formatting");
        copy(old, config, "Scoreboard-Enabled", "scoreboard-enabled");
        copy(old, config, "Block-Commands", "command-settings.disable-commands-while-playing");
        config.set("chat-settings.separate-chat", !old.getBoolean("Disable-Separate-Chat"));
        List<String> allowed = config.getStringList("command-settings.allowed-commands");
        allowed.addAll(old.getStringList("Whitelisted-Commands"));
        config.set("command-settings.allowed-commands", allowed);
        return config;
    }

    private YamlConfiguration convertDatabase(YamlConfiguration old, boolean enabled) throws IOException, InvalidConfigurationException {
        YamlConfiguration database = defaults("mysql.yml");
        for (String key : List.of("address", "user", "password")) {
            copy(old, database, key, key);
        }

        if (enabled) {
            String source = old.getString("table", "oitc_stats");
            if (!source.matches("[A-Za-z0-9_]{1,61}")) {
                throw new IOException("Check the legacy MySQL table name before migration.");
            }
            database.set("legacy-stats-table", source);
            database.set("stats-table", source + "_v3");
        }

        return database;
    }

    private void copy(ConfigurationSection old, ConfigurationSection target, String from, String to) {
        if (old.contains(from)) target.set(to, old.get(from));
    }

    private YamlConfiguration convertArenas(YamlConfiguration old, int target) throws IOException {
        YamlConfiguration result = new YamlConfiguration();
        ConfigurationSection instances = old.getConfigurationSection("instances");
        if (instances == null && !old.getKeys(false).isEmpty()) {
            throw new IOException("Expected the 2.x 'instances' section in arenas.yml.");
        }

        if (instances == null) return result;

        for (String id : instances.getKeys(false)) {
            ConfigurationSection arena = instances.getConfigurationSection(id);
            if (arena == null || !id.matches("[A-Za-z0-9_-]+")) {
                throw new IOException("Check the legacy arena ID: " + id);
            }

            var section = result.createSection(id);
            section.set("ready", arena.getBoolean("ready"));
            section.set("map-name", arena.getString("mapName", id));
            section.set("min-players", arena.getInt("minimumPlayers", 2));
            section.set("max-players", arena.getInt("maximumPlayers", 10));
            section.set("winning-score", Math.max(1, target));
            section.set("lobby", arena.getString("lobbyLocation"));
            section.set("end", arena.getString("endLocation"));
            section.set("spawns", arena.getStringList("playersSpawnPoints"));
            section.set("signs", arena.getStringList("signs"));
        }

        return result;
    }

    private YamlConfiguration convertStatistics(YamlConfiguration old) throws IOException {
        YamlConfiguration result = new YamlConfiguration();

        for (String id : old.getKeys(false)) {
            try {
                UUID.fromString(id);
            } catch (IllegalArgumentException exception) {
                throw new IOException("Check the player UUID in stats.yml: " + id, exception);
            }

            var player = old.getConfigurationSection(id);
            if (player == null) throw new IOException("Missing statistics for " + id);

            if (player.contains("name")) result.set(id + ".name", player.getString("name"));
            STATISTICS.forEach((from, to) -> result.set(id + ".stats." + to, player.getInt(from)));
        }

        return result;
    }
}
