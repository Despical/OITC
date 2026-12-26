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

import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.user.User;

/**
 * @author Despical
 * <p>
 * Created at 23.01.2026
 */
public class RestartingState extends GameStateHandler {

    public RestartingState(Game game) {
        super(game);
    }

    @Override
    public void firstTick() {
        EndingState ending = game.getHandler(GameState.ENDING);
        ending.clearQueue();
        game.getRoundRewards().clear();
        game.getCombat().clear();
        game.getUsers().clear();
        game.clearPlayerMetadata();
        game.setGameState(GameState.WAITING);
    }

    @Override
    public void tick() {
    }

    @Override
    public void join(User user) {
        user.sendMessage("cannot-join-now");
    }

    @Override
    public void leave(User user) {
    }
}
