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

import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
class PlayerSnapshotTest {

    @Test
    void aQueuedSaveCannotReadTheNextRoundOrAlterTheActivePlayer() {
        Player player = mock(Player.class);
        when(player.getUniqueId()).thenReturn(UUID.randomUUID());
        when(player.getName()).thenReturn("Archer");
        User user = new User(player);

        assertFalse(user.isStatisticsLoaded());
        user.loadStatistic(Statistics.KILLS, 12);
        user.getStatistic(Statistics.ARENA_BEST_SCORES).put("dock", 4L);
        user.getStatistic(Statistics.ARENA_BEST_SCORES).put("hall", 8L);
        user.markStatisticsLoaded();
        assertTrue(user.isStatisticsLoaded());

        PlayerSnapshot snapshot = PlayerSnapshot.of(user, "hall");
        user.loadStatistic(Statistics.KILLS, 18);
        user.getStatistic(Statistics.ARENA_BEST_SCORES).put("dock", 9L);

        var types = Statistics.getPersistentStats();
        assertEquals(types.size() + 2, snapshot.values().size());
        assertEquals(12, snapshot.values().get(2 + types.indexOf(Statistics.KILLS)));
        assertEquals("{\"dock\":4}", snapshot.values().get(2 + types.indexOf(Statistics.ARENA_BEST_SCORES)));
        assertEquals(8L, user.getStatistic(Statistics.ARENA_BEST_SCORES).get("hall"));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.values().clear());
    }
}
