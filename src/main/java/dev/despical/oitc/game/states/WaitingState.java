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

package dev.despical.oitc.game.states;

import dev.despical.fileitems.SpecialItem;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Utils;
import dev.despical.oitc.utils.Var;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * @author Despical
 * <p>
 * Created at 12.12.2025
 */
public class WaitingState extends GameStateHandler {

    private int oldTimer;

    public WaitingState(Game game) {
        super(game);
    }

    @Override
    public void tick() {
        List<User> players = game.getUsers();
        if (players.isEmpty()) {
            return;
        }

        int timer = game.getTimer();

        if (timer > 0) {
            game.setTimer(--timer);
            handleLevelBarTimer(timer);

            if (timer % 60 == 0) {
                broadcastWaitingMessageIfNeeded();
            }

            return;
        }

        game.setTimer(IntOption.LOBBY_WAITING_TIME.value());
    }

    @Override
    public void firstTick() {
        if (oldTimer != 0) {
            game.setTimer(oldTimer);

            oldTimer = 0;
            return;
        }

        game.setTimer(IntOption.LOBBY_WAITING_TIME.value());
    }

    @Override
    public void join(User user) {
        handlePlayerJoin(user);
        handleTimerOnPlayerJoin();
    }

    public void handlePlayerJoin(User user) {
        Player player = user.getPlayer();
        player.teleport(getLocation(ArenaKeys.LOBBY_LOCATION));

        visibilityManager.hidePlayerToOutsideGame(player);
        visibilityManager.showPlayerToInGamePlayers(player);

        game.getScoreboardManager().createScoreboard(player);
        game.getBossBarManager().addPlayer(player);

        int playerAmount = game.getUsers().size();
        int maxPlayerAmount = arena.getOption(ArenaKeys.MAX_PLAYERS);
        Var[] vars = {
            Var.of("%player%", player.getDisplayName()),
            Var.of("%players%", playerAmount),
            Var.of("%max_players%", maxPlayerAmount)
        };

        game.broadcastMessage("player-joined", vars);
        chatManager.sendCenteredMessage(player, "game-explanation",
            Var.of("%target%", arena.getOption(ArenaKeys.WINNING_SCORE)),
            Var.of("%map_name%", arena.getOption(ArenaKeys.MAP_NAME)),
            Var.of("%map_author%", arena.getOption(ArenaKeys.MAP_AUTHOR)),
            Var.of("%map_difficulty%", arena.getOption(ArenaKeys.MAP_DIFFICULTY))
        );

        handleInventory(player);
        resetPlayerAttributes(player);
    }

    private void handleTimerOnPlayerJoin() {
        int playerAmount = game.getUsers().size();
        int minPlayerAmount = arena.getOption(ArenaKeys.MIN_PLAYERS);
        int preGameWaitingTime = IntOption.PRE_GAME_WAITING_TIME.value();

        if (playerAmount == minPlayerAmount) {
            if (game.getTimer() > preGameWaitingTime) {
                oldTimer = game.getTimer();
            }

            game.setGameState(GameState.STARTING);

            int maxPlayerAmount = arena.getOption(ArenaKeys.MAX_PLAYERS);
            int fullGameStartingTime = IntOption.FULL_GAME_STARTING_TIME.value();

            if (playerAmount >= maxPlayerAmount) {
                StartingState startingState = game.getHandler(GameState.STARTING);
                startingState.shortenTimer(fullGameStartingTime);
            }
        }
    }

    @Override
    public void leave(User user) {
        game.broadcastMessage("player-left", Var.ofPlayer(user));

        handleTimerOnLeave();
    }

    private void handleTimerOnLeave() {
        int playerAmount = game.getUsers().size();
        int minPlayerAmount = arena.getOption(ArenaKeys.MIN_PLAYERS);
        int preGameWaitingTime = IntOption.PRE_GAME_WAITING_TIME.value();

        if (playerAmount < minPlayerAmount && game.getTimer() <= preGameWaitingTime) {
            game.setTimer(oldTimer);
        }
    }

    @Override
    public void resetPlayerAttributes(Player player) {
        Utils.resetPlayerAttributes(player);

        player.setLevel(BooleanOption.LEVEL_BAR_TIMER.value() ? game.getTimer() : 0);
        player.setInvulnerable(false);
        player.clearTitle();
        player.sendActionBar(Component.empty());
    }

    private void handleInventory(Player player) {
        clearInventory(player);
        giveLobbyItems(player);
    }

    private void giveLobbyItems(Player player) {
        SpecialItem leaveItem = itemManager.getItem("leave-item");
        if (leaveItem != null) {
            leaveItem.giveTo(player, "slot");
        }
    }

    private void broadcastWaitingMessageIfNeeded() {
        int playerAmount = game.getUsers().size();
        int minAmount = arena.getOption(ArenaKeys.MIN_PLAYERS);
        int playersNeeded = Math.max(0, minAmount - playerAmount);

        if (playersNeeded == 0) {
            return;
        }

        boolean singular = playersNeeded == 1;
        game.broadcastMessage("waiting-for-players",
            Var.of("%s%", singular ? "" : "s"),
            Var.of("%to_be_form%", singular ? "is" : "are"),
            Var.of("%players_needed%", playersNeeded)
        );
    }
}
