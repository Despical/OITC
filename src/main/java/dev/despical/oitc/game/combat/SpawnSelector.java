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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
public final class SpawnSelector {

    private SpawnSelector() {
    }

    /**
     * Chooses the point whose nearest opponent is farthest away.
     * Shuffling prevents predictable spawns on symmetric maps.
     *
     * @param spawns the arena's spawn points
     * @param opponents the positions to avoid
     * @return a copy of the chosen point, including its facing direction
     */
    public static Location select(List<Location> spawns, List<Location> opponents) {
        List<Location> candidates = new ArrayList<>(spawns);
        Collections.shuffle(candidates);

        Location best = candidates.getFirst();
        double bestDistance = -1D;

        for (Location candidate : candidates) {
            double nearest = Double.POSITIVE_INFINITY;

            for (Location opponent : opponents) {
                if (candidate.getWorld() == opponent.getWorld()) {
                    nearest = Math.min(nearest, candidate.distanceSquared(opponent));
                }
            }

            if (nearest > bestDistance) {
                bestDistance = nearest;
                best = candidate;
            }
        }

        return best.clone();
    }
}
