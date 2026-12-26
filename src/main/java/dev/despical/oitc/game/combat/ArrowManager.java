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
import dev.despical.oitc.stats.Statistics;
import dev.despical.oitc.user.User;
import org.bukkit.Location;
import org.bukkit.Particle;
import org.bukkit.entity.AbstractArrow;
import org.bukkit.entity.Arrow;
import org.bukkit.entity.Player;
import org.bukkit.scheduler.BukkitTask;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
public final class ArrowManager {

    private final OITC plugin;
    private final Map<UUID, Shot> shots = new HashMap<>();

    private BukkitTask task;
    private Particle particle;
    private int count;
    private int interval;
    private boolean enabled;

    public ArrowManager(OITC plugin) {
        this.plugin = plugin;
        reload();
    }

    public void reload() {
        var config = plugin.getConfig();
        enabled = config.getBoolean("arrow-trail.enabled", true);
        count = Math.clamp(config.getInt("arrow-trail.count", 2), 1, 10);
        interval = Math.clamp(config.getInt("arrow-trail.interval", 1), 1, 10);

        try {
            String name = config.getString("arrow-trail.particle", "END_ROD");
            particle = Particle.valueOf(name.trim().toUpperCase(Locale.ROOT));

            if (particle.getDataType() != Void.class) {
                throw new IllegalArgumentException("Particle requires additional data.");
            }
        } catch (IllegalArgumentException exception) {
            plugin.getLogger().warning("Invalid arrow trail particle. Using END_ROD. " + exception.getMessage());
            particle = Particle.END_ROD;
        }
    }

    /**
     * Tracks all flying arrows with a single task. Only players in the shooter's
     * arena see the trail, even when several arenas share a world.
     */
    public void launch(Game game, User shooter, Arrow arrow) {
        arrow.setPickupStatus(AbstractArrow.PickupStatus.DISALLOWED);
        arrow.setPersistent(false);
        shots.put(arrow.getUniqueId(), new Shot(game, shooter, arrow));
        shooter.addStat(Statistics.SHOTS);

        if (task == null) {
            task = plugin.getServer().getScheduler().runTaskTimer(plugin, this::tick, 1L, 1L);
        }
    }

    public boolean belongsTo(Arrow arrow, Game game, User player) {
        Shot shot = shots.get(arrow.getUniqueId());
        return shot != null && shot.game == game && shot.shooter == player;
    }

    public boolean isTracked(Arrow arrow) {
        return shots.containsKey(arrow.getUniqueId());
    }

    public void discard(Arrow arrow) {
        if (shots.remove(arrow.getUniqueId()) != null) {
            arrow.remove();
        }
    }

    public void remove(User player) {
        shots.values().removeIf(shot -> {
            if (shot.shooter != player) return false;
            shot.arrow.remove();
            return true;
        });
    }

    private void tick() {
        shots.values().removeIf(shot -> {
            Arrow arrow = shot.arrow;
            if (!arrow.isValid() || arrow.isInBlock() || arrow.getTicksLived() >= 200
                || !shot.game.getCombat().isFighter(shot.shooter)) {
                arrow.remove();
                return true;
            }

            if (enabled && arrow.getTicksLived() % interval == 0
                && shot.game.getArena().getOption(ArenaKeys.ARENA_TRAILS_ENABLED)) {
                showTrail(shot);
            }

            return false;
        });

        if (shots.isEmpty()) {
            shutdown();
        }
    }

    private void showTrail(Shot shot) {
        Location location = shot.arrow.getLocation();

        for (User user : shot.game.getUsers()) {
            Player viewer = user.getPlayer();
            if (viewer != null && viewer.getWorld() == location.getWorld()
                && viewer.getLocation().distanceSquared(location) <= 64 * 64) {
                viewer.spawnParticle(particle, location, count, 0.025D, 0.025D, 0.025D, 0D);
            }
        }
    }

    public void shutdown() {
        if (task != null) {
            task.cancel();
            task = null;
        }

        shots.values().forEach(shot -> shot.arrow.remove());
        shots.clear();
    }

    private record Shot(Game game, User shooter, Arrow arrow) {
    }
}
