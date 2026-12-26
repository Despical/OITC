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

package dev.despical.oitc.stats.offline;

import com.google.common.cache.Cache;
import com.google.common.cache.CacheBuilder;
import dev.despical.oitc.OITC;
import org.bukkit.OfflinePlayer;

import java.util.UUID;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public class StatsCacheManager {

    private final OITC plugin;
    private final Cache<UUID, OfflineStats> offlineCache;

    public StatsCacheManager(OITC plugin) {
        this.plugin = plugin;
        this.offlineCache = CacheBuilder.newBuilder()
            .expireAfterWrite(10, TimeUnit.MINUTES)
            .maximumSize(1000)
            .build();
    }

    /**
     * Resolves an offline record and opens the requesting menu on the server thread.
     * MySQL queries share the writer queue so a recent logout is visible immediately.
     */
    public void fetch(OfflinePlayer player, Consumer<OfflineStats> callback) {
        UUID uuid = player.getUniqueId();
        OfflineStats cached = offlineCache.getIfPresent(uuid);
        if (cached != null) {
            callback.accept(cached);
            return;
        }

        plugin.getDatabase().fetchOfflineData(player).thenAccept(loaded -> {
            if (!plugin.isEnabled()) return;
            plugin.getServer().getScheduler().runTask(plugin, () -> {
                OfflineStats result = loaded == null ? new OfflineStats(uuid, player.getName()) : loaded;
                offlineCache.put(uuid, result);
                callback.accept(result);
            });
        });
    }

    public void invalidateAll() {
        offlineCache.invalidateAll();
    }

    public void invalidate(UUID uuid) {
        offlineCache.invalidate(uuid);
    }
}
