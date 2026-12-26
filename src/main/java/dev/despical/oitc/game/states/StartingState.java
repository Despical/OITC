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

import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Var;

/**
 * @author Despical
 * <p>
 * Created at 27.12.2025
 */
public class StartingState extends GameStateHandler {

    public StartingState(Game game) {
        super(game);
    }

    @Override
    public void tick() {
        int timer = game.getTimer();

        if (timer > 0) {
            game.setTimer(--timer);
            handleLevelBarTimer(timer);
        }

        if (timer == 0) {
            game.setGameState(GameState.IN_GAME);
        }
    }

    @Override
    public void firstTick() {
        shortenTimer(IntOption.PRE_GAME_WAITING_TIME.value());
    }

    public void shortenTimer(int startingTime) {
        if (game.getTimer() > startingTime) {
            game.setTimer(startingTime);
        }

        if (game.getTimer() == 0) {
            game.tickImmediately();
        }
    }

    @Override
    public void join(User user) {
        user.sendMessage("game-starting-in", Var.of("%timer%", game.getTimer()));

        WaitingState waitingState = game.getHandler(GameState.WAITING);
        waitingState.handlePlayerJoin(user);

        int playerAmount = game.getPlayers().size();
        int maxPlayerAmount = arena.getOption(ArenaKeys.MAX_PLAYERS);
        int fullGameStartingTime = IntOption.FULL_GAME_STARTING_TIME.value();

        if (playerAmount >= maxPlayerAmount) {
            shortenTimer(fullGameStartingTime);
        }

        int startingTime = IntOption.GAME_STARTING_TIME.value();

        if (playerAmount >= (int) (maxPlayerAmount * 0.8)) {
            shortenTimer(startingTime);
        }
    }

    @Override
    public void leave(User user) {
        int playerAmount = game.getPlayers().size();
        int minPlayerAmount = arena.getOption(ArenaKeys.MIN_PLAYERS);

        if (playerAmount < minPlayerAmount) {
            game.setGameState(GameState.WAITING);
            game.broadcastMessage("no-enough-players");
        }

        game.broadcastMessage("player-left", Var.ofPlayer(user));
    }
}
