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

package dev.despical.oitc.event;

import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.game.GameState;
import dev.despical.oitc.option.BooleanOption;
import dev.despical.oitc.user.User;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.entity.Projectile;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityRegainHealthEvent;
import org.bukkit.event.entity.EntityShootBowEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.player.PlayerInteractEvent;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
public final class GameEvents extends ListenerAdapter {

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onShoot(EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        User shooter = userManager.getUser(player);
        Arena arena = shooter.getArena();
        if (arena == null) return;

        var game = arena.getGame();
        if (!(event.getProjectile() instanceof Arrow arrow) || !game.getCombat().isFighter(shooter)) {
            event.setCancelled(true);
            return;
        }

        game.getCombat().attack(shooter);
        plugin.getArrows().launch(game, shooter, arrow);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onHit(ProjectileHitEvent event) {
        if (!(event.getEntity() instanceof Arrow arrow) || !plugin.getArrows().isTracked(arrow)) return;

        // Paper delivers entity damage after the projectile collision event.
        if (event.isCancelled() || !(event.getHitEntity() instanceof Player)) {
            event.setCancelled(true);
            plugin.getArrows().discard(arrow);
            return;
        }

        plugin.getServer().getScheduler().runTask(plugin, () -> plugin.getArrows().discard(arrow));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDamage(EntityDamageEvent event) {
        Entity damager = event instanceof EntityDamageByEntityEvent hit ? hit.getDamager() : null;
        Player attacker = attackingPlayer(damager);
        Arena source = attacker == null ? null : arenaRegistry.getArena(attacker);
        Arrow arrow = damager instanceof Arrow projectile ? projectile : null;
        boolean tracked = arrow != null && plugin.getArrows().isTracked(arrow);

        if (!(event.getEntity() instanceof Player player)) {
            if (source != null || tracked) event.setCancelled(true);
            return;
        }

        User victim = userManager.getUser(player);
        Arena arena = victim.getArena();
        if (arena == null) {
            if (source != null || tracked) event.setCancelled(true);
            return;
        }

        var game = arena.getGame();
        var combat = game.getCombat();
        event.setCancelled(true);

        if (!combat.isFighter(victim)) {
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                player.teleport(game.isState(GameState.IN_GAME) ? game.getStartLocation() : arena.getOption(ArenaKeys.LOBBY_LOCATION));
            }
            return;
        }

        if (damager == null) {
            if (event.getCause() == EntityDamageEvent.DamageCause.VOID) {
                combat.kill(victim, null, false);
            }
            return;
        }

        if (source != arena || player == attacker) return;

        User killer = userManager.getUser(attacker);
        if (!combat.isFighter(killer)) return;

        if (arrow != null) {
            if (!plugin.getArrows().belongsTo(arrow, game, killer)) return;

            plugin.getArrows().discard(arrow);
            combat.kill(victim, killer, true);
        } else if (damager == attacker && event.getCause() == EntityDamageEvent.DamageCause.ENTITY_ATTACK) {
            combat.attack(killer);
            if (combat.isProtected(victim)) return;

            if (event.getFinalDamage() >= player.getHealth()) {
                combat.kill(victim, killer, false);
            } else {
                event.setCancelled(false);
            }
        }
    }

    private Player attackingPlayer(Entity damager) {
        if (damager instanceof Player player) return player;
        if (damager instanceof Projectile projectile && projectile.getShooter() instanceof Player player) return player;
        return null;
    }

    @EventHandler(ignoreCancelled = true)
    public void onRegainHealth(EntityRegainHealthEvent event) {
        if (event.getEntity() instanceof Player player && !BooleanOption.REGENERATION.value()
            && arenaRegistry.isInArena(player)) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onInteract(PlayerInteractEvent event) {
        if (event.hasBlock() && arenaRegistry.isInArena(event.getPlayer())) {
            event.setUseInteractedBlock(org.bukkit.event.Event.Result.DENY);
        }
    }
}
