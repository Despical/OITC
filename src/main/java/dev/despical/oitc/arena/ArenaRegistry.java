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

package dev.despical.oitc.arena;

import dev.despical.commons.configuration.ConfigUtils;
import dev.despical.oitc.OITC;
import dev.despical.oitc.arena.options.ArenaKeys;
import dev.despical.oitc.arena.options.ArenaOption;
import dev.despical.oitc.user.User;
import lombok.Getter;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.*;

/**
 * @author Despical
 * <p>
 * Created at 10.07.2020
 */
public class ArenaRegistry {

    private final OITC plugin;
    @Getter
    private final FileConfiguration config;
    private final Map<String, Arena> arenas;
    private final Set<String> unavailableArenas = new HashSet<>();

    public ArenaRegistry(OITC plugin) {
        this.plugin = plugin;
        this.config = ConfigUtils.getConfig(plugin, "arenas");
        this.arenas = new HashMap<>();
        this.registerArenas();
    }

    public Arena getArena(User user) {
        return arenas.values()
            .stream()
            .filter(Arena::isGameNonnull)
            .filter(arena -> arena.getGame().isPlaying(user))
            .findFirst()
            .orElse(null);
    }

    public Arena getArena(Player player) {
        User user = plugin.getUserManager().getUser(player);
        return getArena(user);
    }

    public boolean isInArena(Player player) {
        return getArena(player) != null;
    }

    public Arena getArena(String id) {
        return findArena(id).orElse(null);
    }

    public Optional<Arena> findArena(String id) {
        return Optional.ofNullable(arenas.get(id));
    }

    public Optional<Arena> findArena(Player player) {
        return Optional.ofNullable(getArena(player));
    }

    public boolean isArenaExists(String id) {
        return arenas.containsKey(id) || unavailableArenas.contains(id);
    }

    public void registerNewArena(String id) {
        arenas.put(id, new Arena(id));
    }

    public void unregisterArena(Arena arena) {
        if (arena.isGameNonnull()) arena.getGame().cancel();
        arenas.remove(arena.getId());

        plugin.getSignManager().removeArenaSigns(arena);

        config.set(arena.getId(), null);
    }

    public Set<Arena> getArenas() {
        return Set.copyOf(arenas.values());
    }

    public Set<String> getArenaNames() {
        return arenas.keySet();
    }

    public void registerArenas() {
        arenas.clear();
        unavailableArenas.clear();

        for (String id : config.getKeys(false)) {
            Arena arena = new Arena(id);
            try {
                loadOptionsFor(arena, config);
                if (hasUnavailableLocations(arena)) {
                    throw new IllegalStateException("An arena location could not be loaded");
                }
            } catch (RuntimeException exception) {
                unavailableArenas.add(id);
                plugin.getLogger().warning("Skipping '%s' without modifying its settings. Check its worlds and locations, then restart. %s"
                    .formatted(id, exception.getMessage()));
                continue;
            }

            if (arena.getOption(ArenaKeys.READY)) {
                String missing = arena.missingSetting();
                if (missing == null) {
                    arena.start();
                } else {
                    arena.setOption(ArenaKeys.READY, false);
                    plugin.getLogger().warning("Cannot start arena '%s'. Check %s.".formatted(id, missing));
                }
            }

            arenas.put(id, arena);
        }
    }

    /**
     * Prevents a temporarily unavailable world from erasing saved locations on shutdown.
     */
    private boolean hasUnavailableLocations(Arena arena) {
        String path = arena.getId() + ".";
        for (var option : List.of(ArenaKeys.LOBBY_LOCATION, ArenaKeys.END_LOCATION)) {
            var location = arena.getOption(option);
            if (config.contains(path + option.getKey()) && (location == null || !location.isWorldLoaded())) {
                return true;
            }
        }

        var spawns = arena.getOption(ArenaKeys.SPAWNS);
        return spawns.size() != config.getStringList(path + ArenaKeys.SPAWNS.getKey()).size()
            || spawns.stream().anyMatch(spawn -> !spawn.isWorldLoaded());
    }

    private void loadOptionsFor(Arena arena, FileConfiguration config) {
        for (ArenaOption<?> option : ArenaKeys.getPersistentKeys()) {
            loadSingleOption(arena, config, option);
        }
    }

    private <T> void loadSingleOption(Arena arena, FileConfiguration config, ArenaOption<T> option) {
        String path = "%s.%s".formatted(arena.getId(), option.getKey());

        if (config.contains(path)) {
            Object rawValue = config.get(path);
            T value = option.deserialize(rawValue);

            arena.setOption(option, value);
        }
    }
}
