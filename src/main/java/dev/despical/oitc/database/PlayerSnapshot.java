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

import dev.despical.oitc.stats.StatisticType;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import org.jetbrains.annotations.Nullable;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
record PlayerSnapshot(List<Object> values) {

    /**
     * Captures a player's persistent values before handing them to the database thread.
     *
     * @param user the player whose statistics should be saved
     * @param resetArena the arena to exclude when resetting records, or null for a regular save
     * @return a detached row in the same order as the upsert statement
     */
    static PlayerSnapshot of(User user, @Nullable String resetArena) {
        List<Object> values = new ArrayList<>();
        values.add(user.getUUID().toString());
        values.add(user.getName());

        for (StatisticType<?> type : Statistics.getPersistentStats()) {
            if (type == Statistics.ARENA_BEST_SCORES && resetArena != null) {
                var scores = new HashMap<>(user.getStatistic(Statistics.ARENA_BEST_SCORES));
                scores.remove(resetArena);
                values.add(Statistics.ARENA_BEST_SCORES.serialize(scores));
            } else {
                values.add(serialize(user, type));
            }
        }

        return new PlayerSnapshot(List.copyOf(values));
    }

    private static <T> Object serialize(User user, StatisticType<T> type) {
        return type.serialize(user.getStatistic(type));
    }

    void bind(PreparedStatement statement) throws SQLException {
        for (int index = 0; index < values.size(); index++) {
            statement.setObject(index + 1, values.get(index));
        }
    }
}
