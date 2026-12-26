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

package dev.despical.oitc.rewards;

import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Coordinates reward eligibility and progress for one game's current round.
 * Spectator joins never create progress; leaving or stopping discards eligibility.
 * All hooks must run on the server thread, before temporary statistics are reset.
 *
 * @author Despical
 * <p>
 * Created at 20.10.2026
 */
public final class RoundRewards {

    private final Game game;
    private final RewardManager manager;
    private final Map<UUID, RewardProgress> participants;

    private int startingPlayers;
    private long arenaRecord;
    private boolean active;

    public RoundRewards(Game game, RewardManager manager) {
        this.game = game;
        this.manager = manager;
        this.participants = new HashMap<>();
    }

    /**
     * Captures record baselines and rewards the actual starting participants.
     * Call after the game's participants and temporary statistics are ready.
     */
    public void start() {
        clear();
        active = true;
        arenaRecord = game.getArena().getRecordScore();

        for (User user : game.getUsers()) {
            if (game.isRoundParticipant(user)) {
                participants.put(user.getUUID(), new RewardProgress(game, user));
            }
        }

        startingPlayers = participants.size();
        participants.values().forEach(progress -> manager.dispatch(RewardType.GAME_START, context(progress)));
    }

    /**
     * Dispatches a death on every respawn and credits the attacker's kill once.
     * Exact score milestones can only be claimed once during a round.
     */
    public void killed(User victim, User attacker, boolean arrow) {
        RewardProgress progress = activeProgress(victim);
        if (progress == null) return;

        manager.dispatch(RewardType.PLAYER_DEATH, context(progress));

        RewardProgress killer = attacker == null || attacker.equals(victim) ? null : activeProgress(attacker);
        if (killer == null) return;

        RewardContext context = context(killer).with("%victim%", victim.getName());
        manager.dispatch(RewardType.PLAYER_KILL, context);
        if (arrow) manager.dispatch(RewardType.ARROW_KILL, context);

        dispatchMilestone(killer, RewardType.KILL_MILESTONE, attacker.getStatistic(Statistics.LOCAL_KILLS), context);
    }

    public void quit(User user) {
        RewardProgress progress = participants.remove(user.getUUID());
        if (!active || progress == null) {
            return;
        }

        game.getScores().removePlayer(user.getUUID());
        manager.dispatch(RewardType.GAME_QUIT, context(progress));
    }

    /**
     * Rewards the final standings after persistent statistics and arena records
     * have been updated. Consuming the active flag prevents duplicate payouts.
     * Respawning keeps a player eligible for round rewards.
     */
    public void finish() {
        if (!active || !game.isState(GameState.ENDING)) {
            return;
        }

        active = false;
        List<UUID> podium = List.copyOf(game.getScores().getTop3().keySet());
        UUID recordHolder = game.getScores().getHighestScore().map(score -> score.uuid()).orElse(null);
        User winner = game.getScores().getWinner();

        for (RewardProgress progress : participants.values()) {
            User user = progress.getUser();
            if (!game.isRoundParticipant(user) || !game.getUsers().contains(user)) {
                continue;
            }

            int placement = winner == null ? 0 : podium.indexOf(user.getUUID()) + 1;
            RewardContext context = context(progress).with("%placement%", placement);
            manager.dispatch(RewardType.GAME_END, context);
            dispatchPlacement(placement, context);
            dispatchKillBonus(user, context);
            dispatchRecords(progress, recordHolder, context);
            dispatchMilestone(progress, RewardType.GAMES_PLAYED_MILESTONE, user.getStatistic(Statistics.GAMES_PLAYED), context);

            if (user.equals(winner)) {
                dispatchMilestone(progress, RewardType.WIN_STREAK, user.getStatistic(Statistics.WIN_STREAK), context);
                dispatchMilestone(progress, RewardType.TOTAL_WINS_MILESTONE, user.getStatistic(Statistics.WIN), context);

                if (user.getStatistic(Statistics.LOCAL_DEATHS) == 0) {
                    manager.dispatch(RewardType.FLAWLESS_WIN, context);
                }
            }
        }
    }

    /**
     * Discards round state on normal restart, administrative stop or shutdown.
     * Already earned live-event rewards stay earned; no completion rewards are queued.
     */
    public void clear() {
        active = false;
        participants.clear();
        startingPlayers = 0;
        arenaRecord = 0;
    }

    private RewardProgress activeProgress(User user) {
        if (!active || !game.isState(GameState.IN_GAME) || user.isSpectator()) return null;

        return participants.get(user.getUUID());
    }

    private RewardContext context(RewardProgress progress) {
        return progress.context(game, startingPlayers);
    }

    private void dispatchPlacement(int placement, RewardContext context) {
        RewardType type = switch (placement) {
            case 1 -> RewardType.FIRST_PLACE;
            case 2 -> RewardType.SECOND_PLACE;
            case 3 -> RewardType.THIRD_PLACE;
            default -> RewardType.PARTICIPATION;
        };

        manager.dispatch(type, context);
    }

    private void dispatchKillBonus(User user, RewardContext context) {
        String amount = manager.killReward(user.getStatistic(Statistics.LOCAL_KILLS));
        if (!amount.equals("0")) {
            manager.dispatch(RewardType.KILL_BONUS, context.with("%reward-amount%", amount));
        }
    }

    private void dispatchRecords(RewardProgress progress, UUID recordHolder, RewardContext context) {
        User user = progress.getUser();
        int kills = user.getStatistic(Statistics.LOCAL_KILLS);

        if (kills > progress.getPersonalBest()) {
            manager.dispatch(RewardType.PERSONAL_BEST, context);
        }

        if (kills > progress.getPersonalArenaBest()) {
            manager.dispatch(RewardType.PERSONAL_ARENA_BEST, context);
        }

        if (user.getUUID().equals(recordHolder) && kills > arenaRecord) {
            manager.dispatch(RewardType.ARENA_RECORD, context);
        }
    }

    private void dispatchMilestone(RewardProgress progress, RewardType type, int value, RewardContext context) {
        if (manager.thresholds(type).contains(value) && progress.claim(type, value)) {
            manager.dispatch(type, context, value);
        }
    }
}
