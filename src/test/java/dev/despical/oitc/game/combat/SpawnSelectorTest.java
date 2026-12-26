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

package dev.despical.oitc.game.combat;

import org.bukkit.Location;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
class SpawnSelectorTest {

    @Test
    void maximizesDistanceToTheClosestOpponentAndPreservesFacing() {
        var world = org.mockito.Mockito.mock(org.bukkit.World.class);
        Location left = new Location(world, 0, 64, 0);
        Location center = new Location(world, 8, 64, 0, 80, -30);
        Location right = new Location(world, 20, 64, 0);
        Location spawn = SpawnSelector.select(List.of(left, center, right), List.of(left, right));

        assertEquals(center, spawn);
        assertNotSame(center, spawn);
    }
}
