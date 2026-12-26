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
import dev.despical.oitc.game.scores.ScoreRegistry;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.stats.RoundStatistics;
import dev.despical.oitc.user.User;
import org.bukkit.Location;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * @author Despical
 * <p>
 * Created at 29.12.2025
 */
public class EndingState extends GameStateHandler {

    private final Set<User> rematch = new LinkedHashSet<>();

    public EndingState(Game game) {
        super(game);
    }

    @Override
    public void firstTick() {
        rematch.clear();
        game.setTimer(IntOption.ENDING_TIME);

        var scores = game.getScores();
        if (scores.getWinner() == null) {
            scores.calculateWinner();
        }

        game.getPlacementMessenger().sendSummaryMessages();

        Location startLocation = getLocation(ArenaKeys.LOBBY_LOCATION);
        SpecialItem leaveItem = itemManager.getItem("leave-item");

        game.getPlayers().forEach(player -> {
            player.clearActiveItem();
            player.getInventory().clear();
            player.setFireTicks(0);
            player.setFallDistance(0F);
            player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));

            var playAgain = itemManager.getItem("play-again");
            if (playAgain != null) playAgain.giveTo(player, "slot");

            if (leaveItem != null) {
                leaveItem.giveTo(player, "slot");
            }

            player.teleport(startLocation);
        });

        this.applyStatistics();
        this.updateArenaRecord();

        game.getRoundRewards().finish();

        plugin.getLeaderboardManager().refreshAllLeaderboards(game.getUsers());
        plugin.getEventManager().gameEnd(game);
    }

    @Override
    public void tick() {
        int timer = game.getTimer();

        if (timer > 0) {
            game.setTimer(--timer);
            return;
        }

        List<User> queued = List.copyOf(rematch);
        List.copyOf(game.getUsers()).forEach(game::leaveUser);
        game.setGameState(GameState.RESTARTING);

        for (User user : queued) {
            user.ifPlayerPresent(_ -> plugin.getArenaManager().joinAttempt(user, arena));
        }
    }

    @Override
    public void join(User user) {
        user.sendMessage("cannot-join-now");
    }

    @Override
    public void leave(User user) {
        rematch.remove(user);
    }

    /**
     * Reserves a place for the next round when this is the only available arena.
     * A second click cancels the request. Joining still goes through the usual checks.
     *
     * @param user the player who clicked Play Again
     */
    public void toggleRematch(User user) {
        if (rematch.remove(user)) {
            user.sendMessage("play-again.cancelled");
        } else if (rematch.size() >= arena.getOption(ArenaKeys.MAX_PLAYERS)) {
            user.sendMessage("arena-full");
        } else {
            user.cancelLeave();
            rematch.add(user);
            user.sendMessage("play-again.queued");
        }
    }

    public boolean isQueued(User user) {
        return rematch.contains(user);
    }

    public void clearQueue() {
        rematch.clear();
    }

    private void applyStatistics() {
        ScoreRegistry scores = game.getScores();
        User winner = scores.getWinner();

        for (User user : game.getUsers()) {
            if (!game.isRoundParticipant(user)) {
                continue;
            }

            if (winner == null) {
                user.addStat(Statistics.GAMES_PLAYED);
            } else {
                RoundStatistics.record(arena, user, user.equals(winner));
            }

            plugin.getDatabase().saveData(user);
        }
    }

    private void updateArenaRecord() {
        var highestScore = game.getScores().getHighestScore().orElse(null);

        if (highestScore == null || highestScore.score() <= arena.getRecordScore()) {
            return;
        }

        arena.setRecordHolderName(highestScore.playerName());
        arena.setRecordScore(highestScore.score());
        plugin.getArenaDataSaver().saveAllArenas();
    }
}
