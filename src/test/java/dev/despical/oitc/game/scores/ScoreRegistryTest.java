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

package dev.despical.oitc.game.scores;

import dev.despical.oitc.game.Game;
import dev.despical.oitc.user.User;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
class ScoreRegistryTest {

    @Test
    void ranksByKillsThenDeathsThenOrderAndResetsBetweenGames() {
        Game game = mock(Game.class);
        User first = mock(User.class);
        User second = mock(User.class);
        when(first.getUUID()).thenReturn(new UUID(0, 2));
        when(second.getUUID()).thenReturn(new UUID(0, 1));
        when(game.getUsers()).thenReturn(List.of(first, second));
        ScoreRegistry scores = new ScoreRegistry(game);
        scores.resetScores();
        scores.addScore(first, 5);
        scores.addScore(second, 5);
        scores.calculateWinner();
        assertSame(first, scores.getWinner());

        scores.recordDeath(first.getUUID());
        scores.calculateWinner();
        assertSame(second, scores.getWinner());
        assertEquals(second.getUUID(), scores.getTop3().keySet().iterator().next());

        scores.addScore(first, 6);
        scores.calculateWinner();
        assertSame(first, scores.getWinner());

        scores.resetScores();
        scores.calculateWinner();
        assertNull(scores.getWinner());
    }
}
