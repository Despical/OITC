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

package dev.despical.oitc.arena;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.arena.options.ArenaOption;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.user.User;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Collectors;

/**
 * @author Despical
 * <p>
 * Created at 18.06.2026
 */
@Getter
@RequiredArgsConstructor
public class Arena {

    private static final OITC plugin = OITC.getInstance();

    private Game game;

    private final String id;
    private final Map<ArenaOption<?>, Object> options;

    Arena(String id) {
        this.id = id;
        this.options = new HashMap<>();
        this.registerDefaultOptions();
    }

    public boolean isGameNonnull() {
        return game != null;
    }

    public boolean isState(GameState gameState, GameState... states) {
        return game != null && game.isState(gameState, states);
    }

    public void start() {
        if (game != null) return;

        int period = Math.clamp(plugin.getOptions().get(IntOption.ARENA_TICK_PERIOD), 1, 20);

        game = new Game(this, period);
        game.setGameState(GameState.WAITING);
        game.runTaskTimer(plugin, 0, period);
    }

    public <T> T getOption(ArenaOption<T> option) {
        Object value = options.computeIfAbsent(option, _ -> option.getDefaultValue());
        return option.getType().cast(value);
    }

    public void setOption(ArenaOption<?> option, Object value) {
        options.put(option, value);
    }

    public boolean isOptionPresent(ArenaOption<?> option) {
        return options.containsKey(option);
    }

    public String getRecordHolderName() {
        return getOption(ArenaKeys.RECORD_HOLDER_NAME);
    }

    public void setRecordHolderName(String recordHolderName) {
        setOption(ArenaKeys.RECORD_HOLDER_NAME, recordHolderName);
    }

    public long getRecordScore() {
        return getOption(ArenaKeys.RECORD_SCORE);
    }

    public void setRecordScore(long recordScore) {
        setOption(ArenaKeys.RECORD_SCORE, recordScore);
    }

    public Set<User> getPlayers() {
        if (game == null) {
            return Set.of();
        }

        return game.getUsers().stream()
            .filter(user -> {
                Player player = user.getPlayer();
                return player != null && player.isOnline();
            })
            .collect(Collectors.toSet());
    }

    public Set<User> getPlayersLeft() {
        return getPlayers().stream().filter(Predicate.not(User::isSpectator)).collect(Collectors.toSet());
    }

    public boolean isInArena(User user) {
        return game != null && game.isPlaying(user);
    }

    /**
     * Checks the same requirements on startup and in the setup menu.
     *
     * @return the first setting to fix, or null when the arena is playable
     */
    public String missingSetting() {
        if (!available(getOption(ArenaKeys.LOBBY_LOCATION))) {
            return "Lobby Location";
        }

        if (!available(getOption(ArenaKeys.END_LOCATION))) {
            return "End Location";
        }

        var spawns = getOption(ArenaKeys.SPAWNS);
        if (spawns.size() < 2 || spawns.stream().anyMatch(spawn -> !available(spawn)
            || spawn.getWorld() != spawns.getFirst().getWorld())
            || spawns.stream().map(Location::toBlockKey).distinct().count() != spawns.size()) {
            return "Two distinct spawns in the same world";
        }

        if (getOption(ArenaKeys.MIN_PLAYERS) < 2 || getOption(ArenaKeys.MIN_PLAYERS) > getOption(ArenaKeys.MAX_PLAYERS)) {
            return "Player Amounts";
        }

        return getOption(ArenaKeys.WINNING_SCORE) > 0 ? null : "Winning Score";
    }

    private boolean available(Location location) {
        return location != null && location.isWorldLoaded();
    }

    private void registerDefaultOptions() {
        for (ArenaOption<?> setting : ArenaKeys.getAllKeys()) {
            Object value = setting.getDefaultValue();
            options.put(setting, value instanceof List<?> list ? new ArrayList<>(list) : value);
        }
    }

    @Override
    public String toString() {
        return "Arena[id=%s, game=%s]".formatted(id, String.valueOf(game));
    }
}
