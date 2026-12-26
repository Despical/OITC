/*
 * One in the Chamber - A one-shot archery minigame for Minecraft.
 * Copyright (C) 2026  Berke AkÃ§en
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

package dev.despical.oitc.papi;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.ArenaRegistry;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameManager;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.leaderboard.Leaderboard;
import dev.despical.oitc.leaderboard.LeaderboardEntry;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Utils;
import me.clip.placeholderapi.expansion.PlaceholderExpansion;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Locale;
import java.util.Map;

/**
 * PlaceholderAPI expansion for One in the Chamber placeholders.
 *
 * @author Despical
 * <p>
 * Created at 28.01.2026
 */
public class PlaceholderManager extends PlaceholderExpansion {

    private static final String NO_ARENA = "none";
    private static final String NO_DATA = "-";

    private final OITC plugin;
    private final ArenaRegistry arenaRegistry;
    private final GameManager gameManager;

    public PlaceholderManager(OITC plugin) {
        this.plugin = plugin;
        this.arenaRegistry = plugin.getArenaRegistry();
        this.gameManager = plugin.getGameManager();
    }

    @NotNull
    @Override
    public String getIdentifier() {
        return "oitc";
    }

    @NotNull
    @Override
    public String getAuthor() {
        return "Despical";
    }

    @NotNull
    @Override
    public String getVersion() {
        return plugin.getPluginMeta().getVersion();
    }

    @Override
    public boolean persist() {
        return true;
    }

    @Nullable
    @Override
    public String onPlaceholderRequest(Player player, @NotNull String id) {
        String normalized = id.toLowerCase(Locale.ENGLISH);

        switch (normalized) {
            case "arenas_total" -> {
                return Integer.toString(arenaRegistry.getArenas().size());
            }
            case "arenas_ready" -> {
                return Long.toString(arenaRegistry.getArenas().stream()
                    .filter(arena -> arena.getOption(ArenaKeys.READY))
                    .count());
            }
            case "active_games" -> {
                return Long.toString(gameManager.getGames().stream()
                    .filter(game -> game.isState(GameState.IN_GAME)).count());
            }
            case "active_players", "online_players" -> {
                return Integer.toString(gameManager.getGames().stream()
                    .mapToInt(game -> game.getUsers().size())
                    .sum());
            }
        }

        if (normalized.startsWith("arena:")) {
            return handleArenaPlaceholder(id);
        }

        if (normalized.startsWith("leaderboard:")) {
            return handleLeaderboardPlaceholder(id);
        }

        if (id.indexOf(':') > 0 && arenaRegistry.isArenaExists(id.split(":")[0])) {
            return handleArenaPlaceholder("arena:" + id);
        }

        if (player == null) {
            return "";
        }

        User user = plugin.getUserManager().getUser(player);
        if (user == null) {
            return "";
        }

        if (normalized.startsWith("arena_best:")) {
            return handleArenaBestPlaceholder(user, id, false);
        }

        if (normalized.startsWith("arena_best_raw:")) {
            return handleArenaBestPlaceholder(user, id, true);
        }

        if (normalized.startsWith("stat:")) {
            return handleStatPlaceholder(user, id);
        }

        return switch (normalized) {
            case "name" -> user.getName();
            case "uuid" -> user.getUUID().toString();
            case "is_playing" -> Boolean.toString(user.isInArena());
            case "is_spectator" -> Boolean.toString(user.isSpectator());
            case "current_arena" -> getCurrentArenaId(user);
            case "current_arena_players" -> Integer.toString(getCurrentArenaPlayers(user));
            case "current_arena_players_left" -> Integer.toString(getCurrentArenaPlayersLeft(user));
            case "current_arena_max_players" -> Integer.toString(getCurrentArenaMaxPlayers(user));
            case "current_arena_state" -> getCurrentArenaState(user);
            case "current_arena_record_holder" -> getCurrentArenaRecordHolder(user);
            case "current_arena_record_score" -> formatCurrentArenaRecordScore(user);
            case "current_arena_record_score_raw" -> Long.toString(getCurrentArenaRecordScore(user));
            case "current_arena_best" -> formatCurrentArenaBest(user);
            case "current_arena_best_raw" -> Long.toString(getCurrentArenaBestRaw(user));
            case "current_kills", "local_kills" -> Integer.toString(user.getStatistic(Statistics.LOCAL_KILLS));
            case "current_deaths", "local_deaths" -> Integer.toString(user.getStatistic(Statistics.LOCAL_DEATHS));
            case "kill_streak", "local_kill_streak" -> Integer.toString(user.getStatistic(Statistics.LOCAL_KILL_STREAK));
            case "target" -> user.isInArena() ? Integer.toString(user.getArena().getOption(ArenaKeys.WINNING_SCORE)) : NO_DATA;
            case "kills" -> Integer.toString(user.getStatistic(Statistics.KILLS));
            case "deaths" -> Integer.toString(user.getStatistic(Statistics.DEATHS));
            case "arrow_kills" -> Integer.toString(user.getStatistic(Statistics.ARROW_KILLS));
            case "shots" -> Integer.toString(user.getStatistic(Statistics.SHOTS));
            case "best_kill_streak" -> Integer.toString(user.getStatistic(Statistics.BEST_KILL_STREAK));
            case "games_played", "gamesplayed" -> Integer.toString(user.getStatistic(Statistics.GAMES_PLAYED));
            case "wins" -> Integer.toString(user.getStatistic(Statistics.WIN));
            case "loses", "losses" -> Integer.toString(user.getStatistic(Statistics.LOSE));
            case "win_streak" -> Integer.toString(user.getStatistic(Statistics.WIN_STREAK));
            case "longest_win_streak" -> Integer.toString(user.getStatistic(Statistics.LONGEST_WIN_STREAK));
            case "highest_score", "highestscore" -> formatScore(user.getStatistic(Statistics.HIGHEST_SCORE));
            case "highest_score_raw" -> Integer.toString(user.getStatistic(Statistics.HIGHEST_SCORE));
            case "win_rate" -> formatPercentage(user.getStatistic(Statistics.WIN), user.getStatistic(Statistics.GAMES_PLAYED));
            case "spectator_speed" -> Integer.toString(user.getStatistic(Statistics.SPECTATOR_SPEED));
            case "spectator_night_vision_level" -> Integer.toString(user.getStatistic(Statistics.SPECTATOR_NIGHT_VISION_LEVEL));
            case "spectator_show_others" -> Boolean.toString(user.getStatistic(Statistics.SPECTATOR_SHOW_OTHERS) == 1);
            default -> "";
        };
    }

    // %oitc_arena:<arena>:players%
    private String handleArenaPlaceholder(String id) {
        String[] data = id.split(":");
        if (data.length < 3) {
            return "";
        }

        Arena arena = arenaRegistry.getArena(data[1]);
        if (arena == null) {
            return "";
        }

        String key = data[2].toLowerCase(Locale.ENGLISH);
        Game game = arena.getGame();

        return switch (key) {
            case "id" -> arena.getId();
            case "target" -> Integer.toString(arena.getOption(ArenaKeys.WINNING_SCORE));
            case "timer" -> Integer.toString(game == null ? 0 : game.getTimer());
            case "timer_pretty" -> Utils.formatTime(game == null ? 0 : game.getTimer());
            case "state_pretty" -> game == null ? "Inactive" : game.getState().getPath().replace('-', ' ');
            case "players" -> Integer.toString(game != null ? game.getUsers().size() : 0);
            case "players_left" -> Integer.toString(game != null ? game.getPlayersLeft().size() : 0);
            case "min_players" -> Integer.toString(arena.getOption(ArenaKeys.MIN_PLAYERS));
            case "max_players" -> Integer.toString(arena.getOption(ArenaKeys.MAX_PLAYERS));
            case "ready" -> Boolean.toString(arena.getOption(ArenaKeys.READY));
            case "map", "map_name" -> arena.getOption(ArenaKeys.MAP_NAME);
            case "map_author" -> arena.getOption(ArenaKeys.MAP_AUTHOR);
            case "map_difficulty" -> arena.getOption(ArenaKeys.MAP_DIFFICULTY);
            case "state" -> game != null ? game.getState().getPath() : "inactive";
            case "record_holder" -> arena.getRecordHolderName();
            case "record_score" -> formatScore(arena.getRecordScore());
            case "record_score_raw" -> Long.toString(arena.getRecordScore());
            case "scoreboard_enabled" -> Boolean.toString(arena.getOption(ArenaKeys.ARENA_SCOREBOARD_ENABLED));
            case "bossbar_enabled" -> Boolean.toString(arena.getOption(ArenaKeys.ARENA_BOSSBAR_ENABLED));
            case "potion_effects_count" -> Integer.toString(arena.getOption(ArenaKeys.ARENA_POTION_EFFECTS).size());
            case "has_potion_effects" -> Boolean.toString(!arena.getOption(ArenaKeys.ARENA_POTION_EFFECTS).isEmpty());
            default -> "";
        };
    }

    // %oitc_leaderboard:<stat>:<position>:name%
    // %oitc_leaderboard:wins:1:name%
    // %oitc_leaderboard:arena_score_arena1:1:formatted_value%
    private String handleLeaderboardPlaceholder(String id) {
        String[] data = id.split(":");
        if (data.length < 4) {
            return "";
        }

        int position;
        try {
            position = Integer.parseInt(data[2]);
        } catch (NumberFormatException _) {
            return "";
        }

        String statName = data[1];
        Leaderboard<?> leaderboard = plugin.getLeaderboardManager().getLeaderboard(statName);
        if (leaderboard == null) {
            return "";
        }

        LeaderboardEntry<?> entry = leaderboard.getEntryAtPosition(position);
        String key = data[3].toLowerCase(Locale.ENGLISH);

        return switch (key) {
            case "name" -> entry.name();
            case "uuid" -> entry.uuid().toString();
            case "value" -> String.valueOf(entry.value());
            case "formatted_value" -> formatLeaderboardValue(statName, entry.value());
            default -> "";
        };
    }

    private String handleArenaBestPlaceholder(User user, String id, boolean raw) {
        String[] data = id.split(":");
        if (data.length < 2) {
            return "";
        }

        long bestScore = getArenaBestScore(user, data[1]);
        return raw ? Long.toString(bestScore) : formatScore(bestScore);
    }

    private String handleStatPlaceholder(User user, String id) {
        String[] data = id.split(":");
        if (data.length < 2) {
            return "";
        }

        return switch (data[1].toLowerCase(Locale.ENGLISH)) {
            case "kills" -> Integer.toString(user.getStatistic(Statistics.KILLS));
            case "deaths" -> Integer.toString(user.getStatistic(Statistics.DEATHS));
            case "arrow_kills" -> Integer.toString(user.getStatistic(Statistics.ARROW_KILLS));
            case "shots" -> Integer.toString(user.getStatistic(Statistics.SHOTS));
            case "best_kill_streak" -> Integer.toString(user.getStatistic(Statistics.BEST_KILL_STREAK));
            case "games_played", "gamesplayed" -> Integer.toString(user.getStatistic(Statistics.GAMES_PLAYED));
            case "wins" -> Integer.toString(user.getStatistic(Statistics.WIN));
            case "loses", "losses" -> Integer.toString(user.getStatistic(Statistics.LOSE));
            case "win_streak" -> Integer.toString(user.getStatistic(Statistics.WIN_STREAK));
            case "longest_win_streak" -> Integer.toString(user.getStatistic(Statistics.LONGEST_WIN_STREAK));
            case "highest_score", "highestscore" -> Integer.toString(user.getStatistic(Statistics.HIGHEST_SCORE));
            case "spectator_speed" -> Integer.toString(user.getStatistic(Statistics.SPECTATOR_SPEED));
            case "spectator_night_vision_level" -> Integer.toString(user.getStatistic(Statistics.SPECTATOR_NIGHT_VISION_LEVEL));
            case "spectator_show_others" -> Integer.toString(user.getStatistic(Statistics.SPECTATOR_SHOW_OTHERS));
            default -> "";
        };
    }

    private String getCurrentArenaId(User user) {
        Arena arena = user.getArena();
        return arena != null ? arena.getId() : NO_ARENA;
    }

    private int getCurrentArenaPlayers(User user) {
        Arena arena = user.getArena();
        return arena != null && arena.getGame() != null ? arena.getGame().getUsers().size() : 0;
    }

    private int getCurrentArenaPlayersLeft(User user) {
        Arena arena = user.getArena();
        return arena != null && arena.getGame() != null ? arena.getGame().getPlayersLeft().size() : 0;
    }

    private int getCurrentArenaMaxPlayers(User user) {
        Arena arena = user.getArena();
        return arena != null ? arena.getOption(ArenaKeys.MAX_PLAYERS) : 0;
    }

    private String getCurrentArenaState(User user) {
        Arena arena = user.getArena();
        return arena != null && arena.getGame() != null ? arena.getGame().getState().getPath() : "inactive";
    }

    private String getCurrentArenaRecordHolder(User user) {
        Arena arena = user.getArena();
        return arena != null ? arena.getRecordHolderName() : NO_ARENA;
    }

    private String formatCurrentArenaRecordScore(User user) {
        return formatScore(getCurrentArenaRecordScore(user));
    }

    private long getCurrentArenaRecordScore(User user) {
        Arena arena = user.getArena();
        return arena != null ? arena.getRecordScore() : -1L;
    }

    private String formatCurrentArenaBest(User user) {
        return formatScore(getCurrentArenaBestRaw(user));
    }

    private long getCurrentArenaBestRaw(User user) {
        Arena arena = user.getArena();
        return arena != null ? getArenaBestScore(user, arena.getId()) : -1L;
    }

    private long getArenaBestScore(User user, String arenaId) {
        Map<String, Long> arenaBestScores = user.getStatistic(Statistics.ARENA_BEST_SCORES);
        return arenaBestScores.getOrDefault(arenaId, -1L);
    }

    private String formatLeaderboardValue(String statName, Object value) {
        if ((statName.equals("highest_score") || statName.startsWith("arena_score_")) && value instanceof Number number) {
            return formatScore(number.longValue());
        }

        return String.valueOf(value);
    }

    private String formatPercentage(int numerator, int denominator) {
        if (denominator <= 0) {
            return "0.00";
        }

        return String.format(Locale.US, "%.2f", (numerator * 100.0D) / denominator);
    }

    private String formatScore(long score) {
        return score >= 0 ? Long.toString(score) : NO_DATA;
    }
}
