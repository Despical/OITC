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

import dev.despical.oitc.OITC;
import dev.despical.oitc.stats.offline.OfflineStats;
import dev.despical.oitc.user.User;
import org.bukkit.OfflinePlayer;

import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public sealed abstract class Database permits FlatFileStorage, MySQLStorage {

    protected static final OITC plugin = OITC.getInstance();

    public abstract void loadData(User user);

    public abstract OfflineStats loadOfflineData(OfflinePlayer player);

    public CompletableFuture<OfflineStats> fetchOfflineData(OfflinePlayer player) {
        return CompletableFuture.completedFuture(loadOfflineData(player));
    }

    public abstract Set<OfflineStats> getAllPlayers();

    public CompletableFuture<Set<OfflineStats>> fetchAllPlayers() {
        return CompletableFuture.completedFuture(getAllPlayers());
    }

    public abstract void saveData(User user);

    public abstract void saveAllData();

    public abstract CompletableFuture<Void> resetArenaRecords(String arenaId, Collection<User> activeUsers);

    public abstract void shutdown();

    protected final Map<String, Long> sanitizeArenaBestScores(Map<String, Long> scores, String arenaId) {
        Map<String, Long> sanitized = new HashMap<>(scores);
        sanitized.remove(arenaId);
        return sanitized;
    }
}
