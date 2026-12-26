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

package dev.despical.oitc.utils;

import dev.despical.oitc.OITC;
import lombok.experimental.UtilityClass;
import org.bukkit.GameMode;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.entity.Player;

import java.util.List;

/**
 * @author Despical
 * <p>
 * Created at 13.07.2023
 */
@UtilityClass
public final class Utils {

    private static final OITC plugin = OITC.getInstance();

    public static String NONE = getMessage("none");

    public static String getRawString(String string) {
        return plugin.getConfig().getString(string, "&cThe value inside the path is null. (path: " + string + ")");
    }

    public static String getRawString(FileConfiguration config, String string) {
        return config.getString(string);
    }

    public static List<String> getStringList(String path) {
        return plugin.getConfig().getStringList(path);
    }

    public static String format(String string, Var... variables) {
        for (Var variable : variables) {
            string = string.replace(variable.name, variable.value.toString());
        }

        return string;
    }

    public static String getString(String path) {
        if (plugin.getConfig().isList(path)) {
            return getListAsString(path);
        }

        return getRawString(path);
    }

    public static String getString(FileConfiguration file, String path) {
        if (file.isList(path)) {
            return getListAsString(file, path);
        }

        return getRawString(file, path);
    }

    public static String getMessage(String path, Var... variables) {
        return plugin.getChatManager().getRawString(path, variables);
    }

    public static List<String> getStringList(FileConfiguration config, String string) {
        return config.getStringList(string);
    }

    public static String getListAsString(String path) {
        return listToString(getStringList(path));
    }

    public static String getListAsString(FileConfiguration file, String path) {
        return listToString(getStringList(file, path));
    }

    public static String listToString(List<String> list) {
        return String.join("\n", list);
    }

    public static String formatTime(long seconds) {
        return "%02d:%02d".formatted(seconds / 60, seconds % 60);
    }

    public static void resetPlayerAttributes(Player player) {
        player.setHealth(player.getMaxHealth());
        player.setFoodLevel(20);
        player.setExp(0F);
        player.setExhaustion(0F);
        player.setSaturation(20F);
        player.setFireTicks(0);
        player.setFlying(false);
        player.setItemOnCursor(null);
        player.setAllowFlight(false);
        player.setFlying(false);
        player.getActivePotionEffects().forEach(effect -> player.removePotionEffect(effect.getType()));
        player.setGameMode(GameMode.ADVENTURE);
    }
}
