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

package dev.despical.oitc.scoreboard.formatter;

import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.Utils;
import dev.despical.oitc.utils.Var;
import lombok.Getter;

/**
 * @author Despical
 * <p>
 * Created at 17.06.2026
 */
public enum StateFormatter {

    WAITING(GameState.WAITING,
        (_, game, line) -> {
            Arena arena = game.getArena();

            int minAmount = arena.getOption(ArenaKeys.MIN_PLAYERS);
            int playerAmount = game.getPlayers().size();
            int playersNeeded = Math.max(0, minAmount - playerAmount);

            Var[] vars = {
                Var.of("%players_needed%", playersNeeded),
                Var.of("%s%", playersNeeded <= 1 ? "" : "s"),
            };

            return Utils.format(line, vars);
        }
    ),

    STARTING(GameState.STARTING, WAITING::apply),

    IN_GAME(GameState.IN_GAME,
        (user, game, line) -> {
            var leader = game.getScores().getHighestScore();
            Var[] vars = {
                Var.of("%kills%", user.getStatistic(Statistics.LOCAL_KILLS)),
                Var.of("%deaths%", user.getStatistic(Statistics.LOCAL_DEATHS)),
                Var.of("%streak%", user.getStatistic(Statistics.LOCAL_KILL_STREAK)),
                Var.of("%target%", game.getArena().getOption(ArenaKeys.WINNING_SCORE)),
                Var.of("%leader%", leader.map(score -> score.playerName()).orElse("-")),
                Var.of("%leader_score%", leader.map(score -> score.score()).orElse(0)),
                Var.of("%players_left%", game.getPlayersLeft().size()),
            };

            return Utils.format(line, vars);
        }
    ),

    ENDING(GameState.ENDING, IN_GAME::apply)
    ;

    @Getter
    private final GameState state;
    private final LineFormatter formatter;

    StateFormatter(GameState state, LineFormatter formatter) {
        this.state = state;
        this.formatter = formatter;
    }

    public String apply(User user, Game game, String line) {
        return formatter.format(user, game, line);
    }
}
