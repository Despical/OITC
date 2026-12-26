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

package dev.despical.oitc.user;

import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.Arena;
import dev.despical.oitc.arena.options.ArenaKeys;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.inventory.ItemStack;
import org.bukkit.potion.PotionEffect;
import org.bukkit.scoreboard.Scoreboard;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.logging.Level;

/**
 * Saves the player's state before the lobby or spectator kit is applied.
 * <p>
 * Each snapshot belongs to one player. A pending snapshot is never replaced
 * and can be recovered on the next login, even after a server restart.
 *
 * @author Despical
 * <p>
 * Created at 26.12.2026
 */
public final class PlayerStateStore {

    private final OITC plugin;
    private final Map<UUID, Scoreboard> scoreboards = new HashMap<>();

    public PlayerStateStore(OITC plugin) {
        this.plugin = plugin;
    }

    public boolean save(Player player, Arena arena) {
        Path file = file(player);
        if (Files.exists(file) || player.isDead()) return false;

        try {
            player.closeInventory();
            var inventory = player.getInventory();
            var snapshot = new YamlConfiguration();
            snapshot.set("arena", arena.getId());
            snapshot.set("items", Base64.getEncoder().encodeToString(ItemStack.serializeItemsAsBytes(inventory.getContents())));
            snapshot.set("selected", inventory.getHeldItemSlot());
            snapshot.set("mode", player.getGameMode().name());
            snapshot.set("level", player.getLevel());
            snapshot.set("exp", player.getExp());
            snapshot.set("health", player.getHealth());
            snapshot.set("food", player.getFoodLevel());
            snapshot.set("saturation", player.getSaturation());
            snapshot.set("exhaustion", player.getExhaustion());
            snapshot.set("fire", player.getFireTicks());
            snapshot.set("flight", player.getAllowFlight());
            snapshot.set("flying", player.isFlying());
            snapshot.set("fly-speed", player.getFlySpeed());
            snapshot.set("invulnerable", player.isInvulnerable());
            snapshot.set("effects", new ArrayList<>(player.getActivePotionEffects()));

            Files.createDirectories(file.getParent());
            Path staged = file.resolveSibling(file.getFileName() + ".new");
            Files.writeString(staged, snapshot.saveToString());
            Files.move(staged, file);
            scoreboards.put(player.getUniqueId(), player.getScoreboard());
            return true;
        } catch (Exception exception) {
            plugin.getLogger().log(Level.SEVERE, "Failed to save the inventory of " + player.getName(), exception);
            return false;
        }
    }

    public void restore(Player player) {
        Path file = file(player);
        if (!Files.exists(file)) return;

        try {
            var snapshot = new YamlConfiguration();
            snapshot.load(file.toFile());
            byte[] bytes = Base64.getDecoder().decode(snapshot.getString("items"));
            ItemStack[] contents = ItemStack.deserializeItemsFromBytes(bytes);
            GameMode mode = GameMode.valueOf(snapshot.getString("mode"));

            var arena = plugin.getArenaRegistry().getArena(snapshot.getString("arena"));
            if (arena != null && arena.getOption(ArenaKeys.END_LOCATION) != null) {
                player.teleport(arena.getOption(ArenaKeys.END_LOCATION));
            }

            player.closeInventory();
            player.clearActiveItem();
            player.setGameMode(mode);
            player.getInventory().setContents(contents);
            player.getInventory().setHeldItemSlot(snapshot.getInt("selected"));
            player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));

            for (Object effect : snapshot.getList("effects", java.util.List.of())) {
                if (effect instanceof PotionEffect potion) player.addPotionEffect(potion);
            }

            player.setLevel(snapshot.getInt("level"));
            player.setExp((float) snapshot.getDouble("exp"));
            player.setHealth(Math.min(player.getMaxHealth(), snapshot.getDouble("health")));
            player.setFoodLevel(snapshot.getInt("food"));
            player.setSaturation((float) snapshot.getDouble("saturation"));
            player.setExhaustion((float) snapshot.getDouble("exhaustion"));
            player.setFireTicks(snapshot.getInt("fire"));
            player.setAllowFlight(snapshot.getBoolean("flight"));
            player.setFlying(player.getAllowFlight() && snapshot.getBoolean("flying"));
            player.setFlySpeed((float) snapshot.getDouble("fly-speed"));
            player.setInvulnerable(snapshot.getBoolean("invulnerable"));
            player.setFallDistance(0F);

            Scoreboard original = scoreboards.remove(player.getUniqueId());
            if (original != null) player.setScoreboard(original);
            Files.delete(file);
        } catch (Exception exception) {
            plugin.getLogger().log(Level.SEVERE, "Could not restore " + player.getName() + ". Retaining " + file, exception);
            plugin.getChatManager().sendMessage(player, "inventory-restore-failed");
        }
    }

    public void forgetScoreboard(UUID uuid) {
        scoreboards.remove(uuid);
    }

    private Path file(Player player) {
        return plugin.getDataFolder().toPath().resolve("data/recovery/" + player.getUniqueId() + ".yml");
    }
}
