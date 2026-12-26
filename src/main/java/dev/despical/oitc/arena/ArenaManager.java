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
import dev.despical.oitc.api.event.player.PlayerJoinAttemptEvent;
import dev.despical.oitc.api.event.player.PlayerLeaveGameEvent.LeaveReason;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameManager;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.game.StopReason;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.ShutdownDetector;
import lombok.RequiredArgsConstructor;

import java.util.Comparator;
import java.util.Objects;
import java.util.Optional;

/**
 * @author Despical
 * <p>
 * Created at 4.02.2023
 */
@RequiredArgsConstructor
public class ArenaManager {

    private final OITC plugin;

    /**
     * Fills an open lobby before sending players to an empty arena.
     * Live rounds are only offered to spectators who explicitly choose them.
     */
    public Optional<Arena> findLobby(Arena excluded) {
        return plugin.getArenaRegistry().getArenas().stream()
            .filter(arena -> arena != excluded && arena.getOption(ArenaKeys.READY))
            .filter(arena -> arena.isState(GameState.WAITING, GameState.STARTING))
            .filter(arena -> !arena.getGame().isPlayerLimitReached())
            .sorted(Comparator.<Arena>comparingInt(arena -> arena.getGame().getUsers().size())
                .reversed().thenComparing(Arena::getId))
            .findFirst();
    }

    public void joinAttempt(User user, Arena arena) {
        if (!user.isStatisticsLoaded()) {
            user.sendMessage("statistics-loading");
            return;
        }

        Game game = arena.getGame();

        if (game == null) {
            user.sendMessage("arena-not-available");
            return;
        }

        if (user.isInArena()) {
            user.sendMessage("already-playing");
            return;
        }

        boolean spectatorJoin = game.isState(GameState.IN_GAME);

        if (!spectatorJoin && !game.isState(GameState.WAITING, GameState.STARTING)) {
            user.sendMessage("cannot-join-now");
            return;
        }

        if (!spectatorJoin && game.isPlayerLimitReached()) {
            user.sendMessage("arena-full");
            return;
        }

        if (spectatorJoin && !arena.getOption(ArenaKeys.ARENA_SPECTATOR_JOIN_ENABLED)) {
            user.sendMessage("spectator-joining-disabled");
            return;
        }

        PlayerJoinAttemptEvent event = plugin.getEventManager().playerJoinAttempt(user.getPlayer(), game, spectatorJoin);
        if (event.isCancelled()) return;

        if (spectatorJoin) {
            game.joinAsSpectator(user);
            return;
        }

        game.joinAsPlayer(user);
    }

    public void leaveAttempt(User user, LeaveReason reason) {
        Arena arena = user.getArena();

        if (arena == null) {
            user.sendMessage("not-playing");
            return;
        }

        Game game = arena.getGame();
        plugin.getEventManager().playerLeave(user.getPlayer(), game, reason);

        game.leaveUser(user);
    }

    public void quitPlayer(User user, Arena arena) {
        if (arena == null) {
            return;
        }

        Game game = arena.getGame();
        plugin.getEventManager().playerLeave(user.getPlayer(), game, LeaveReason.DISCONNECT);

        game.leaveUser(user);
    }

    public void handleDisable() {
        GameManager gameManager = plugin.getGameManager();
        StopReason reason = resolveStopReason();

        plugin.getArenaRegistry().getArenas().stream()
            .map(Arena::getGame)
            .filter(Objects::nonNull)
            .forEach(game -> gameManager.stopGame(game, reason));
    }

    private StopReason resolveStopReason() {
        return ShutdownDetector.isShutdown()
            ? StopReason.SERVER_SHUTDOWN
            : StopReason.SERVER_RELOAD;
    }
}
