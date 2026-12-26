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

package dev.despical.oitc.leaderboard;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.stats.StatisticType;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.stats.offline.OfflineStats;
import dev.despical.oitc.user.User;
import org.jetbrains.annotations.Nullable;

import java.util.*;
import java.util.function.Function;

/**
 * @author Despical
 * <p>
 * Created at 1.11.2024
 */
public class LeaderboardManager {

    private final OITC plugin;
    private final Map<String, Leaderboard<?>> leaderboards;

    public LeaderboardManager(OITC plugin) {
        this.plugin = plugin;
        this.leaderboards = new HashMap<>();
    }

    public void refreshAllLeaderboards() {
        refreshAllLeaderboards(Collections.emptyList());
    }

    public void refreshAllLeaderboards(Collection<User> activeUsers) {
        Map<UUID, OfflineStats> snapshots = new HashMap<>();
        activeUsers.stream().filter(User::isStatisticsLoaded).forEach(user -> {
            OfflineStats stats = new OfflineStats(user.getUUID(), user.getName());
            Statistics.getPersistentStats().forEach(type -> copyStatistic(user, stats, type));
            snapshots.put(stats.getUuid(), stats);
        });

        plugin.getDatabase().fetchAllPlayers().thenAccept(stored -> {
            if (!plugin.isEnabled()) return;
            Runnable refresh = () -> rebuild(stored, snapshots);
            if (plugin.getServer().isPrimaryThread()) {
                refresh.run();
            } else {
                plugin.getServer().getScheduler().runTask(plugin, refresh);
            }
        });
    }

    private void rebuild(Set<OfflineStats> stored, Map<UUID, OfflineStats> snapshots) {
        Map<UUID, OfflineStats> allPlayers = new HashMap<>();
        stored.forEach(stats -> allPlayers.put(stats.getUuid(), stats));
        allPlayers.putAll(snapshots);

        leaderboards.clear();
        Set<OfflineStats> allPlayersCache = new HashSet<>(allPlayers.values());

        for (StatisticType<?> type : Statistics.getPersistentStats()) {
            if (type.getType() == Integer.class) {
                @SuppressWarnings("unchecked")
                StatisticType<Integer> intType = (StatisticType<Integer>) type;

                createLeaderboard(
                    intType.getKey(),
                    allPlayersCache,
                    stats -> stats.getStat(intType),
                    Comparator.<Integer>naturalOrder().reversed(),
                    0
                );
            }
        }

        for (Arena arena : plugin.getArenaRegistry().getArenas()) {
            if (!arena.getOption(ArenaKeys.READY)) {
                continue;
            }

            String arenaId = arena.getId();

            createLeaderboard(
                "arena_score_" + arenaId,
                allPlayersCache,
                stats -> {
                    Map<String, Long> scores = stats.getStat(Statistics.ARENA_BEST_SCORES);
                    return scores != null ? scores.getOrDefault(arenaId, -1L) : -1L;
                },
                Comparator.<Long>naturalOrder().reversed(),
                0L
            );
        }
    }

    private <T> void copyStatistic(User user, OfflineStats stats, StatisticType<T> type) {
        stats.setStat(type, user.getStatistic(type));
    }

    private <T extends Comparable<T>> void createLeaderboard(String id, Set<OfflineStats> allPlayers, Function<OfflineStats, T> valueExtractor, Comparator<T> comparator, T fallbackValue) {
        List<LeaderboardEntry<T>> entries = allPlayers.stream()
            .map(stats -> new LeaderboardEntry<>(stats.getUuid(), stats.getName(), valueExtractor.apply(stats)))
            .filter(entry -> {
                if (entry.value() instanceof Number num) {
                    return num.doubleValue() > 0;
                }

                return true;
            })
            .sorted(Comparator.comparing(LeaderboardEntry<T>::value, comparator)
                .thenComparing(LeaderboardEntry::name, String.CASE_INSENSITIVE_ORDER)
                .thenComparing(LeaderboardEntry::uuid))
            .limit(IntOption.LEADERBOARD_SIZE.value())
            .toList();

        Leaderboard<T> leaderboard = new Leaderboard<>(id, entries, fallbackValue);
        leaderboards.put(id, leaderboard);
    }

    @Nullable
    @SuppressWarnings("unchecked")
    public <T extends Comparable<T>> Leaderboard<T> getLeaderboard(String id) {
        return (Leaderboard<T>) leaderboards.get(id);
    }

    @Nullable
    public <T extends Comparable<T>> Leaderboard<T> getLeaderboard(StatisticType<T> type) {
        return getLeaderboard(type.getKey());
    }
}
