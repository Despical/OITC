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

import java.util.*;

/**
 * @author Despical
 * <p>
 * Created at 3.01.2026
 */
public class ScoreRegistry {

    private UUID winner;
    private boolean dirtyCache = true;
    private Optional<RecordScore> highestScore = Optional.empty();
    private Map<UUID, Integer> top3Cache;

    private final Game game;
    private final Map<UUID, Integer> scores;
    private final Map<UUID, String> scorerNames;
    private final Map<UUID, Integer> deaths = new HashMap<>();
    private final Map<UUID, Integer> scoringOrder = new HashMap<>();
    private int sequence;

    public ScoreRegistry(Game game) {
        this.game = game;
        this.scores = new HashMap<>();
        this.scorerNames = new HashMap<>();
        this.top3Cache = new LinkedHashMap<>();
    }

    public void resetScores() {
        scores.clear();
        deaths.clear();
        scoringOrder.clear();
        sequence = 0;
        scorerNames.clear();
        top3Cache.clear();
        winner = null;

        game.getUsers().forEach(user -> {
            scores.put(user.getUUID(), 0);
            scorerNames.put(user.getUUID(), user.getName());
        });

        refreshTop3Cache();
    }

    public void calculateWinner() {
        this.winner = scores.entrySet().stream()
            .filter(entry -> entry.getValue() > 0)
            .min(scoreOrder())
            .map(Map.Entry::getKey)
            .orElse(null);
        this.dirtyCache = true;
    }

    public void setWinner(User winner) {
        this.winner = winner == null ? null : winner.getUUID();
        this.dirtyCache = true;
    }

    public User getWinner() {
        return game.getUsers().stream()
            .filter(user -> user.getUUID().equals(winner))
            .findFirst()
            .orElse(null);
    }

    public void addScore(UUID uuid, int score) {
        if (Objects.equals(scores.get(uuid), score)) return;

        this.scores.put(uuid, score);
        scoringOrder.put(uuid, ++sequence);
        this.dirtyCache = true;
    }

    public void addScore(User user, int score) {
        this.scorerNames.put(user.getUUID(), user.getName());
        addScore(user.getUUID(), score);
    }

    public void removePlayer(UUID uuid) {
        scores.remove(uuid);
        dirtyCache = true;
    }

    public void recordDeath(UUID uuid) {
        deaths.merge(uuid, 1, Integer::sum);
        dirtyCache = true;
    }

    private void refreshTop3Cache() {
        List<Map.Entry<UUID, Integer>> topEntries = scores.entrySet().stream()
            .filter(entry -> !entry.getKey().equals(winner))
            .sorted(scoreOrder())
            .limit(3)
            .toList();

        LinkedHashMap<UUID, Integer> refreshedCache = new LinkedHashMap<>(topEntries.size());
        if (winner != null && scores.containsKey(winner)) {
            refreshedCache.put(winner, scores.get(winner));
        }

        for (Map.Entry<UUID, Integer> entry : topEntries) {
            if (refreshedCache.size() >= 3) {
                break;
            }

            refreshedCache.put(entry.getKey(), entry.getValue());
        }

        highestScore = scores.entrySet().stream()
            .filter(entry -> entry.getValue() > 0)
            .min(scoreOrder())
            .map(entry -> new RecordScore(entry.getKey(), scorerNames.getOrDefault(entry.getKey(), "None"), entry.getValue()));
        top3Cache = refreshedCache;
        dirtyCache = false;
    }

    // Break ties by fewer deaths, then by who reached the score first.
    private Comparator<Map.Entry<UUID, Integer>> scoreOrder() {
        return Map.Entry.<UUID, Integer>comparingByValue().reversed()
            .thenComparingInt(entry -> deaths.getOrDefault(entry.getKey(), 0))
            .thenComparingInt(entry -> scoringOrder.getOrDefault(entry.getKey(), 0))
            .thenComparing(Map.Entry.comparingByKey());
    }

    public int getScore(UUID uuid) {
        return scores.getOrDefault(uuid, 0);
    }

    public Map<UUID, Integer> getTop3() {
        if (dirtyCache) {
            refreshTop3Cache();
        }

        return Collections.unmodifiableMap(top3Cache);
    }

    public boolean isInTop3(UUID uuid) {
        if (dirtyCache) {
            refreshTop3Cache();
        }

        return top3Cache.containsKey(uuid);
    }

    public Optional<RecordScore> getHighestScore() {
        if (dirtyCache) {
            refreshTop3Cache();
        }

        return highestScore;
    }

    public record RecordScore(UUID uuid, String playerName, int score) {
    }
}
