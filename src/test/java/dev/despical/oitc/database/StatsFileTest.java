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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
class StatsFileTest {

    @Test
    void replacesTheWholeSnapshotAndRemovesTemporaryFiles(@TempDir Path data) throws IOException {
        Path stats = data.resolve("data/stats.yml");
        StatsFile.write(stats, "old: snapshot with extra data");
        StatsFile.write(stats, "player: Berke");

        assertEquals("player: Berke", Files.readString(stats));
        try (var files = Files.list(stats.getParent())) {
            assertEquals(1, files.count());
        }
    }
}
