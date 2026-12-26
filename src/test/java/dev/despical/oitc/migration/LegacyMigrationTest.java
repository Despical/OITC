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

import org.bukkit.configuration.InvalidConfigurationException;
import org.bukkit.configuration.file.YamlConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
class LegacyMigrationTest {

    private static final String PLAYER = "e71503a0-abc1-4c44-9922-bec02e10ec5e";

    @TempDir
    Path folder;

    @Test
    void convertsReadyMapsAndPersistentScoresOnlyOnce() throws Exception {
        Files.writeString(folder.resolve("config.yml"), """
            Winning-Score: 15
            Time-Settings:
              Default-Gameplay-Time: 480
            Heal-On-Kill: true
            """);
        Files.writeString(folder.resolve("arenas.yml"), """
            instances:
              yard:
                ready: true
                mapName: The Yard
                minimumPlayers: 3
                maximumPlayers: 12
                lobbyLocation: 'world, 0, 64, 0, 0, 0'
                endLocation: 'world, 5, 64, 6, 90, 0'
                playersSpawnPoints: ['world, 1, 64, 1, 0, 0', 'world, 9, 64, 0, 0, 0']
                signs: ['world, 30, 64, 1, 90, 0']
            """);
        Files.writeString(folder.resolve("messages.yml"), "custom: Hello");
        Files.writeString(folder.resolve("stats.yml"), PLAYER + """
            :
              kills: 42
              deaths: 17
              gamesplayed: 6
              highestscore: 14
              wins: 4
              loses: 2
              local_kills: 7
            """);

        var migration = new LegacyMigration(folder);
        assertTrue(migration.migrate());
        assertEquals("custom: Hello", Files.readString(folder.resolve("legacy-2.x/messages.yml")));
        assertEquals(-1, Files.mismatch(folder.resolve("stats.yml"), folder.resolve("legacy-2.x/stats.yml")));
        assertEquals(480, load("config.yml").getInt("time-settings.game-time"));
        assertTrue(load("config.yml").getBoolean("combat.heal-on-kill"));

        var arena = load("arenas.yml");
        assertTrue(arena.getBoolean("yard.ready"));
        assertEquals(15, arena.getInt("yard.winning-score"));
        assertEquals(2, arena.getStringList("yard.spawns").size());
        assertEquals(1, arena.getStringList("yard.signs").size());
        assertEquals(3, arena.getInt("yard.min-players"));

        var stats = load("data/stats.yml").getConfigurationSection(PLAYER + ".stats");
        assertNotNull(stats);
        assertEquals(42, stats.getInt("kills"));
        assertEquals(17, stats.getInt("deaths"));
        assertEquals(6, stats.getInt("games_played"));
        assertEquals(14, stats.getInt("highest_score"));
        assertEquals(4, stats.getInt("wins"));
        assertEquals(2, stats.getInt("loses"));
        assertFalse(stats.contains("local_kills"));

        Files.writeString(folder.resolve("messages.yml"), "edited: true");
        assertFalse(migration.migrate());
        assertTrue(load("messages.yml").getBoolean("edited"));
    }

    @Test
    void invalidInputDoesNotOverwriteOriginals() throws Exception {
        Files.writeString(folder.resolve("config.yml"), "Winning-Score: 20");
        Files.writeString(folder.resolve("stats.yml"), "invalid: [");
        assertThrows(InvalidConfigurationException.class, () -> new LegacyMigration(folder).migrate());
        assertFalse(Files.exists(folder.resolve("legacy-2.x")));
        assertEquals(20, load("config.yml").getInt("Winning-Score"));
    }

    @Test
    void refusesToMixExistingStatsWithOldFiles() throws Exception {
        Files.writeString(folder.resolve("config.yml"), "Winning-Score: 15");
        Files.createDirectories(folder.resolve("data"));
        Files.writeString(folder.resolve("data/stats.yml"), "untouched: true");
        assertThrows(IOException.class, () -> new LegacyMigration(folder).migrate());
        assertTrue(load("data/stats.yml").getBoolean("untouched"));
    }

    @Test
    void keepsMySqlSeparateFromExistingTables() throws Exception {
        Files.writeString(folder.resolve("config.yml"), "Database-Enabled: true");
        Files.writeString(folder.resolve("mysql.yml"), "table: chamber");
        assertTrue(new LegacyMigration(folder).migrate());
        assertEquals("mysql", load("config.yml").getString("database"));
        assertEquals("chamber", load("mysql.yml").getString("legacy-stats-table"));
        assertEquals("chamber_v3", load("mysql.yml").getString("stats-table"));
    }

    @Test
    void leavesFreshAndModernInstallsAlone() throws Exception {
        var migration = new LegacyMigration(folder);
        assertFalse(migration.migrate());
        Files.writeString(folder.resolve("config.yml"), "database: flat");
        Files.writeString(folder.resolve("arenas.yml"), "instances: {}");
        assertFalse(migration.migrate());
    }

    private YamlConfiguration load(String name) throws Exception {
        YamlConfiguration yaml = new YamlConfiguration();
        yaml.load(folder.resolve(name).toFile());
        return yaml;
    }
}
