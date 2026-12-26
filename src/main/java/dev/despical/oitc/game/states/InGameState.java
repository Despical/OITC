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
import dev.despical.oitc.stats.RoundStatistics;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Var;

/**
 * @author Despical
 * <p>
 * Created at 29.12.2025
 */
public class InGameState extends GameStateHandler {

    public InGameState(Game game) {
        super(game);
    }

    @Override
    public void firstTick() {
        game.startRound();
        game.getScoreboardManager().updateNameTagsVisibility();
        game.setTimer(Math.max(1, IntOption.GAME_TIME.value()));
        game.broadcastMessage("game-started", Var.of("%target%", arena.getOption(ArenaKeys.WINNING_SCORE)));
        game.getRoundRewards().start();
        plugin.getEventManager().gameStart(game);
    }

    @Override
    public void tick() {
        int timer = Math.max(0, game.getTimer() - 1);
        game.setTimer(timer);
        handleLevelBarTimer(timer);

        if (timer == 0) {
            game.setGameState(GameState.ENDING);
        }
    }

    @Override
    public void join(User user) {
        game.prepareSpectator(user, true);
    }

    @Override
    public void leave(User user) {
        boolean wasSpectator = user.isSpectator();
        if (game.removeRoundParticipant(user)) {
            RoundStatistics.record(arena, user, false);
            game.getRoundRewards().quit(user);
        }

        if (!wasSpectator) {
            game.broadcastMessage("disconnected-from-the-game", Var.ofPlayer(user));
        }

        if (game.getUsers().isEmpty()) {
            game.setGameState(GameState.RESTARTING);
            return;
        }

        if (!wasSpectator) {
            game.finishIfLastPlayer();
        }
    }
}
