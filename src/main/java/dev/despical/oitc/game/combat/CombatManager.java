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

package dev.despical.oitc.game.combat;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.Game;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.option.IntOption;
import dev.despical.oitc.sound.GameSound;
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import dev.despical.oitc.utils.PotionUtils;
import dev.despical.oitc.utils.Utils;
import dev.despical.oitc.utils.Var;
import lombok.RequiredArgsConstructor;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.Vector;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
@RequiredArgsConstructor
public final class CombatManager {

    private static final OITC plugin = OITC.getInstance();
    private static final String PROTECTION = "respawn-protection";

    private final Game game;

    public void start() {
        List<Location> occupied = new ArrayList<>();

        for (User user : game.getUsers()) {
            user.removeCooldown(PROTECTION);
            occupied.add(equip(user, occupied));
        }
    }

    private Location equip(User user, List<Location> opponents) {
        Player player = user.getPlayer();
        Location spawn = SpawnSelector.select(game.getArena().getOption(ArenaKeys.SPAWNS), opponents);
        player.closeInventory();
        player.clearActiveItem();
        player.getInventory().clear();
        Utils.resetPlayerAttributes(player);
        player.setVelocity(new Vector());
        player.setFallDistance(0F);
        player.setNoDamageTicks(0);
        player.setArrowsInBody(0);
        player.teleport(spawn);

        for (var effect : game.getArena().getOption(ArenaKeys.ARENA_POTION_EFFECTS)) {
            if (effect.getPotionEffectType() != null) {
                PotionUtils.applyInfinite(player, effect.getPotionEffectType(), effect.getLevel());
            }
        }

        var items = plugin.getItemManager();
        items.getItem("sword").giveTo(player, "slot");
        items.getItem("bow").giveTo(player, "slot");
        player.getInventory().setItem(7, new ItemStack(Material.ARROW));
        player.getInventory().setHeldItemSlot(0);
        return spawn;
    }

    public boolean isFighter(User user) {
        return game.isState(GameState.IN_GAME) && !user.isSpectator() && game.isRoundParticipant(user);
    }

    public boolean isProtected(User user) {
        return user.hasCooldown(PROTECTION);
    }

    public void attack(User user) {
        user.removeCooldown(PROTECTION);
    }

    /**
     * Resolves a lethal hit without triggering vanilla drops or the death screen.
     * A player falling into the void respawns without awarding a point.
     *
     * @param victim the player to respawn
     * @param killer the attacker, or null for an environmental death
     * @param arrow whether the kill came from an arrow
     */
    public void kill(User victim, User killer, boolean arrow) {
        if (!isFighter(victim) || (killer != null && (!isFighter(killer) || victim == killer || isProtected(victim)))) {
            return;
        }

        victim.addStat(Statistics.DEATHS);
        victim.addStat(Statistics.LOCAL_DEATHS);
        victim.setStatistic(Statistics.LOCAL_KILL_STREAK, 0);
        game.getScores().recordDeath(victim.getUUID());
        game.updatePlayerMetadata(victim);
        plugin.getArrows().remove(victim);

        if (killer == null) {
            game.broadcastMessage("environment-death", Var.ofPlayer(victim));
        } else {
            credit(killer, victim, arrow);
        }

        game.getRoundRewards().killed(victim, killer, arrow);

        if (killer != null && killer.getStatistic(Statistics.LOCAL_KILLS) >= game.getArena().getOption(ArenaKeys.WINNING_SCORE)) {
            game.getScores().setWinner(killer);
            game.setGameState(GameState.ENDING);
        }

        if (isFighter(victim)) {
            respawn(victim);
            game.getBossBarManager().refresh();
            game.getScoreboardManager().updateAllScoreboards();
        }
    }

    private void credit(User killer, User victim, boolean arrow) {
        Player player = killer.getPlayer();
        killer.addStat(Statistics.KILLS);
        killer.addStat(Statistics.LOCAL_KILLS);
        killer.addStat(Statistics.LOCAL_KILL_STREAK);
        if (arrow) killer.addStat(Statistics.ARROW_KILLS);

        int streak = killer.getStatistic(Statistics.LOCAL_KILL_STREAK);
        int score = killer.getStatistic(Statistics.LOCAL_KILLS);
        killer.setStatisticIfHigher(Statistics.BEST_KILL_STREAK, streak);
        game.getScores().addScore(killer, score);
        game.updatePlayerMetadata(killer);

        if (BooleanOption.HEAL_ON_KILL.value()) {
            player.setHealth(player.getMaxHealth());
        }

        player.getInventory().addItem(new ItemStack(Material.ARROW));
        plugin.getSoundManager().play(player, GameSound.KILL);
        Var[] variables = {
            Var.ofPlayer(killer), Var.of("%victim%", victim.getName()),
            Var.of("%streak%", streak), Var.of("%score%", score),
            Var.of("%target%", game.getArena().getOption(ArenaKeys.WINNING_SCORE))
        };

        game.broadcastMessage(arrow ? "arrow-kill" : "melee-kill", variables);
        killer.sendActionBar("kill-confirmation", variables);
        if (streak >= 3 && (streak == 3 || streak % 5 == 0)) {
            game.broadcastMessage("kill-streak", variables);
        }

        plugin.getEventManager().playerKill(player, victim.getPlayer(), game, arrow, score);
    }

    private void respawn(User victim) {
        List<Location> opponents = game.getUsers().stream()
            .filter(other -> other != victim && isFighter(other))
            .map(User::getPlayer)
            .filter(Objects::nonNull)
            .map(Player::getLocation)
            .toList();

        equip(victim, opponents);
        int seconds = IntOption.SPAWN_PROTECTION.value();
        if (seconds > 0) {
            victim.setCooldown(PROTECTION, seconds);
            victim.sendActionBar("spawn-protection", Var.of("%seconds%", seconds));
        }

        plugin.getSoundManager().play(victim.getPlayer(), GameSound.RESPAWN);
    }

    public void remove(User user) {
        user.removeCooldown(PROTECTION);
        plugin.getArrows().remove(user);
    }

    public void clear() {
        game.getUsers().forEach(this::remove);
    }
}
